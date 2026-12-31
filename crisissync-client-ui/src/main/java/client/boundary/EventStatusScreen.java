package client.boundary;

import client.control.CrisisSyncService;
import client.model.EventItem;
import client.model.Requirement;
import client.model.ResourceKind;
import client.model.TaskItem;
import client.model.TaskStatus;
import client.model.UserAccount;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The live picture of the open events: the list of events, the task tree of the selected event, and the
 * details of the selected task. The Dispatcher and the Field Commander see the same picture with
 * different actions, so each of them has a subclass that adds only its own actions.
 */
abstract class EventStatusScreen implements RoleScreen {

    private static final double NARROW_WIDTH = 760;

    final ClientWindow window;
    final CrisisSyncService service;
    final UserAccount user;

    private final StackPane view = new StackPane();
    private final Map<Integer, Integer> selectedTasks = new HashMap<>();
    /** Which resource lists the user opened or closed, by task and status. */
    private final Map<String, Boolean> openedPackages = new HashMap<>();
    private int selectedEventId;
    private boolean narrow;

    EventStatusScreen(ClientWindow window) {
        this.window = window;
        this.service = window.getService();
        this.user = window.getUser();
        view.widthProperty().addListener((o, old, width) -> {
            boolean nowNarrow = isNarrow();
            if (nowNarrow != narrow) {
                narrow = nowNarrow;
                Platform.runLater(this::refresh);
            }
        });
    }

    // ----- what each role adds -----

    abstract String listTitle(int count);

    abstract Node emptyView();

    /** Buttons above the list of events. */
    abstract List<Node> listActions();

    /** Tags on an event that only this role needs. */
    abstract List<Node> eventHints(EventItem event);

    /** Buttons for the whole event. */
    abstract List<Node> eventActions(EventItem event);

    /** What can be done with the selected task in its current state. */
    abstract List<Node> taskActions(EventItem event, TaskItem task);

    /** What can be done about a resource that was lost during the task. */
    abstract List<Node> missingResourceActions(EventItem event, TaskItem task, Requirement missing);

    /** Buttons below the details of the task. */
    abstract List<Node> taskFooter(TaskItem task);

    boolean isOwnTask(TaskItem task) {
        return false;
    }

    // ----- selection -----

    EventItem getSelectedEvent() {
        List<EventItem> events = service.getOpenEvents(user);
        return events.stream().filter(e -> e.getId() == selectedEventId).findFirst()
                .orElse(events.isEmpty() ? null : events.getFirst());
    }

    TaskItem getSelectedTask() {
        EventItem event = getSelectedEvent();
        if (event == null || event.getTasks().isEmpty()) {
            return null;
        }
        TaskItem selected = event.findTask(selectedTasks.getOrDefault(event.getId(), 0));
        if (selected == null) {
            selected = firstImportantTask(event);
            selectedTasks.put(event.getId(), selected.getId());
        }
        return selected;
    }

    /** First a task with a missing resource, then a ready one, then the first one. */
    TaskItem firstImportantTask(EventItem event) {
        return event.getTasks().stream().filter(t -> !t.getMissing().isEmpty()).findFirst()
                .orElseGet(() -> event.getTasks().stream().filter(t -> t.getStatus() == TaskStatus.READY).findFirst()
                        .orElse(event.getTasks().getFirst()));
    }

    void select(int eventId, int taskId) {
        selectedEventId = eventId;
        if (taskId != 0) {
            selectedTasks.put(eventId, taskId);
        }
    }

    @Override
    public Runnable goToTask(int taskId) {
        TaskItem current = getSelectedTask();
        if (current != null && current.getId() == taskId) {
            return null; // already there
        }
        for (EventItem event : service.getOpenEvents(user)) {
            if (event.findTask(taskId) != null) {
                return () -> {
                    select(event.getId(), taskId);
                    window.refresh();
                    focus("task-" + taskId);
                };
            }
        }
        return null;
    }

    void focus(String id) {
        Node node = view.lookup("#" + id);
        if (node != null) {
            node.requestFocus();
        }
    }

