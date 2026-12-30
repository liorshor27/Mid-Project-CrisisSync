package client.demo;

import client.control.Alert;
import client.control.CrisisSyncService;
import client.control.Result;
import client.control.ServiceListener;
import client.model.AssignedTask;
import client.model.CostSummary;
import client.model.EventItem;
import client.model.EventStatus;
import client.model.EventType;
import client.model.LoadPreview;
import client.model.LogEntry;
import client.model.ReportData;
import client.model.ReportType;
import client.model.Requirement;
import client.model.ResourceItem;
import client.model.ResourceKind;
import client.model.ResourceStatus;
import client.model.Stations;
import client.model.TaskItem;
import client.model.TaskStatus;
import client.model.UserAccount;
import client.model.UserRole;
import javafx.animation.PauseTransition;
import javafx.util.Duration;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Stands in for the server while the screens are developed. It keeps sample data in memory and follows
 * the rules of the project story, so every window that uses the same DemoService sees the same data.
 * It runs only on the JavaFX thread. In the finished system this class is replaced, and the real rules,
 * locking and database stay on the server.
 */
public class DemoService implements CrisisSyncService {

    private static final int MAX_LOGIN_ATTEMPTS = 5;
    private static final int LOCK_MINUTES = 15;
    private static final int MAX_ALLOCATION_ATTEMPTS = 3;
    private static final int PERSONNEL_RATE = 120;
    private static final int ENGINE_RATE = 340;
    private static final int CONSUMABLES = 850;

    private final SampleData data = new SampleData();
    private final List<ServiceListener> listeners = new ArrayList<>();
    private final List<Alert> waitingAlerts = new ArrayList<>();
    private final Map<Integer, Integer> failedLogins = new HashMap<>();
    private final Map<Integer, LocalDateTime> lockedUntil = new HashMap<>();
    private final Map<String, ReportData> reports = new HashMap<>();
    private boolean connected = true;
    private int nextId = 100;

    // Situations that the demo panel can switch on for the next action
    private boolean takeResourceOnReserve;
    private int conflictsOnAllocate;
    private boolean rejectSettlement;
    private boolean reserveItemOnUpdate;

    public DemoService() {
        // The last three months were already generated automatically
        for (int i = 1; i <= 3; i++) {
            YearMonth month = YearMonth.now().minusMonths(i);
            for (ReportType type : ReportType.values()) {
                reports.put(type + "/" + month, generate(type, month, month.plusMonths(1).atDay(1).atStartOfDay(), false));
            }
        }
    }

    // ------------------------------------------------------------------ connection and sign in

    @Override
    public CompletableFuture<Result> connect(String host, int port) {
        return done(Result.ok("Connected to " + host + ":" + port));
    }

    @Override
    public boolean isConnected() {
        return connected;
    }

    @Override
    public CompletableFuture<Result> login(String username, String password, Consumer<UserAccount> onSignedIn) {
        UserAccount user = data.users.stream()
                .filter(u -> u.getUsername().equals(username.toLowerCase(Locale.ROOT))).findFirst().orElse(null);
        int key = user == null ? 0 : user.getId();
        if (lockedUntil.getOrDefault(key, LocalDateTime.MIN).isAfter(LocalDateTime.now())) {
            return done(Result.failed("Account locked – try again later"));
        }
        if (user == null || !password.equals(data.passwords.get(user.getId()))) {
            int failed = failedLogins.merge(key, 1, Integer::sum);
            if (failed >= MAX_LOGIN_ATTEMPTS) {
                failedLogins.remove(key);
                lockedUntil.put(key, LocalDateTime.now().plusMinutes(LOCK_MINUTES));
                return done(Result.failed("Account locked – try again later"));
            }
            return done(Result.failed("User name or password is wrong. Check both and try again. Attempts left: "
                    + (MAX_LOGIN_ATTEMPTS - failed)));
        }
        if (!user.isEnabled()) {
            return done(Result.failed("This account is disabled. Contact the system administrator."));
        }
        failedLogins.remove(key);
        onSignedIn.accept(user);
        return done(Result.ok("Signed in"));
    }

    @Override
    public void addListener(ServiceListener listener) {
        listeners.add(listener);
    }

    @Override
    public void removeListener(ServiceListener listener) {
        listeners.remove(listener);
    }

    @Override
    public List<Alert> takeAlerts(UserAccount user) {
        List<Alert> mine = waitingAlerts.stream().filter(a -> a.role() == user.getRole()
                && (a.person() == null || a.person() == user.getTeamMember())).toList();
        waitingAlerts.removeAll(mine);
        return mine;
    }

    // ------------------------------------------------------------------ reading

    @Override
    public List<EventItem> getOpenEvents(UserAccount user) {
        return data.events.stream().filter(e -> e.getStatus() == EventStatus.OPEN)
                .filter(e -> user.getRole() != UserRole.FIELD_COMMANDER || e.isCommandedBy(user.getTeamMember())).toList();
    }

