package client.boundary;

import client.control.Result;
import client.model.AssignedTask;
import client.model.ResourceItem;
import client.model.ResourceKind;
import client.model.ResourceStatus;
import client.model.Stations;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The Logistics Officer screen: equipment and people in two tabs, with search and filters, and the
 * details of the selected row beside the table. The table updates by itself after every change.
 */
public class ResourceManagementScreen implements RoleScreen {

    private final ClientWindow window;
    private final BorderPane view = new BorderPane();
    private final StackPane details = new StackPane();
    private final FlowPane statusFilters = new FlowPane(8, 8);
    private final TextField search = new TextField();
    private ComboBox<ResourceKind> kindFilter;
    private ComboBox<String> stationFilter;
    private ResourceStatus statusFilter;
    private TableView<ResourceItem> table;
    private MainAndSide work;
    private boolean people;
    private boolean updating;

    ResourceManagementScreen(ClientWindow window) {
        this.window = window;
        search.textProperty().addListener((o, a, b) -> showResources());
        buildTab(false);
    }

    @Override
    public Node getView() {
        return view;
    }

    // ------------------------------------------------------------------ building

    private void buildTab(boolean showPeople) {
        people = showPeople;
        statusFilter = null;
        updating = true;
        search.setText("");
        kindFilter = Choices.filter(ResourceKind.of(people), ResourceKind::getLabel);
        stationFilter = Choices.filter(Stations.all(), s -> s);
        kindFilter.valueProperty().addListener((o, a, b) -> showResources());
        stationFilter.valueProperty().addListener((o, a, b) -> showResources());

        table = Tables.create(people ? "People" : "Equipment", "Nothing matches. Try another word, or clear the filters.");
        table.setId("resources");
        table.getColumns().add(Tables.column("ID", 60, ResourceItem::getId));
        table.getColumns().add(Tables.nodeColumn(people ? "Name" : "Item", 170, ResourceItem::getNameWithoutId,
                r -> Ui.iconLabel(r.getKind().getIcon(), r.getNameWithoutId())));
        if (people) {
            table.getColumns().add(Tables.column("Role", 210, r -> r.getKind().getLabel()));
        }
        table.getColumns().add(Tables.column(people ? "Location" : "Station", 100, ResourceItem::getStation));
        table.getColumns().add(Tables.nodeColumn("Status", 190, r -> r.getStatus().getLabel(), Ui::status));
        table.getSortOrder().add(table.getColumns().getFirst());
        table.getSelectionModel().selectedItemProperty().addListener((o, a, b) -> {
            if (!updating) {
                showDetails();
            }
        });

        ToggleGroup tabs = new ToggleGroup();
        FlowPane tabBar = Ui.styled(new FlowPane(4, 0, tab("Equipment", "ambulance", tabs, false), tab("People", "users", tabs, true)), "tabs");

        // An empty name above the button keeps it in line with the fields
        VBox clear = new VBox(4, Ui.label(" "), Ui.button("clear-filters", "Clear filters", null, this::clearFilters));
        WrapRow filters = new WrapRow(170 * window.getTextScale(), 12, new FormField("Search by name or ID", search),
                new FormField(people ? "Role" : "Type", kindFilter),
                new FormField(people ? "Location" : "Station", stationFilter), clear);

        work = new MainAndSide(table, details, true);
        MainAndSide shownWork = work;
        table.setOnMouseClicked(e -> shownWork.revealSide());
        VBox page = new VBox(14, Ui.label(people ? "People" : "Equipment", "h1"), filters, statusFilters, Ui.grow(work));
        page.setMaxWidth(1500 * window.getTextScale());
        page.setStyle("-fx-padding: 1.3em;");
        view.setTop(tabBar);
        ScrollPane scroll = Ui.scroll(new StackPane(page));
        scroll.setFitToHeight(true);
        view.setCenter(scroll);
        updating = false;
    }