    // ----- drawing -----

    @Override
    public Node getView() {
        return view;
    }

    private boolean isNarrow() {
        return view.getWidth() > 0 && view.getWidth() < NARROW_WIDTH * window.getTextScale();
    }

    @Override
    public void refresh() {
        narrow = isNarrow();
        EventItem event = getSelectedEvent();
        Node content = event == null ? emptyView() : buildEvent(event);
        VBox main = new VBox(content);
        main.setStyle("-fx-padding: 1.2em 1.3em 1.8em 1.3em;");
        BorderPane page = new BorderPane();
        ScrollPane scroll;
        if (narrow) { // one column: the list of events, and the selected event below it
            scroll = Ui.scroll(new VBox(buildEventList(), main));
        } else {
            scroll = Ui.scroll(main);
            ScrollPane listScroll = Ui.scroll(buildEventList());
            listScroll.setId("list-scroll");
            listScroll.setFitToHeight(true);
            listScroll.setPrefWidth(238 * window.getTextScale());
            page.setLeft(listScroll);
        }
        scroll.setId("event-scroll");
        page.setCenter(scroll);
        ClientWindow.replaceContent(view, page);
    }

    private Node buildEventList() {
        List<EventItem> events = service.getOpenEvents(user);
        VBox list = new VBox(10, Ui.heading("h2", "siren", listTitle(events.size())));
        list.getChildren().addAll(listActions());
        EventItem selected = getSelectedEvent();
        WrapRow cards = new WrapRow(200 * window.getTextScale(), 10);
        for (EventItem event : events) {
            cards.getChildren().add(buildEventCard(event, event == selected));
        }
        list.getChildren().add(cards);
        return Ui.styled(list, "sidebar");
    }

    private Node buildEventCard(EventItem event, boolean selected) {
        String progress = event.count(TaskStatus.COMPLETED) + " of " + event.getTasks().size() + " tasks completed";
        CardButton card = new CardButton("event-" + event.getId(), event.getName() + ", " + event.getType().getLabel()
                + ", " + event.getCity() + ", " + progress + (selected ? ", selected" : ""), () -> {
            select(event.getId(), 0);
            window.refresh();
        }, Ui.iconLabel(event.getType().getIcon(), event.getName(), "strong"),
                Ui.label(event.getType().getLabel() + ", " + event.getCity(), "secondary", "small"),
                Ui.label(progress, "small"));
        if (event.getTasks().stream().anyMatch(t -> !t.getMissing().isEmpty())) {
            card.getChildren().add(Ui.tag("warning", "Replacement needed"));
        }
        long late = event.getTasks().stream().filter(TaskItem::isOverdue).count();
        if (late > 0) {
            card.getChildren().add(Ui.tag("clock", late + " over time"));
        }
        card.getChildren().addAll(eventHints(event));
        card.getStyleClass().add("event-card");
        if (selected) {
            card.getStyleClass().add("selected");
        }
        return card;
    }

    private Node buildEvent(EventItem event) {
        FlowPane facts = new FlowPane(22, 6, Ui.label(event.getType().getLabel()),
                Ui.iconLabel("pin", event.getAddress() + ", " + event.getCity()),
                Ui.iconLabel("clock", "Opened " + Ui.duration(Duration.between(event.getOpenedAt(),
                        LocalDateTime.now()).toMinutes()) + " ago"));
        VBox page = new VBox(12, Ui.heading("h1", event.getType().getIcon(), event.getName()), facts, buildProgress(event));
        page.getChildren().addAll(eventActions(event));

        TaskItem task = getSelectedTask();
        VBox treeSection = new VBox(8, Ui.heading("h2", "tree", "Tasks"), buildTree(event, task));
        if (task == null) {
            page.getChildren().add(treeSection);
            return page;
        }
        MainAndSide work = new MainAndSide(treeSection, buildTask(event, task), false);
        work.setWidths(480 * window.getTextScale(), 290 * window.getTextScale());
        page.getChildren().add(work);
        return page;
    }