    @Override
    public List<EventItem> getEventHistory() {
        return data.events.stream().sorted(Comparator.comparing(EventItem::getOpenedAt).reversed()).toList();
    }

    @Override
    public List<ResourceItem> getResources() {
        return List.copyOf(data.resources);
    }

    @Override
    public List<ResourceItem> getAvailable(ResourceKind kind, String city) {
        return data.resources.stream().filter(r -> r.getKind() == kind && r.isAvailable())
                .sorted(Comparator.comparingLong((ResourceItem r) -> Stations.distanceKm(r.getStation(), city))
                        .thenComparingInt(ResourceItem::getId)).toList();
    }

    @Override
    public AssignedTask getAssignedTask(ResourceItem resource) {
        return find(t -> t.getStatus() == TaskStatus.ACTIVE && t.uses(resource));
    }

    @Override
    public List<UserAccount> getUsers() {
        return List.copyOf(data.users);
    }

    @Override
    public CostSummary getCosts(EventItem event) {
        double people = 0;
        double engines = 0;
        for (TaskItem task : event.getTasks()) {
            if (task.getStatus() == TaskStatus.COMPLETED) {
                double hours = task.getRunningMinutes() / 60.0;
                for (Requirement need : task.getResourcePackage()) {
                    if (need.getKind().isCrew()) {
                        people += hours;
                    } else {
                        engines += hours;
                    }
                }
            }
        }
        return new CostSummary(people, engines, (int) Math.round(people * PERSONNEL_RATE),
                (int) Math.round(engines * ENGINE_RATE), CONSUMABLES);
    }

    // ------------------------------------------------------------------ dispatcher

    @Override
    public CompletableFuture<Result> openEvent(UserAccount by, String name, EventType type, String city, String address) {
        EventItem event = new EventItem(nextId++, name, type, city, address, LocalDateTime.now());
        log(event, by.getFullName(), "Opened the event");
        data.events.add(event);
        return changed(Result.created(event.getId(), "Event “" + name + "” is open. Next, add its tasks."));
    }

    @Override
    public CompletableFuture<Result> createTask(UserAccount by, int eventId, String name, int estimatedMinutes,
                                                Set<Integer> prerequisites, List<ResourceKind> requirements) {
        EventItem event = findEvent(eventId);
        if (event == null || event.getStatus() != EventStatus.OPEN) {
            return done(Result.failed("The event is no longer open, so the task was not added."));
        }
        TaskItem task = new TaskItem(nextId++, name, TaskStatus.READY, estimatedMinutes);
        task.getPrerequisites().addAll(prerequisites);
        task.getResourcePackage().add(new Requirement(ResourceKind.FIELD_COMMANDER));
        requirements.forEach(kind -> task.getResourcePackage().add(new Requirement(kind)));
        boolean blocked = !event.getOpenPrerequisites(task).isEmpty();
        task.setStatus(blocked ? TaskStatus.BLOCKED : TaskStatus.READY);
        event.getTasks().add(task);
        log(event, by.getFullName(), "Added task " + quote(task) + ", " + task.getStatus().getLabel());
        return changed(Result.created(task.getId(), "Task " + quote(task) + " was added. " + (blocked
                ? "It is blocked until its prerequisites are completed." : "It is ready, so you can reserve its package.")));
    }

    @Override
    public CompletableFuture<Result> setPrerequisites(UserAccount by, int taskId, Set<Integer> prerequisites) {
        AssignedTask found = findTask(taskId);
        TaskItem task = found.task();
        if (task.getStatus() != TaskStatus.BLOCKED) {
            return done(Result.failed("The task is no longer blocked, so its prerequisites were not changed."));
        }
        if (found.event().getDependents(task).stream().anyMatch(t -> prerequisites.contains(t.getId()))) {
            return done(Result.failed("Nothing was changed, because this would create a loop between tasks."));
        }
        task.getPrerequisites().clear();
        task.getPrerequisites().addAll(prerequisites);
        boolean ready = found.event().getOpenPrerequisites(task).isEmpty();
        if (ready) {
            task.setStatus(TaskStatus.READY);
        }
        log(found.event(), by.getFullName(), "Changed the prerequisites of " + quote(task) + (ready ? ", which moved to Ready" : ""));
        return changed(Result.ok("Prerequisites of " + quote(task) + " were saved."
                + (ready ? " It has no open prerequisites, so it is now ready." : "")));
    }

    @Override
    public CompletableFuture<Result> reservePackage(UserAccount by, int taskId, List<Integer> resourceIds) {
        AssignedTask found = findTask(taskId);
        TaskItem task = found.task();
        if (task.getStatus() != TaskStatus.READY) {
            return done(Result.failed("The task is no longer ready, so nothing was reserved."));
        }
        List<ResourceItem> chosen = resourceIds.stream().map(this::findResource).toList();
        if (takeResourceOnReserve) {
            takeResourceOnReserve = false;
            chosen.stream().filter(r -> !r.isCrew()).findFirst().orElse(chosen.getFirst()).setStatus(ResourceStatus.RESERVED);
        }
        List<ResourceItem> taken = chosen.stream().filter(r -> !r.isAvailable()).toList();
        if (!taken.isEmpty()) {
            return changed(Result.conflict(takenText(taken), taken));
        }
        activate(task, chosen);
        log(found.event(), by.getFullName(), reservedText(task));
        alertCrew(found, by);
        return changed(Result.ok("Reserved " + chosen.size() + " resources for " + quote(task) + ". The task is now active."));
    }