    private ToggleButton tab(String text, String icon, ToggleGroup group, boolean showPeople) {
        ToggleButton tab = new ToggleButton(text);
        tab.setId(showPeople ? "tab-people" : "tab-equipment");
        Icon.addTo(tab, icon);
        tab.setToggleGroup(group);
        tab.setSelected(people == showPeople);
        tab.setOnAction(e -> {
            if (people != showPeople) {
                buildTab(showPeople);
                window.clearMessage();
                refresh();
            }
            // The tabs were built again, so the selection and the keyboard focus go to the new one
            ToggleButton current = (ToggleButton) view.lookup(showPeople ? "#tab-people" : "#tab-equipment");
            current.setSelected(true);
            current.requestFocus();
        });
        return tab;
    }

    private void clearFilters() {
        updating = true;
        search.setText("");
        kindFilter.setValue(null);
        stationFilter.setValue(null);
        statusFilter = null;
        updating = false;
        showResources();
    }

    // ------------------------------------------------------------------ showing

    @Override
    public void refresh() {
        table.setMinHeight(300 * window.getTextScale());
        Tables.setTextScale(table, window.getTextScale());
        work.setWidths((people ? 750 : 600) * window.getTextScale(), 300 * window.getTextScale());
        showResources();
        showDetails();
    }

    private boolean matches(ResourceItem item) {
        String wanted = search.getText().trim().toLowerCase(Locale.ROOT);
        String text = (item.getName() + " " + item.getKind().getLabel() + " " + item.getId()).toLowerCase(Locale.ROOT);
        return item.isCrew() == people
                && (kindFilter.getValue() == null || item.getKind() == kindFilter.getValue())
                && (stationFilter.getValue() == null || item.getStation().equals(stationFilter.getValue()))
                && text.contains(wanted);
    }

    /** Updates the rows and keeps the selected row and the sorting. */
    public void showResources() {
        if (updating) {
            return;
        }
        List<ResourceItem> matching = window.getService().getResources().stream().filter(this::matches).toList();
        ResourceItem selected = table.getSelectionModel().getSelectedItem();
        updating = true;
        table.getItems().setAll(matching.stream().filter(r -> statusFilter == null || r.getStatus() == statusFilter).toList());
        table.sort();
        table.refresh();
        if (selected != null && table.getItems().contains(selected)) {
            table.getSelectionModel().select(selected);
        } else {
            table.getSelectionModel().clearSelection();
        }
        updating = false;
        showStatusFilters(matching);
        showDetails();
    }

    /** The number of rows in each status. Pressing one shows only its rows. */
    private void showStatusFilters(List<ResourceItem> matching) {
        ToggleGroup group = new ToggleGroup();
        List<ToggleButton> buttons = new ArrayList<>();
        buttons.add(statusButton("All", null, matching.size(), group));
        for (ResourceStatus status : List.of(ResourceStatus.AVAILABLE, ResourceStatus.RESERVED,
                people ? ResourceStatus.UNAVAILABLE : ResourceStatus.OUT_OF_SERVICE)) {
            long count = matching.stream().filter(r -> r.getStatus() == status).count();
            buttons.add(statusButton(status == ResourceStatus.RESERVED ? "Reserved" : status.getLabel(), status, count, group));
        }
        ClientWindow.replaceContent(statusFilters, buttons.toArray(Node[]::new));
    }

    private ToggleButton statusButton(String text, ResourceStatus status, long count, ToggleGroup group) {
        ToggleButton button = new ToggleButton(text + "  " + count);
        button.setId("status-" + (status == null ? "all" : status.name().toLowerCase(Locale.ROOT)));
        button.getStyleClass().add("chip");
        if (status != null) {
            Icon.addTo(button, status.getIcon());
        }
        button.setToggleGroup(group);
        button.setSelected(statusFilter == status);
        button.setOnAction(e -> {
            statusFilter = status;
            showResources();
        });
        return button;
    }

