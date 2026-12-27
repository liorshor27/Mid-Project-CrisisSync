package client.demo;

import client.model.EventItem;
import client.model.EventStatus;
import client.model.EventType;
import client.model.LogEntry;
import client.model.Requirement;
import client.model.ResourceItem;
import client.model.ResourceKind;
import client.model.ResourceStatus;
import client.model.Stations;
import client.model.TaskItem;
import client.model.TaskStatus;
import client.model.UserAccount;
import client.model.UserRole;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Invented data for trying the screens: people, equipment, users, three open events and past events. */
final class SampleData {

    static final String PASSWORD = "demo1234";

    final List<ResourceItem> resources = new ArrayList<>();
    final List<EventItem> events = new ArrayList<>();
    final List<UserAccount> users = new ArrayList<>();
    final Map<Integer, String> passwords = new LinkedHashMap<>();
    private final LocalDateTime now = LocalDateTime.now();

    SampleData() {
        createResources();
        createOpenEvents();
        createPastEvents();
        createUsers();
        events.forEach(this::createTimeline);
    }

    // ----- resources -----

    private void createResources() {
        addCrew(ResourceKind.FIELD_COMMANDER, "Noa Levi", "Omar Haddad", "Dana Mizrahi", "Eitan Peretz",
                "Rami Khoury", "Yael Stern", "Gil Avraham");
        addCrew(ResourceKind.PARAMEDIC, "Tamar Cohen", "Sami Nasser", "Ido Bar", "Maya Katz", "Lina Saleh");
        addCrew(ResourceKind.HEAVY_EQUIPMENT_OPERATOR, "Avi Dahan", "Yosef Amar", "Nir Shaked", "Wael Awad");
        addCrew(ResourceKind.FIREFIGHTER, "Amit Regev", "Shir Golan", "Tal Biton", "Adam Zohar", "Hila Oren", "Karim Said");
        addCrew(ResourceKind.HAZMAT_SPECIALIST, "Ronit Paz", "Dor Elbaz", "Nadav Sela");
        addCrew(ResourceKind.RESCUER, "Ofer Hadad", "Michal Tzur", "Yuval Naor", "Fadi Mansour", "Rotem Gal");

        List<String> stations = Stations.all();
        List<ResourceKind> types = ResourceKind.of(false);
        for (int t = 0; t < types.size(); t++) {
            for (int i = 0; i < 5; i++) {
                int id = 101 + t * 10 + i;
                ResourceItem item = new ResourceItem(id, types.get(t), types.get(t).getLabel() + " " + id,
                        stations.get((i * 3 + t) % stations.size()));
                item.setEngineHours(180 + resources.size() * 137 % 1500);
                resources.add(item);
            }
        }
        for (int i = 0; i < resources.size(); i++) {
            resources.get(i).setUpdatedAt(now.minusMinutes(40 + i * 53 % 900));
            resources.get(i).setUpdatedBy("Shai Mor");
        }
        find("Bulldozer 122").setStatus(ResourceStatus.OUT_OF_SERVICE);
    }

    private void addCrew(ResourceKind role, String... names) {
        List<String> stations = Stations.all();
        for (int i = 0; i < names.length; i++) {
            int id = resources.size() + 1;
            resources.add(new ResourceItem(id, role, names[i], stations.get((i * 3 + id + 1) % stations.size())));
        }
    }

    private ResourceItem find(String name) {
        return resources.stream().filter(r -> r.getName().equals(name)).findFirst().orElseThrow();
    }

    private ResourceItem nearestAvailable(ResourceKind kind, String city, TaskItem task) {
        return resources.stream()
                .filter(r -> r.getKind() == kind && r.isAvailable() && !task.uses(r))
                .min(Comparator.comparingLong((ResourceItem r) -> Stations.distanceKm(r.getStation(), city))
                        .thenComparingInt(ResourceItem::getId)).orElseThrow();
    }

    // ----- open events -----