    @Override
    public CompletableFuture<Result> autoAllocate(UserAccount by, int taskId) {
        // A short wait, like a real answer from the server
        return after(700, () -> {
            AssignedTask found = findTask(taskId);
            TaskItem task = found.task();
            if (task.getStatus() != TaskStatus.READY) {
                return Result.failed("The task is no longer ready, so nothing was reserved.");
            }
            int conflicts = conflictsOnAllocate;
            conflictsOnAllocate = 0;
            List<ResourceItem> lost = new ArrayList<>();
            for (int attempt = 1; attempt <= MAX_ALLOCATION_ATTEMPTS; attempt++) {
                List<ResourceItem> choice = new ArrayList<>();
                List<String> none = new ArrayList<>();
                for (Requirement need : task.getResourcePackage()) {
                    getAvailable(need.getKind(), found.event().getCity()).stream().filter(r -> !choice.contains(r))
                            .findFirst().ifPresentOrElse(choice::add, () -> none.add(need.getKind().getLabel()));
                }
                if (!none.isEmpty()) {
                    return Result.failed("Nothing was reserved. No available alternative for: "
                            + String.join(", ", new java.util.LinkedHashSet<>(none)) + ".");
                }
                if (conflicts-- > 0) {
                    // Simulated: another dispatcher reserves one of the chosen resources first
                    ResourceItem first = choice.getFirst();
                    first.setStatus(ResourceStatus.RESERVED);
                    lost.add(first);
                    continue;
                }
                activate(task, choice);
                log(found.event(), by.getFullName(), reservedText(task) + ", chosen automatically");
                alertCrew(found, by);
                String swap = lost.isEmpty() ? "" : " " + names(lost) + " was taken by another dispatcher, so "
                        + choice.getFirst().getName() + " was chosen instead.";
                return Result.ok("Reserved " + choice.size() + " resources for " + quote(task) + ". The task is now active." + swap);
            }
            return Result.failed("**Allocation failed due to concurrent reservations – please try again.** Other dispatchers took "
                    + names(lost) + " first. Nothing was reserved, and " + quote(task) + " is still ready.");
        });
    }

    @Override
    public CompletableFuture<Result> assignReplacement(UserAccount by, int taskId, int requirementIndex, int resourceId) {
        AssignedTask found = findTask(taskId);
        TaskItem task = found.task();
        Requirement need = task.getResourcePackage().get(requirementIndex);
        ResourceItem resource = findResource(resourceId);
        if (!task.getMissing().contains(need)) {
            return done(Result.failed("This resource is no longer missing, so nothing was reserved."));
        }
        if (!resource.isAvailable()) {
            return changed(Result.conflict(takenText(List.of(resource)), List.of(resource)));
        }
        need.setResource(resource);
        need.setLostName(null);
        resource.setStatus(ResourceStatus.RESERVED);
        log(found.event(), by.getFullName(), "Reserved " + resource.getName() + " as a replacement in " + quote(task));
        boolean commander = need.getKind() == ResourceKind.FIELD_COMMANDER;
        if (commander) {
            alert(new Alert(UserRole.FIELD_COMMANDER, resource, false, "You now command " + quote(task) + ".", taskId));
        } else {
            alert(new Alert(UserRole.FIELD_COMMANDER, task.getCommander(), false,
                    resource.getName() + " was assigned to " + quote(task) + ".", taskId));
            alert(new Alert(UserRole.FIELD_CREW_MEMBER, resource, false, "You were assigned to " + quote(task) + ".", taskId));
        }
        return changed(Result.ok(resource.getName() + " now replaces the missing " + lower(need.getKind()) + " in " + quote(task)
                + "." + (commander ? " Only the new commander can report completion." : "")));
    }

    @Override
    public CompletableFuture<Result> waiveRequirement(UserAccount by, int taskId, int requirementIndex) {
        AssignedTask found = findTask(taskId);
        TaskItem task = found.task();
        Requirement need = task.getResourcePackage().get(requirementIndex);
        if (!task.getMissing().contains(need) || need.getKind() == ResourceKind.FIELD_COMMANDER) {
            return done(Result.failed("Nothing was changed."));
        }
        need.setWaived(true);
        log(found.event(), by.getFullName(), "Confirmed that " + quote(task) + " no longer needs a " + lower(need.getKind()));
        String text = quote(task) + " no longer needs a " + lower(need.getKind()) + ".";
        alert(new Alert(UserRole.FIELD_COMMANDER, task.getCommander(), false, text, taskId));
        return changed(Result.ok(text));
    }