    private Node buildProgress(EventItem event) {
        long completed = event.count(TaskStatus.COMPLETED);
        int all = event.getTasks().size();
        StackPane track = Ui.styled(new StackPane(), "progress-track");
        Region value = Ui.styled(new Region(), "progress-value");
        track.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        track.getChildren().add(value);
        track.setMinHeight(8);
        track.setMaxWidth(460);
        value.maxWidthProperty().bind(track.widthProperty().multiply(all == 0 ? 0 : (double) completed / all));
        return new VBox(6, Ui.rich("**" + completed + " of " + all + "** tasks completed"), track);
    }

    private Node buildTree(EventItem event, TaskItem selected) {
        if (event.getTasks().isEmpty()) {
            return Ui.box("info", "No tasks yet. Add the first task to start planning the response.");
        }
        TaskTreePane tree = new TaskTreePane(event, selected.getId(), window.getTextScale(),
                task -> buildTaskCard(event, task, task == selected));
        ScrollPane scroll = new ScrollPane(tree);
        scroll.setId("tree-scroll");
        scroll.setFitToWidth(true);
        scroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setFocusTraversable(false);
        // As tall as the tree, with room for the horizontal scroll bar
        tree.heightProperty().addListener((o, old, height) -> scroll.setMinHeight(height.doubleValue() + 18));
        return scroll;
    }

    private Node buildTaskCard(EventItem event, TaskItem task, boolean selected) {
        boolean missing = !task.getMissing().isEmpty();
        String status = task.getStatus().getLabel();
        StringBuilder spoken = new StringBuilder(task.getName() + ", " + status);
        List<String> before = event.getTasks().stream().filter(t -> task.getPrerequisites().contains(t.getId()))
                .map(TaskItem::getName).toList();
        if (!before.isEmpty()) {
            spoken.append(", after ").append(String.join(" and ", before));
        }

        CardButton card = new CardButton("task-" + task.getId(), "", () -> {
            select(event.getId(), task.getId());
            window.refresh();
        }, Ui.status(task.getStatus()), Ui.label(task.getName(), "strong"));
        if (isOwnTask(task)) {
            card.getChildren().add(Ui.iconLabel("flag", "Your task", "strong", Ui.styleOf(task.getStatus())));
            spoken.append(", your task");
        }
        boolean started = task.getStartedAt() != null && task.getStatus() != TaskStatus.CANCELLED;
        card.getChildren().add(Ui.label(started
                ? Ui.duration(task.getRunningMinutes()) + " of " + Ui.duration(task.getEstimatedMinutes())
                : "Estimated " + Ui.duration(task.getEstimatedMinutes()), "small"));
        if (!task.isFinal() && task.getCommander() != null) {
            card.getChildren().add(Ui.label(task.getCommander().getName(), "small"));
        }
        if (task.isOverdue()) {
            String over = Ui.duration(task.getRunningMinutes() - task.getEstimatedMinutes()) + " over";
            card.getChildren().add(Ui.tag("clock", over));
            spoken.append(", ").append(over);
        }
        if (missing) {
            card.getChildren().add(Ui.tag("warning", "Replacement needed"));
            card.getStyleClass().add("missing-resource");
            spoken.append(", replacement needed");
        }
        card.setAccessibleText(spoken + (selected ? ", selected" : ""));
        card.getStyleClass().addAll("task-card", "task-" + status.toLowerCase());
        StackPane ring = Ui.styled(new StackPane(card), "task-ring");
        ring.setMinHeight(Region.USE_PREF_SIZE);
        if (selected) {
            ring.getStyleClass().add("ring-" + status.toLowerCase());
        }
        return ring;
    }