    private void createOpenEvents() {
        ResourceKind commander = ResourceKind.FIELD_COMMANDER;

        EventItem collapse = event(1, "Apartment block collapse", EventType.BUILDING_COLLAPSE, "Haifa", "14 Herzl St", 112);
        completed(collapse, task(collapse, 1, "Secure the perimeter", 30, List.of(), commander, ResourceKind.RESCUER), 105, 80);
        active(collapse, task(collapse, 2, "Debris removal", 90, List.of(1), commander,
                ResourceKind.HEAVY_EQUIPMENT_OPERATOR, ResourceKind.BULLDOZER, ResourceKind.PARAMEDIC), 47);
        task(collapse, 3, "Structural shoring", 60, List.of(1), commander,
                ResourceKind.HEAVY_EQUIPMENT_OPERATOR, ResourceKind.BULLDOZER, ResourceKind.RESCUER).setStatus(TaskStatus.READY);
        active(collapse, task(collapse, 4, "Temporary power", 30, List.of(1), commander, ResourceKind.GENERATOR), 41);
        task(collapse, 5, "Search and rescue", 120, List.of(2, 3), commander,
                ResourceKind.RESCUER, ResourceKind.RESCUER, ResourceKind.PARAMEDIC);
        task(collapse, 6, "Medical evacuation", 45, List.of(5), commander, ResourceKind.PARAMEDIC, ResourceKind.AMBULANCE);

        EventItem fire = event(2, "Warehouse fire", EventType.FIRE, "Tel Aviv", "8 HaMasger St", 35);
        completed(fire, task(fire, 7, "Evacuate the building", 20, List.of(), commander, ResourceKind.FIREFIGHTER), 33, 16);
        active(fire, task(fire, 8, "Fire suppression", 60, List.of(7), commander,
                ResourceKind.FIREFIGHTER, ResourceKind.FIREFIGHTER, ResourceKind.FIRE_TRUCK), 14);
        task(fire, 9, "Treat the injured", 40, List.of(7), commander, ResourceKind.PARAMEDIC, ResourceKind.AMBULANCE)
                .setStatus(TaskStatus.READY);
        task(fire, 10, "Smoke ventilation", 30, List.of(8), commander, ResourceKind.FIREFIGHTER, ResourceKind.GENERATOR);

        EventItem leak = event(3, "Chemical tanker leak", EventType.HAZMAT_LEAK, "Hadera", "Route 4, km 88", 208);
        completed(leak, task(leak, 11, "Isolate the area", 30, List.of(), commander, ResourceKind.HAZMAT_SPECIALIST), 200, 168);
        completed(leak, task(leak, 12, "Contain the leak", 90, List.of(11), commander,
                ResourceKind.HAZMAT_SPECIALIST, ResourceKind.DECONTAMINATION_TENT), 165, 60);
        task(leak, 13, "Air quality survey", 30, List.of(12), commander, ResourceKind.HAZMAT_SPECIALIST)
                .setStatus(TaskStatus.CANCELLED);
    }

    private EventItem event(int id, String name, EventType type, String city, String address, int minutesAgo) {
        EventItem event = new EventItem(id, name, type, city, address, now.minusMinutes(minutesAgo));
        events.add(event);
        return event;
    }

    private static TaskItem task(EventItem event, int id, String name, int minutes, List<Integer> prerequisites,
                                 ResourceKind... needs) {
        TaskItem task = new TaskItem(id, name, TaskStatus.BLOCKED, minutes);
        task.getPrerequisites().addAll(prerequisites);
        for (ResourceKind need : needs) {
            task.getResourcePackage().add(new Requirement(need));
        }
        event.getTasks().add(task);
        return task;
    }

    private void active(EventItem event, TaskItem task, int startedMinutesAgo) {
        for (Requirement need : task.getResourcePackage()) {
            need.setResource(nearestAvailable(need.getKind(), event.getCity(), task));
        }
        task.getResourcePackage().forEach(need -> need.getResource().setStatus(ResourceStatus.RESERVED));
        task.setStatus(TaskStatus.ACTIVE);
        task.setStartedAt(now.minusMinutes(startedMinutesAgo));
    }

    private void completed(EventItem event, TaskItem task, int startedMinutesAgo, int endedMinutesAgo) {
        active(event, task, startedMinutesAgo);
        task.getResourcePackage().forEach(need -> need.getResource().setStatus(ResourceStatus.AVAILABLE));
        task.setStatus(TaskStatus.COMPLETED);
        task.setEndedAt(now.minusMinutes(endedMinutesAgo));
    }

    // ----- past events -----