    @Override
    public CompletableFuture<Result> cancelTask(UserAccount by, int taskId) {
        AssignedTask found = findTask(taskId);
        if (found.task().isFinal()) {
            return done(Result.failed("The task has already ended, so nothing was cancelled."));
        }
        List<TaskItem> cancelled = new ArrayList<>(List.of(found.task()));
        found.event().getDependents(found.task()).stream().filter(t -> !t.isFinal()).forEach(cancelled::add);
        log(found.event(), by.getFullName(), "Cancelled " + quote(cancelled) + " and released their resources");
        cancelled.forEach(this::cancel);
        return changed(Result.ok("Cancelled " + cancelled.size() + (cancelled.size() == 1 ? " task: " : " tasks: ")
                + quote(cancelled) + ". Their resources were released."));
    }

    @Override
    public CompletableFuture<Result> cancelEvent(UserAccount by, int eventId) {
        EventItem event = findEvent(eventId);
        if (event.getStatus() != EventStatus.OPEN) {
            return done(Result.failed("The event has already ended."));
        }
        List<TaskItem> open = event.getTasks().stream().filter(t -> !t.isFinal()).toList();
        log(event, by.getFullName(), "Cancelled the event"
                + (open.isEmpty() ? "" : ", " + quote(open) + " and released their resources"));
        open.forEach(this::cancel);
        event.setStatus(EventStatus.CANCELLED);
        event.setEndedAt(LocalDateTime.now());
        return changed(Result.ok("Event “" + event.getName() + "” was cancelled."));
    }

    @Override
    public CompletableFuture<Result> closeEvent(UserAccount by, int eventId) {
        return after(800, () -> {
            EventItem event = findEvent(eventId);
            if (event.getStatus() != EventStatus.OPEN || !event.canClose()) {
                return Result.failed("The event can't be closed now.");
            }
            if (rejectSettlement) {
                rejectSettlement = false;
                log(event, "Settlement system", "Settlement rejected");
                return Result.failed("**The settlement was rejected, so the event is still open.** "
                        + "You can send it again now, or go back and try later.");
            }
            event.setTransaction("TX-" + (48200 + eventId));
            log(event, "Settlement system", "Settlement approved, transaction " + event.getTransaction());
            log(event, by.getFullName(), "Closed the event");
            event.setStatus(EventStatus.CLOSED);
            event.setEndedAt(LocalDateTime.now());
            return Result.ok("Event “" + event.getName() + "” is closed. The settlement was approved, transaction "
                    + event.getTransaction() + ".");
        });
    }

    // ------------------------------------------------------------------ field commander and crew member

    @Override
    public CompletableFuture<Result> reportCompletion(UserAccount by, int taskId) {
        AssignedTask found = findTask(taskId);
        TaskItem task = found.task();
        if (task.getStatus() != TaskStatus.ACTIVE || task.getCommander() != by.getTeamMember()) {
            return done(Result.failed("Only the commander of an active task can report its completion."));
        }
        if (!task.getMissing().isEmpty()) {
            return done(Result.failed("Task is missing a required resource"));
        }
        complete(found);
        return changed(Result.ok(quote(task) + " is completed. Its resources were released, and the dispatcher can see it now."));
    }

    @Override
    public CompletableFuture<Result> reportMalfunction(UserAccount by, int taskId, int equipmentId) {
        ResourceItem item = findResource(equipmentId);
        if (!findTask(taskId).task().uses(item) || findTask(taskId).task().getStatus() != TaskStatus.ACTIVE) {
            return done(Result.failed(item.getName() + " is no longer part of this task, so nothing was reported."));
        }
        lose(item, ResourceStatus.OUT_OF_SERVICE, by.getFullName(), by.getTeamMember());
        return changed(Result.ok("The fault in " + item.getName() + " was reported. The dispatcher has been alerted."));
    }

    @Override
    public CompletableFuture<Result> startShift(UserAccount by, boolean available) {
        by.getTeamMember().setShiftStart(LocalDateTime.now());
        update(by.getTeamMember(), available ? ResourceStatus.AVAILABLE : ResourceStatus.UNAVAILABLE, null, by.getFullName());
        return changed(Result.ok("Your shift has started" + (available
                ? ", and you are available for tasks." : ". Report when you are available.")));
    }

    @Override
    public CompletableFuture<Result> reportReadiness(UserAccount by, boolean available) {
        ResourceItem person = by.getTeamMember();
        if (available) {
            if (person.getStatus() == ResourceStatus.UNAVAILABLE) {
                update(person, ResourceStatus.AVAILABLE, null, by.getFullName());
            }
            return changed(Result.ok("You are now available for tasks."));
        }
        boolean wasAssigned = lose(person, ResourceStatus.UNAVAILABLE, by.getFullName(), person);
        return changed(Result.ok("You are marked as not available."
                + (wasAssigned ? " The dispatcher has been alerted to replace you." : "")));
    }

    // ------------------------------------------------------------------ logistics officer