    private VBox buildTask(EventItem event, TaskItem task) {
        VBox details = Ui.card(Ui.label(task.getName(), "h2"), Ui.status(task.getStatus()));
        boolean started = task.getStartedAt() != null && task.getStatus() != TaskStatus.CANCELLED;
        details.getChildren().add(Ui.label(started
                ? (task.getStatus() == TaskStatus.ACTIVE ? "Running " : "Took ") + Ui.duration(task.getRunningMinutes())
                  + ", estimated " + Ui.duration(task.getEstimatedMinutes())
                : "Estimated " + Ui.duration(task.getEstimatedMinutes())));
        if (task.isOverdue()) {
            details.getChildren().add(Ui.tag("clock",
                    Ui.duration(task.getRunningMinutes() - task.getEstimatedMinutes()) + " over the estimate"));
        }
        details.getChildren().addAll(taskActions(event, task));
        for (Requirement missing : task.getMissing()) {
            VBox item = new VBox(6, Ui.iconLabel("warning", missing.getKind().getLabel() + " missing", "strong"),
                    Ui.label((missing.getLostName() == null ? "It" : missing.getLostName())
                            + (missing.getKind().isCrew() ? " is no longer available. " : " went out of service. ")
                            + missingExplanation(missing), "small"));
            item.getChildren().addAll(missingResourceActions(event, task, missing));
            details.getChildren().add(Ui.styled(item, "box", "error", "missing-item"));
        }
        details.getChildren().add(buildPackage(task));
        if (task.getStatus() == TaskStatus.ACTIVE) {
            details.getChildren().add(Ui.label(task.getCommander() != null
                    ? task.getCommander().getName() + " reports completion from the field."
                    : "No one can report completion until a Field Commander is assigned.", "secondary", "small"));
        }
        details.getChildren().addAll(taskFooter(task));
        return details;
    }

    abstract String missingExplanation(Requirement missing);

    /** A summary that is always shown, and the full list on request. For an active task the list is open. */
    private Node buildPackage(TaskItem task) {
        List<Requirement> all = task.getResourcePackage();
        int missing = task.getMissing().size();
        String summary = all.size() + " resources, " + switch (task.getStatus()) {
            case ACTIVE -> all.stream().filter(r -> r.getResource() != null).count() + " reserved"
                    + (missing > 0 ? ", " + missing + " missing" : "");
            case COMPLETED -> "released";
            case CANCELLED -> "task cancelled";
            case BLOCKED, READY -> "none reserved yet";
        };
        String key = task.getId() + "/" + task.getStatus();
        boolean open = openedPackages.getOrDefault(key, task.getStatus() == TaskStatus.ACTIVE);
        Button toggle = Ui.fullWidth(Ui.button("package-toggle", open ? "Hide resources and status" : "Show resources and status",
                open ? "less" : "more", () -> {
                    openedPackages.put(key, !open);
                    window.refresh();
                }));
        toggle.setAccessibleText(toggle.getText() + (open ? ", expanded" : ", collapsed"));
        VBox box = new VBox(8, Ui.heading("h3", "box", "Resource package"), Ui.label(summary, "secondary", "small"), toggle);
        if (open) {
            VBox list = new VBox();
            for (Requirement need : all) {
                list.getChildren().add(buildPackageLine(task, need));
            }
            box.getChildren().add(list);
        }
        return box;
    }

    private Node buildPackageLine(TaskItem task, Requirement need) {
        boolean missing = task.getMissing().contains(need);
        String state = need.isWaived() ? "No longer needed" : missing ? "Missing"
                : task.getStatus() == TaskStatus.ACTIVE ? "Reserved"
                : task.getStatus() == TaskStatus.COMPLETED ? "Released" : "Not reserved";
        Label stateLabel = Ui.label(state, "small", missing ? "status-problem" : "secondary");
        stateLabel.setMinWidth(Region.USE_PREF_SIZE);
        VBox line = new VBox(2, Ui.row(8, Ui.iconLabel(need.getKind().getIcon(), need.getKind().getLabel()),
                Ui.spacer(), stateLabel));
        if (need.getResource() != null && task.getStatus() != TaskStatus.CANCELLED) {
            line.getChildren().add(Ui.label(need.getResource().getName()
                    + (need.getKind().isCrew() ? ", from " : ", stationed in ") + need.getResource().getStation(),
                    "secondary", "small"));
        }
        return Ui.styled(line, "line-item");
    }

    static String lower(ResourceKind kind) {
        return kind.getLabel().toLowerCase();
    }
}