    private void createPastEvents() {
        Random random = new Random(11); // fixed seed: the same past events on every run
        past(random, 3, 4, 8, EventType.FIRE, "Paint shop fire", "Netanya", "12 Hadarim St", false);
        past(random, 3, 11, 17, EventType.ROAD_ACCIDENT, "Bus and truck collision", "Afula", "Route 65, km 31", false);
        past(random, 3, 19, 3, EventType.HAZMAT_LEAK, "Ammonia leak at cold store", "Acre", "5 HaTa'asiya St", false);
        past(random, 3, 25, 21, EventType.FIRE, "Roof fire", "Haifa", "30 Moriah Ave", false);
        past(random, 2, 3, 7, EventType.ROAD_ACCIDENT, "Highway pile-up", "Hadera", "Route 2, km 46", false);
        past(random, 2, 9, 13, EventType.BUILDING_COLLAPSE, "Scaffold collapse", "Tel Aviv", "71 Allenby St", false);
        past(random, 2, 14, 15, EventType.NATURAL_DISASTER, "Flash flood", "Karmiel", "Nahal Hilazon St", false);
        past(random, 2, 20, 10, EventType.FIRE, "False alarm at school", "Nesher", "3 HaBanim St", true);
        past(random, 2, 27, 15, EventType.FIRE, "Forest edge fire", "Nesher", "Carmel slopes", false);
        past(random, 1, 2, 9, EventType.FIRE, "Kitchen fire at hotel", "Tel Aviv", "98 HaYarkon St", false);
        past(random, 1, 8, 18, EventType.ROAD_ACCIDENT, "Motorcycle accident", "Haifa", "Freud Rd", false);
        past(random, 1, 13, 6, EventType.HAZMAT_LEAK, "Gas leak in factory", "Acre", "22 HaMelacha St", false);
        past(random, 1, 17, 20, EventType.BUILDING_COLLAPSE, "Retaining wall collapse", "Karmiel", "9 HaGalil St", false);
        past(random, 1, 22, 12, EventType.ROAD_ACCIDENT, "Reported crash, not found", "Netanya", "Route 57", true);
        past(random, 1, 26, 4, EventType.FIRE, "Warehouse yard fire", "Hadera", "14 Ahad Ha'am St", false);
    }

    private void past(Random random, int monthsAgo, int day, int hour, EventType type, String name, String city,
                      String address, boolean cancelled) {
        LocalDateTime opened = LocalDate.now().withDayOfMonth(1).minusMonths(monthsAgo).withDayOfMonth(day)
                .atTime(hour, random.nextInt(60));
        int id = 300 + events.size();
        EventItem event = new EventItem(id, name, type, city, address, opened);
        ResourceKind commander = ResourceKind.FIELD_COMMANDER;
        int taskId = 1000 + id * 2;
        switch (type) {
            case BUILDING_COLLAPSE -> {
                task(event, taskId, "Clear the entrance", 60, List.of(), commander,
                        ResourceKind.HEAVY_EQUIPMENT_OPERATOR, ResourceKind.BULLDOZER);
                task(event, taskId + 1, "Search and rescue", 140, List.of(taskId), commander,
                        ResourceKind.RESCUER, ResourceKind.RESCUER, ResourceKind.PARAMEDIC);
            }
            case FIRE -> {
                task(event, taskId, "Evacuate residents", 25, List.of(), commander, ResourceKind.FIREFIGHTER);
                task(event, taskId + 1, "Fire suppression", 95, List.of(taskId), commander,
                        ResourceKind.FIREFIGHTER, ResourceKind.FIREFIGHTER, ResourceKind.FIRE_TRUCK);
            }
            case ROAD_ACCIDENT -> {
                task(event, taskId, "Free the passengers", 35, List.of(), commander, ResourceKind.RESCUER, ResourceKind.PARAMEDIC);
                task(event, taskId + 1, "Evacuate the injured", 30, List.of(taskId), commander,
                        ResourceKind.PARAMEDIC, ResourceKind.AMBULANCE);
            }
            case HAZMAT_LEAK -> {
                task(event, taskId, "Isolate the area", 40, List.of(), commander, ResourceKind.HAZMAT_SPECIALIST);
                task(event, taskId + 1, "Contain the leak", 130, List.of(taskId), commander,
                        ResourceKind.HAZMAT_SPECIALIST, ResourceKind.DECONTAMINATION_TENT);
            }
            case NATURAL_DISASTER -> {
                task(event, taskId, "Restore power to shelters", 80, List.of(), commander, ResourceKind.GENERATOR);
                task(event, taskId + 1, "Clear blocked roads", 160, List.of(taskId), commander,
                        ResourceKind.HEAVY_EQUIPMENT_OPERATOR, ResourceKind.BULLDOZER);
            }
        }
        LocalDateTime time = opened.plusMinutes(12);
        for (TaskItem task : event.getTasks()) {
            task.setStatus(cancelled ? TaskStatus.CANCELLED : TaskStatus.COMPLETED);
            if (!cancelled) {
                for (Requirement need : task.getResourcePackage()) {
                    List<ResourceItem> options = resources.stream()
                            .filter(r -> r.getKind() == need.getKind() && !task.uses(r)).toList();
                    need.setResource(options.get(random.nextInt(options.size())));
                }
                task.setStartedAt(time);
                task.setEndedAt(time.plusMinutes(Math.round(task.getEstimatedMinutes() * (0.75 + random.nextDouble() * 0.7))));
                time = task.getEndedAt().plusMinutes(6);
            }
        }
        event.setStatus(cancelled ? EventStatus.CANCELLED : EventStatus.CLOSED);
        event.setEndedAt(time.plusMinutes(cancelled ? 14 : 48));
        event.setTransaction(cancelled ? null : "TX-" + (47100 + events.size() * 37));
        events.add(event);
    }