    @Override
    public CompletableFuture<Result> takeOutOfService(UserAccount by, int resourceId, String reason) {
        ResourceItem item = findResource(resourceId);
        if (isTakenNow(item)) {
            return changed(Result.failed(takenDuringUpdateText(item)));
        }
        ResourceStatus oldStatus = item.getStatus();
        String oldReason = item.getReason();
        boolean wasAssigned = lose(item, item.isCrew() ? ResourceStatus.UNAVAILABLE : ResourceStatus.OUT_OF_SERVICE,
                by.getFullName(), null);
        item.setReason(reason);
        String text = item.getName() + (item.isCrew() ? " is not available (" + reason.toLowerCase(Locale.ROOT) + ")."
                : " is marked as faulty / in maintenance.");
        if (wasAssigned) {
            return changed(Result.ok(text + " The dispatcher has been alerted."));
        }
        return changed(Result.undoable(text, undo(item, () -> update(item, oldStatus, oldReason, by.getFullName()))));
    }

    @Override
    public CompletableFuture<Result> returnToService(UserAccount by, int resourceId) {
        ResourceItem item = findResource(resourceId);
        ResourceStatus oldStatus = item.getStatus();
        String oldReason = item.getReason();
        update(item, ResourceStatus.AVAILABLE, null, by.getFullName());
        return changed(Result.undoable(item.getName() + " is " + (item.isCrew() ? "available." : "back in service."),
                undo(item, () -> update(item, oldStatus, oldReason, by.getFullName()))));
    }

    @Override
    public CompletableFuture<Result> transferEquipment(UserAccount by, int resourceId, String station) {
        ResourceItem item = findResource(resourceId);
        if (isTakenNow(item) || item.getStatus() == ResourceStatus.RESERVED) {
            return changed(Result.failed(takenDuringUpdateText(item)));
        }
        String from = item.getStation();
        item.setStation(station);
        update(item, item.getStatus(), item.getReason(), by.getFullName());
        return changed(Result.undoable(item.getName() + " was moved from " + from + " to " + station + ".", undo(item, () -> {
            item.setStation(from);
            update(item, item.getStatus(), item.getReason(), by.getFullName());
        })));
    }

    /** An update of a resource can be undone only while no dispatcher has reserved it. */
    private static Supplier<Result> undo(ResourceItem item, Runnable restore) {
        return () -> {
            if (item.getStatus() == ResourceStatus.RESERVED) {
                return Result.failed(item.getName() + " was reserved in the meantime, so the change can't be undone.");
            }
            restore.run();
            return Result.ok("The change to " + item.getName() + " was undone.");
        };
    }

    private boolean isTakenNow(ResourceItem item) {
        if (reserveItemOnUpdate && item.isAvailable()) {
            reserveItemOnUpdate = false;
            item.setStatus(ResourceStatus.RESERVED);
            return true;
        }
        return false;
    }

    private static String takenDuringUpdateText(ResourceItem item) {
        return "**Nothing was changed.** A dispatcher has just reserved " + item.getName() + ". The table is up to date now.";
    }

    // ------------------------------------------------------------------ system administrator

    @Override
    public CompletableFuture<Result> saveUser(UserAccount by, int userId, String fullName, String username, UserRole role,
                                              ResourceItem teamMember, String password) {
        if (data.users.stream().anyMatch(u -> u.getId() != userId && u.getUsername().equals(username))) {
            return done(Result.failed("This user name is taken. Choose another one."));
        }
        UserAccount user = data.users.stream().filter(u -> u.getId() == userId).findFirst().orElse(null);
        boolean isNew = user == null;
        if (isNew) {
            user = new UserAccount(data.users.size() + 1, fullName, username, role);
            data.users.add(user);
        }
        user.setFullName(fullName);
        user.setUsername(username);
        user.setRole(role);
        user.setTeamMember(teamMember);
        if (!password.isEmpty()) {
            data.passwords.put(user.getId(), password);
            user.setPasswordSet(true);
        }
        return changed(Result.created(user.getId(), isNew ? fullName + " can now sign in as " + username + "."
                : "The account of " + fullName + " was updated."));
    }

    @Override
    public CompletableFuture<Result> setUserEnabled(UserAccount by, int userId, boolean enabled) {
        UserAccount user = data.users.stream().filter(u -> u.getId() == userId).findFirst().orElseThrow();
        if (user == by) {
            return done(Result.failed("You can't disable your own account."));
        }
        user.setEnabled(enabled);
        return changed(Result.undoable("The account of " + user.getFullName() + " is " + (enabled ? "enabled." : "disabled."),
                () -> {
                    user.setEnabled(!enabled);
                    return Result.ok("The account of " + user.getFullName() + " is " + (enabled ? "disabled" : "enabled") + " again.");
                }));
    }

    @Override
    public ReportData getReport(ReportType type, YearMonth month) {
        return reports.get(type + "/" + month);
    }

    @Override
    public CompletableFuture<Result> requestReport(UserAccount by, ReportType type, YearMonth month) {
        if (!month.isBefore(YearMonth.now())) {
            return done(Result.failed("Choose a month that has already ended."));
        }
        reports.put(type + "/" + month, generate(type, month, LocalDateTime.now(), true));
        return changed(Result.ok("The report was generated."));
    }

