package client.boundary;

import client.model.EventItem;
import client.model.EventStatus;
import client.model.EventType;
import client.model.LogEntry;
import client.model.Requirement;
import client.model.TaskItem;
import javafx.scene.Node;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

/** All the events, open and past, for reading only. Opening one shows its settlement, tasks and timeline. */
class EventHistoryPage implements AdminScreen.AdminPage {

    private final ClientWindow window;
    private final AdminScreen owner;
    private final StackPane view = new StackPane();
    private final VBox listView;
    private final TableView<EventItem> table = Tables.create("Events", "No events match. Change the dates, or clear the filters.");
    private final DatePicker from = datePicker();
    private final DatePicker until = datePicker();
    private final FormField untilField = new FormField("Opened until", until);
    private final ComboBox<EventType> type = Choices.filter(List.of(EventType.values()), EventType::getLabel);
    private final ComboBox<EventStatus> status = Choices.filter(List.of(EventStatus.values()), EventStatus::getLabel);
    private final Label count = Ui.label("");
    private EventItem opened;

    EventHistoryPage(ClientWindow window, AdminScreen owner) {
        this.window = window;
        this.owner = owner;

        table.setId("events");
        table.getColumns().add(Tables.nodeColumn("Event", 240, EventItem::getName,
                e -> Ui.iconLabel(e.getType().getIcon(), e.getName())));
        table.getColumns().add(Tables.column("Type", 150, e -> e.getType().getLabel()));
        table.getColumns().add(dateColumn("Opened", EventItem::getOpenedAt));
        table.getColumns().add(dateColumn("Ended", EventItem::getEndedAt));
        table.getColumns().add(Tables.nodeColumn("Status", 120, e -> e.getStatus().getLabel(), e -> Ui.status(e.getStatus())));
        table.setRowFactory(t -> {
            TableRow<EventItem> row = new TableRow<>();
            row.setOnMouseClicked(e -> {
                if (!row.isEmpty()) {
                    showEvent(row.getItem());
                }
            });
            return row;
        });
        table.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER && table.getSelectionModel().getSelectedItem() != null) {
                showEvent(table.getSelectionModel().getSelectedItem());
            }
        });

        from.valueProperty().addListener((o, a, b) -> filter());
        until.valueProperty().addListener((o, a, b) -> filter());
        type.valueProperty().addListener((o, a, b) -> filter());
        status.valueProperty().addListener((o, a, b) -> filter());
        VBox clear = new VBox(4, Ui.label(" "), Ui.button("clear-history", "Clear filters", null, () -> {
            from.setValue(null);
            until.setValue(null);
            type.setValue(null);
            status.setValue(null);
        }));
        WrapRow filters = new WrapRow(170, 12, new FormField("Opened from", from), untilField,
                new FormField("Event type", type), new FormField("Status", status), clear);
        listView = new VBox(12, Ui.label("Event history", "h1"), filters, count, Ui.grow(table),
                Ui.label("Click an event, or press Enter on it, to see its details.", "muted", "small"));
        view.getChildren().add(listView);
    }

    private static DatePicker datePicker() {
        DatePicker picker = new DatePicker();
        picker.setEditable(false); // choosing from the calendar prevents a wrong date
        picker.setPromptText("Any date");
        picker.setConverter(new javafx.util.converter.LocalDateStringConverter(
                java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy", java.util.Locale.ENGLISH), null));
        return picker;
    }

    private static javafx.scene.control.TableColumn<EventItem, java.time.LocalDateTime> dateColumn(
            String title, java.util.function.Function<EventItem, java.time.LocalDateTime> value) {
        javafx.scene.control.TableColumn<EventItem, java.time.LocalDateTime> column = Tables.column(title, 160, value);
        column.setCellFactory(c -> new javafx.scene.control.TableCell<>() {
            @Override
            protected void updateItem(java.time.LocalDateTime time, boolean empty) {
                super.updateItem(time, empty);
                setText(empty || time == null ? null : Ui.dateTime(time));
            }
        });
        return column;
    }

    @Override
    public Node getView() {
        return view;
    }

    @Override
    public boolean fillsWindow() {
        return opened == null;
    }

    @Override
    public void refresh() {
        Tables.setTextScale(table, window.getTextScale());
        table.setMinHeight(300 * window.getTextScale());
        if (opened == null) {
            filter();
        } else {
            ClientWindow.replaceContent(view, buildEvent(opened));
        }
    }

    private void filter() {
        LocalDate first = from.getValue();
        LocalDate last = until.getValue();
        if (!untilField.check(first == null || last == null || !first.isAfter(last),
                "This date is before “Opened from”. Choose a later date.")) {
            return;
        }
        List<EventItem> events = window.getService().getEventHistory().stream()
                .filter(e -> first == null || !e.getOpenedAt().toLocalDate().isBefore(first))
                .filter(e -> last == null || !e.getOpenedAt().toLocalDate().isAfter(last))
                .filter(e -> type.getValue() == null || e.getType() == type.getValue())
                .filter(e -> status.getValue() == null || e.getStatus() == status.getValue()).toList();
        table.getItems().setAll(events);
        table.sort();
        count.setText(events.size() + (events.size() == 1 ? " event" : " events")
                + (table.getSortOrder().isEmpty() ? ", newest first" : ""));
    }

    void showList() {
        opened = null;
        view.getChildren().setAll(listView);
    }

    private void showEvent(EventItem event) {
        opened = event;
        window.clearMessage();
        owner.open(this);
        Node back = view.lookup("#back-to-history");
        if (back != null) {
            back.requestFocus();
        }
    }

    private Node buildEvent(EventItem event) {
        FlowPane path = new FlowPane(8, 4, Ui.button("back-to-history", "Event history", "back", () -> {
            showList();
            owner.open(this);
            table.requestFocus();
        }), Ui.label("›", "secondary"), Ui.label(event.getName(), "strong"));

        FlowPane facts = new FlowPane(22, 6, Ui.status(event.getStatus()), Ui.label(event.getType().getLabel()),
                Ui.iconLabel("pin", event.getAddress() + ", " + event.getCity()),
                Ui.label("Opened " + Ui.dateTime(event.getOpenedAt())));
        if (event.getEndedAt() != null) {
            facts.getChildren().add(Ui.label("Ended " + Ui.dateTime(event.getEndedAt())));
        }
        facts.getChildren().add(Ui.label("Read-only", "secondary"));

        String settlement = switch (event.getStatus()) {
            case OPEN -> "The event has not been closed yet.";
            case CANCELLED -> "No settlement, because the event was cancelled.";
            case CLOSED -> "Approved. Transaction **" + event.getTransaction() + "**, total "
                    + DispatcherScreen.shekels(window.getService().getCosts(event).total());
        };
        VBox timeline = Ui.styled(new VBox(10), "timeline");
        for (LogEntry entry : event.getTimeline()) {
            timeline.getChildren().add(new VBox(1, Ui.label(Ui.dateTime(entry.at()) + ", " + entry.who(), "secondary", "small"),
                    Ui.label(entry.text())));
        }
        return new VBox(14, path, Ui.heading("h1", event.getType().getIcon(), event.getName()), facts,
                Ui.card(Ui.heading("h2", "receipt", "Settlement"), Ui.rich(settlement)),
                Ui.card(Ui.heading("h2", "tree", "Tasks and resources"), buildTasks(event)),
                Ui.card(Ui.heading("h2", "history", "Timeline"), timeline));
    }

    private static Node buildTasks(EventItem event) {
        if (event.getTasks().isEmpty()) {
            return Ui.label("This event has no tasks.", "secondary");
        }
        GridPane grid = new GridPane();
        grid.setHgap(24);
        grid.setVgap(10);
        grid.addRow(0, Ui.label("Task", "strong", "secondary"), Ui.label("Status", "strong", "secondary"),
                Ui.label("Time", "strong", "secondary"), Ui.label("Reserved resources", "strong", "secondary"));
        int row = 1;
        for (TaskItem task : event.getTasks()) {
            String resources = task.getResourcePackage().stream()
                    .filter(r -> r.getResource() != null || r.getLostName() != null).map(EventHistoryPage::resourceName)
                    .collect(Collectors.joining(", "));
            Label status = Ui.status(task.getStatus());
            Label time = Ui.label(task.getStartedAt() == null ? "" : Ui.duration(task.getRunningMinutes()));
            status.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
            time.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
            grid.addRow(row++, Ui.label(task.getName()), status, time, Ui.label(resources.isEmpty() ? "None" : resources));
        }
        return grid;
    }

    private static String resourceName(Requirement need) {
        return need.getResource() != null ? need.getResource().getName() : need.getLostName() + " (released)";
    }
}