    // ----- timelines -----

    private void createTimeline(EventItem event) {
        String dispatcher = "Roni Adler";
        List<LogEntry> log = event.getTimeline();
        log.add(new LogEntry(event.getOpenedAt(), dispatcher, "Opened the event"));
        int minute = 1;
        for (TaskItem task : event.getTasks()) {
            log.add(new LogEntry(event.getOpenedAt().plusMinutes(++minute), dispatcher, "Added task " + DemoService.quote(task)));
            if (task.getStartedAt() != null) {
                log.add(new LogEntry(task.getStartedAt(), dispatcher, DemoService.reservedText(task)));
            }
            if (task.getStatus() == TaskStatus.COMPLETED) {
                log.add(new LogEntry(task.getEndedAt(), task.getCommander().getName(), "Reported " + DemoService.quote(task)
                        + " as completed. Its resources returned to Available"));
            }
        }
        LocalDateTime end = event.getEndedAt() == null ? now.minusMinutes(50) : event.getEndedAt();
        List<TaskItem> cancelled = event.getTasks().stream().filter(t -> t.getStatus() == TaskStatus.CANCELLED).toList();
        if (!cancelled.isEmpty()) {
            log.add(new LogEntry(end.minusMinutes(9), dispatcher, "Cancelled " + DemoService.quote(cancelled)));
        }
        if (event.getStatus() == EventStatus.CLOSED) {
            log.add(new LogEntry(end.minusMinutes(1), "Settlement system",
                    "Settlement approved, transaction " + event.getTransaction()));
            log.add(new LogEntry(end, dispatcher, "Closed the event"));
        } else if (event.getStatus() == EventStatus.CANCELLED) {
            log.add(new LogEntry(end, dispatcher, "Cancelled the event"));
        }
        log.sort(Comparator.comparing(LogEntry::at));
    }

    // ----- users -----

    private void createUsers() {
        user("Roni Adler", "dispatcher", UserRole.DISPATCHER);
        user("Noa Levi", "commander", UserRole.FIELD_COMMANDER);
        user("Yosef Amar", "crew", UserRole.FIELD_CREW_MEMBER);
        user("Maya Katz", "crew2", UserRole.FIELD_CREW_MEMBER);
        user("Shai Mor", "logistics", UserRole.LOGISTICS_OFFICER);
        user("Hagar Lavi", "admin", UserRole.SYSTEM_ADMINISTRATOR);
        user("Guy Sasson", "dispatcher2", UserRole.DISPATCHER);
        user("Rami Khoury", "rkhoury", UserRole.FIELD_COMMANDER);
        user("Ido Bar", "ibar", UserRole.FIELD_CREW_MEMBER).setEnabled(false);

        find("Yosef Amar").setShiftStart(now.minusMinutes(190));
        find("Maya Katz").setStatus(ResourceStatus.UNAVAILABLE);
        find("Maya Katz").setReason("Shift not started");
        find("Hila Oren").setStatus(ResourceStatus.UNAVAILABLE);
        find("Hila Oren").setReason("Vacation");
    }

    private UserAccount user(String fullName, String username, UserRole role) {
        UserAccount user = new UserAccount(users.size() + 1, fullName, username, role);
        user.setTeamMember(role.needsTeamMember() ? find(fullName) : null);
        user.setPasswordSet(true);
        passwords.put(user.getId(), PASSWORD);
        users.add(user);
        return user;
    }
}