    private ReportData generate(ReportType type, YearMonth month, LocalDateTime at, boolean onRequest) {
        return switch (type) {
            case SLA -> generateSla(month, at, onRequest);
            case UTILIZATION -> generateUtilization(month, at, onRequest);
        };
    }

    private ReportData generateSla(YearMonth month, LocalDateTime at, boolean onRequest) {
        Map<EventType, List<Long>> minutes = new java.util.EnumMap<>(EventType.class);
        for (EventItem event : data.events) {
            if (event.getStatus() == EventStatus.CLOSED && YearMonth.from(event.getEndedAt()).equals(month)) {
                event.getTasks().stream().filter(t -> t.getStatus() == TaskStatus.COMPLETED).map(TaskItem::getEndedAt)
                        .max(Comparator.naturalOrder()).ifPresent(end -> minutes
                                .computeIfAbsent(event.getType(), k -> new ArrayList<>())
                                .add(java.time.Duration.between(event.getOpenedAt(), end).toMinutes()));
            }
        }
        Map<EventType, Long> average = new java.util.EnumMap<>(EventType.class);
        minutes.forEach((type, list) -> average.put(type, Math.round(list.stream().mapToLong(m -> m).average().orElse(0))));
        long longest = average.values().stream().mapToLong(m -> m).max().orElse(1);
        List<ReportData.Row> rows = average.entrySet().stream().map(e -> new ReportData.Row(e.getKey().getIcon(),
                e.getKey().getLabel(), (double) e.getValue() / longest,
                String.format("%02d:%02d", e.getValue() / 60, e.getValue() % 60),
                String.valueOf(minutes.get(e.getKey()).size()))).toList();
        return new ReportData(at, onRequest, "Average time from opening an event until its last completed task. "
                + "Only events closed in this month are included.", rows.isEmpty() ? List.of()
                : List.of(new ReportData.Section(null, "Event type", "Average time (hh:mm)", "Closed events", rows)));
    }

    /** The percentages are invented. The real report will be calculated from the reservations in the database. */
    private ReportData generateUtilization(YearMonth month, LocalDateTime at, boolean onRequest) {
        List<ReportData.Section> sections = new ArrayList<>();
        if (!month.isBefore(YearMonth.now().minusMonths(3))) {
            for (boolean crew : new boolean[]{false, true}) {
                List<ReportData.Row> rows = new ArrayList<>();
                for (ResourceKind kind : ResourceKind.of(crew)) {
                    int percent = 18 + (month.getMonthValue() * 31 + kind.getLabel().length() * 17 + rows.size() * 23) % 57;
                    rows.add(new ReportData.Row(kind.getIcon(), kind.getLabel(), percent / 100.0, percent + "%", null));
                }
                sections.add(new ReportData.Section(crew ? "People" : "Equipment", crew ? "Role" : "Type",
                        "Share of the month reserved", null, rows));
            }
        }
        return new ReportData(at, onRequest, "The share of the month in which resources were reserved for tasks.", sections);
    }

    @Override
    public LoadPreview checkDataFile(String fileName, String content) {
        return new DataFileReader(data.resources, data.users).read(fileName, content);
    }

    @Override
    public CompletableFuture<Result> loadInitialData(UserAccount by, LoadPreview preview) {
        List<LoadPreview.Row> rows = preview.validRows();
        Set<Integer> used = data.resources.stream().map(ResourceItem::getId).collect(Collectors.toCollection(HashSet::new));
        // "Generator 146" keeps the number 146 as its ID, so these numbers are not given to other rows
        Set<Integer> numbered = rows.stream().filter(r -> r.kind().equals("equipment")).map(r -> numberInName(r.name()))
                .collect(Collectors.toSet());
        int next = Math.max(used.stream().mapToInt(i -> i).max().orElse(0), numbered.stream().mapToInt(i -> i).max().orElse(0));
        int newUsers = 0;
        for (LoadPreview.Row row : rows) {
            if (row.kind().equals("user")) {
                continue;
            }
            boolean crew = row.kind().equals("crew");
            int number = crew ? 0 : numberInName(row.name());
            int id = number > 0 && !used.contains(number) ? number : ++next;
            used.add(id);
            ResourceItem item = new ResourceItem(id, DataFileReader.findKind(row.type(), crew), row.name(), row.station());
            update(item, ResourceStatus.AVAILABLE, null, by.getFullName());
            data.resources.add(item);
        }
        for (LoadPreview.Row row : rows) {
            if (row.kind().equals("user")) {
                UserRole role = DataFileReader.findRole(row.type());
                UserAccount user = new UserAccount(data.users.size() + 1, row.name(), row.username(), role);
                if (role.needsTeamMember()) {
                    user.setTeamMember(data.resources.stream().filter(r -> r.isCrew() && r.getName().equals(row.name()))
                            .findFirst().orElse(null));
                }
                data.users.add(user);
                newUsers++;
            }
        }
        return changed(Result.ok("Loaded " + rows.size() + (rows.size() == 1 ? " row." : " rows.") + (newUsers == 0 ? ""
                : " Set a password for the " + newUsers + (newUsers == 1 ? " new user" : " new users") + " in User accounts.")));
    }