    private void showDetails() {
        ResourceItem item = table.getSelectionModel().getSelectedItem();
        if (item == null) {
            ClientWindow.replaceContent(details, Ui.card(Ui.label("Select a row to see its details and update it.")));
            return;
        }
        AssignedTask assigned = window.getService().getAssignedTask(item);
        boolean reserved = item.getStatus() == ResourceStatus.RESERVED;
        VBox card = Ui.card(Ui.heading("h2", item.getKind().getIcon(), item.getNameWithoutId()), Ui.styled(Ui.status(item), "big"));
        if (item.getReason() != null) {
            card.getChildren().add(Ui.label("Reason: " + item.getReason()));
        }
        if (assigned != null) {
            card.getChildren().add(Ui.label(Ui.quote(assigned.task().getName()) + ", " + assigned.event().getName()));
        }
        VBox facts = new VBox(6, Ui.pair(people ? "Person ID" : "Item ID", String.valueOf(item.getId())));
        if (people) {
            facts.getChildren().add(Ui.pair("Role", item.getKind().getLabel()));
        }
        facts.getChildren().add(Ui.pair(people ? "Location" : "Station", item.getStation()));
        if (!people) {
            facts.getChildren().add(Ui.pair("Engine hours", String.valueOf(item.getEngineHours())));
        }
        card.getChildren().addAll(facts, Ui.label("Last update " + Ui.dateTime(item.getUpdatedAt()) + ", " + item.getUpdatedBy(),
                "secondary", "small"));

        Button status;
        if (item.getStatus() == ResourceStatus.OUT_OF_SERVICE || item.getStatus() == ResourceStatus.UNAVAILABLE) {
            status = Ui.button("update-status", people ? "Mark as available" : "Return to service", null,
                    () -> window.run(window.getService().returnToService(window.getUser(), item.getId())), "primary");
        } else {
            String text = (people ? "Mark as not available" : "Mark as faulty / in maintenance") + (people || reserved ? "…" : "");
            status = Ui.button("update-status", text, null, () -> onTakeOutOfServiceClicked(item, assigned));
            if (reserved) {
                status.getStyleClass().add("danger");
            }
        }
        status.setDisable(!window.canAct());
        card.getChildren().add(Ui.fullWidth(status));
        if (!people) {
            card.getChildren().add(buildTransfer(item, reserved));
        }
        ClientWindow.replaceContent(details, card);
    }

    private VBox buildTransfer(ResourceItem item, boolean reserved) {
        ComboBox<String> station = Choices.of(Stations.all().stream().filter(s -> !s.equals(item.getStation())).toList(), s -> s, "Choose…");
        station.setId("new-station");
        FormField field = new FormField("Move to station", station);
        Button move = Ui.fullWidth(Ui.button("move", "Move", null, () -> {
            if (field.check(station.getValue() != null, "Choose the new station")) {
                window.run(window.getService().transferEquipment(window.getUser(), item.getId(), station.getValue()));
            }
        }));
        station.setDisable(reserved);
        move.setDisable(reserved || !window.canAct());
        VBox box = Ui.styled(new VBox(8, field, move), "separated");
        if (reserved) {
            box.getChildren().add(Ui.label("A reserved item can be moved after its task is done.", "secondary", "small"));
        }
        return box;
    }

    // ------------------------------------------------------------------ actions

    /** Free equipment is updated at once, and can be undone. Otherwise a dialog explains the effect first. */
    private void onTakeOutOfServiceClicked(ResourceItem item, AssignedTask assigned) {
        if (!people && assigned == null) {
            window.run(window.getService().takeOutOfService(window.getUser(), item.getId(), null));
            return;
        }
        AppDialog dialog = new AppDialog(window, item.getKind().getIcon(),
                item.getName() + ": " + (people ? "not available" : "faulty / in maintenance"),
                people ? "Mark as not available" : "Release and mark as faulty", assigned != null ? "danger-solid" : "primary", "Back");
        if (assigned != null) {
            dialog.add(Ui.box("warning", item.getName() + " is in use in " + Ui.quote(assigned.task().getName())
                    + ". It will be released right away, and the dispatcher will be alerted to assign a replacement."));
        }
        ComboBox<String> reason = Choices.of(List.of("Vacation", "Illness", "Other"), r -> r, "Choose…");
        FormField reasonField = new FormField("Reason", reason);
        if (people) {
            dialog.add(reasonField);
        }
        dialog.onConfirm(() -> {
            if (people && !reasonField.check(reason.getValue() != null, "Choose a reason")) {
                dialog.fitHeight();
                reason.requestFocus();
                return;
            }
            window.run(window.getService().takeOutOfService(window.getUser(), item.getId(), reason.getValue()), (Result result) -> {
                dialog.close();
                window.showResult(result);
            });
        }).show();
    }
}