    private static int numberInName(String name) {
        return name.matches(".* \\d{1,6}") ? Integer.parseInt(name.substring(name.lastIndexOf(' ') + 1)) : 0;
    }

    // ------------------------------------------------------------------ shared rules

    private void activate(TaskItem task, List<ResourceItem> chosen) {
        for (int i = 0; i < chosen.size(); i++) {
            task.getResourcePackage().get(i).setResource(chosen.get(i));
            chosen.get(i).setStatus(ResourceStatus.RESERVED);
        }
        task.setStatus(TaskStatus.ACTIVE);
        task.setStartedAt(LocalDateTime.now());
    }

    private void release(TaskItem task) {
        for (Requirement need : task.getResourcePackage()) {
            if (need.getResource() != null && need.getResource().getStatus() == ResourceStatus.RESERVED) {
                need.getResource().setStatus(ResourceStatus.AVAILABLE);
            }
        }
    }

    private void cancel(TaskItem task) {
        if (task.getStatus() == TaskStatus.ACTIVE) {
            for (Requirement need : task.getResourcePackage()) {
                if (need.getResource() != null && need.getKind().isCrew()) {
                    UserRole role = need.getKind() == ResourceKind.FIELD_COMMANDER
                            ? UserRole.FIELD_COMMANDER : UserRole.FIELD_CREW_MEMBER;
                    alert(new Alert(role, need.getResource(), false,
                            "The dispatcher cancelled " + quote(task) + ". You are available again.", 0));
                }
            }
            release(task);
        }
        if (task.getStartedAt() != null) {
            task.setEndedAt(LocalDateTime.now());
        }
        task.setStatus(TaskStatus.CANCELLED);
    }

    private void complete(AssignedTask found) {
        TaskItem task = found.task();
        String commander = task.getCommander().getName();
        release(task);
        task.setStatus(TaskStatus.COMPLETED);
        task.setEndedAt(LocalDateTime.now());
        log(found.event(), commander, "Reported " + quote(task) + " as completed. Its resources returned to Available");
        List<TaskItem> ready = found.event().getTasks().stream().filter(t -> t.getStatus() == TaskStatus.BLOCKED
                && found.event().getOpenPrerequisites(t).isEmpty()).toList();
        for (TaskItem next : ready) {
            next.setStatus(TaskStatus.READY);
            log(found.event(), "System", quote(next) + " moved from Blocked to Ready");
        }
        alert(new Alert(UserRole.DISPATCHER, null, false, commander + " completed " + quote(task) + ". Its resources were released."
                + (ready.isEmpty() ? "" : " Now ready: " + quote(ready) + "."), ready.isEmpty() ? task.getId() : ready.getFirst().getId()));
        for (Requirement need : task.getResourcePackage()) {
            if (need.getResource() != null && need.getKind().isCrew() && need.getKind() != ResourceKind.FIELD_COMMANDER) {
                alert(new Alert(UserRole.FIELD_CREW_MEMBER, need.getResource(), false,
                        quote(task) + " is completed. You are available again.", 0));
            }
        }
    }

    /**
     * A resource stops working or leaves. If it was in an active task, it is released from it and the
     * dispatchers are alerted. Returns true when it was in a task.
     */
    private boolean lose(ResourceItem item, ResourceStatus status, String who, ResourceItem reporter) {
        AssignedTask found = getAssignedTask(item);
        update(item, status, null, who);
        if (found == null) {
            return false;
        }
        TaskItem task = found.task();
        ResourceItem commander = task.getCommander();
        Requirement need = task.getResourcePackage().stream().filter(r -> r.getResource() == item).findFirst().orElseThrow();
        need.setLostName(item.getName());
        need.setResource(null);
        log(found.event(), who, item.getName() + (item.isCrew() ? " became unavailable" : " was reported faulty")
                + " and was released from " + quote(task));
        boolean isCommander = need.getKind() == ResourceKind.FIELD_COMMANDER;
        alert(new Alert(UserRole.DISPATCHER, null, true, item.isCrew()
                ? item.getName() + ", " + need.getKind().getLabel() + " in " + quote(task) + ", is no longer available. Assign a replacement"
                  + (isCommander ? "." : ", or confirm that it is no longer needed.")
                : item.getName() + " broke down during " + quote(task) + " (" + found.event().getName()
                  + "). Assign a replacement, or confirm that it is no longer needed.", task.getId()));
        if (commander != null && commander != item && commander != reporter) {
            alert(new Alert(UserRole.FIELD_COMMANDER, commander, true, item.getName()
                    + (item.isCrew() ? " is no longer available in " : " was reported faulty in ") + quote(task)
                    + ". The dispatcher has been alerted.", task.getId()));
        }
        if (item.isCrew() && item != reporter) {
            alert(new Alert(isCommander ? UserRole.FIELD_COMMANDER : UserRole.FIELD_CREW_MEMBER, item, true,
                    "Logistics marked you as not available, so you were released from " + quote(task) + ".", 0));
        }
        return true;
    }

    private void alertCrew(AssignedTask found, UserAccount by) {
        for (Requirement need : found.task().getResourcePackage()) {
            if (need.getKind() == ResourceKind.FIELD_COMMANDER) {
                alert(new Alert(UserRole.FIELD_COMMANDER, need.getResource(), false,
                        "You now command " + quote(found.task()) + ".", found.task().getId()));
            } else if (need.getKind().isCrew()) {
                alert(new Alert(UserRole.FIELD_CREW_MEMBER, need.getResource(), false,
                        "You were assigned to " + quote(found.task()) + ".", found.task().getId()));
            }
        }
    }

    private static void update(ResourceItem item, ResourceStatus status, String reason, String who) {
        item.setStatus(status);
        item.setReason(reason);
        item.setUpdatedAt(LocalDateTime.now());
        item.setUpdatedBy(who);
    }

    private static void log(EventItem event, String who, String text) {
        event.getTimeline().add(new LogEntry(LocalDateTime.now(), who, text));
    }

    /** Keeps the alert until a window with the right user takes it. An alert for one person replaces the older one. */
    private void alert(Alert alert) {
        if (alert.person() != null) {
            waitingAlerts.removeIf(a -> a.person() == alert.person());
        }
        waitingAlerts.add(alert);
    }

    // ------------------------------------------------------------------ situations for the demo panel

    public void simulateResourceTaken() {
        takeResourceOnReserve = true;
    }

    public void simulateAllocationConflicts(int conflicts) {
        conflictsOnAllocate = conflicts;
    }

    public void simulateSettlementRejection() {
        rejectSettlement = true;
    }

    public void simulateReservationDuringUpdate() {
        reserveItemOnUpdate = true;
    }

    public void simulateDisconnection(int seconds) {
        setConnected(false);
        PauseTransition wait = new PauseTransition(Duration.seconds(seconds));
        wait.setOnFinished(e -> setConnected(true));
        wait.play();
    }

    private void setConnected(boolean value) {
        connected = value;
        List.copyOf(listeners).forEach(l -> l.onConnectionChanged(value));
    }

    // ------------------------------------------------------------------ helpers

    private AssignedTask find(java.util.function.Predicate<TaskItem> condition) {
        for (EventItem event : data.events) {
            for (TaskItem task : event.getTasks()) {
                if (condition.test(task)) {
                    return new AssignedTask(event, task);
                }
            }
        }
        return null;
    }

    private AssignedTask findTask(int taskId) {
        return find(t -> t.getId() == taskId);
    }

    private EventItem findEvent(int eventId) {
        return data.events.stream().filter(e -> e.getId() == eventId).findFirst().orElse(null);
    }

    private ResourceItem findResource(int id) {
        return data.resources.stream().filter(r -> r.getId() == id).findFirst().orElseThrow();
    }

    static String quote(TaskItem task) {
        return "“" + task.getName() + "”";
    }

    static String quote(Collection<TaskItem> tasks) {
        return tasks.stream().map(DemoService::quote).collect(Collectors.joining(", "));
    }

    static String reservedText(TaskItem task) {
        return "Reserved " + task.getResourcePackage().stream().map(r -> r.getResource().getName())
                .collect(Collectors.joining(", ")) + " for " + quote(task) + ", which moved to Active";
    }

    private static String names(List<ResourceItem> items) {
        return items.stream().map(ResourceItem::getName).collect(Collectors.joining(", "));
    }

    private static String takenText(List<ResourceItem> taken) {
        return "**Nothing was reserved.** Another dispatcher has just reserved " + names(taken)
                + ". The list is up to date now. Choose again and reserve.";
    }

    private static String lower(ResourceKind kind) {
        return kind.getLabel().toLowerCase(Locale.ROOT);
    }

    private static CompletableFuture<Result> done(Result result) {
        return CompletableFuture.completedFuture(result);
    }

    /** Answers, and tells every window that the data changed. */
    private CompletableFuture<Result> changed(Result result) {
        CompletableFuture<Result> answer = done(wrapUndo(result));
        // Later, so that the window that asked handles its own answer first
        javafx.application.Platform.runLater(this::notifyChanged);
        return answer;
    }

    private Result wrapUndo(Result result) {
        if (result.undo() == null) {
            return result;
        }
        return Result.undoable(result.message(), () -> {
            Result undone = result.undo().get();
            notifyChanged();
            return undone;
        });
    }

    private void notifyChanged() {
        List.copyOf(listeners).forEach(ServiceListener::onDataChanged);
    }

    private CompletableFuture<Result> after(int millis, Supplier<Result> action) {
        CompletableFuture<Result> answer = new CompletableFuture<>();
        PauseTransition wait = new PauseTransition(Duration.millis(millis));
        wait.setOnFinished(e -> {
            Result result = action.get();
            answer.complete(result);
            notifyChanged();
        });
        wait.play();
        return answer;
    }
}
