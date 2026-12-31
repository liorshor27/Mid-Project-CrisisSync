package client.boundary;

import client.control.Result;
import client.model.CostSummary;
import client.model.EventItem;
import client.model.EventType;
import client.model.Requirement;
import client.model.ResourceItem;
import client.model.ResourceKind;
import client.model.Stations;
import client.model.TaskItem;
import client.model.TaskStatus;
import javafx.geometry.Insets;
import javafx.geometry.VPos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The Dispatcher opens events, builds the task tree, reserves resources, and cancels or closes. */
public class DispatcherScreen extends EventStatusScreen {

    DispatcherScreen(ClientWindow window) {
        super(window);
    }

    @Override
    String listTitle(int count) {
        return "Open events (" + count + ")";
    }

    @Override
    Node emptyView() {
        return new VBox(8, Ui.label("No open events", "h1"), Ui.label("When a report comes in, open a new event to start."));
    }

    @Override
    List<Node> listActions() {
        Button open = Ui.fullWidth(Ui.withShortcut(
                Ui.button("open-event", "Open new event", "plus", this::onOpenEventClicked), "Alt+N"));
        open.setDisable(!window.canAct());
        return List.of(open);
    }

    @Override
    List<Node> eventHints(EventItem event) {
        List<Node> hints = new ArrayList<>();
        long ready = event.count(TaskStatus.READY);
        if (ready > 0) {
            hints.add(Ui.iconLabel("ready", ready + " ready to reserve", "small", "strong", "status-ready"));
        }
        if (event.canClose()) {
            hints.add(Ui.iconLabel("done", "Ready to close", "small", "strong", "status-ready"));
        }
        return hints;
    }

    @Override
    List<Node> eventActions(EventItem event) {
        Button add = Ui.withShortcut(Ui.button("add-task", "Add task", "plus", this::onCreateTaskClicked), "Alt+T");
        Button close = Ui.button("close-event", "Close event…", null, this::onCloseEventClicked);
        Button cancel = Ui.button("cancel-event", "Cancel event…", null, this::onCancelEventClicked, "danger");
        add.setDisable(!window.canAct());
        cancel.setDisable(!window.canAct());
        close.setDisable(!window.canAct() || !event.canClose());
        String why = "";
        if (event.canClose()) {
            close.getStyleClass().add("primary");
        } else {
            long left = event.countOpenTasks();
            why = event.getTasks().isEmpty() ? "Can be closed after its tasks are done"
                    : "Can be closed when the remaining " + left + (left == 1 ? " task is" : " tasks are") + " completed or cancelled";
        }
        FlowPane actions = new FlowPane(10, 8, add, close, cancel);
        actions.setRowValignment(VPos.CENTER);
        FlowPane.setMargin(cancel, new Insets(0, 0, 0, 24)); // apart from the others, against a wrong click
        List<Node> rows = new ArrayList<>(List.of(actions));
        if (!why.isEmpty()) {
            rows.add(Ui.label(why, "secondary", "small"));
        }
        return rows;
    }

    @Override
    List<Node> taskActions(EventItem event, TaskItem task) {
        if (task.getStatus() == TaskStatus.READY) {
            Button reserve = Ui.fullWidth(Ui.withShortcut(
                    Ui.button("reserve", "Reserve package", null, this::onReserveClicked, "primary"), "Alt+R"));
            ComboBox<String> criterion = new ComboBox<>();
            criterion.setId("criterion");
            criterion.getItems().add("Nearest to the event");
            criterion.getSelectionModel().selectFirst();
            Button auto = Ui.fullWidth(Ui.withShortcut(
                    Ui.button("allocate", "Allocate automatically", null, this::onAutoAllocateClicked), "Alt+A"));
            reserve.setDisable(!window.canAct());
            auto.setDisable(!window.canAct());
            return List.of(reserve, Ui.styled(
                    new VBox(8, new FormField("Or let the system choose by", criterion), auto), "separated"));
        }
        if (task.getStatus() == TaskStatus.BLOCKED) {
            List<String> open = event.getOpenPrerequisites(task).stream().map(t -> Ui.quote(t.getName())).toList();
            Button change = Ui.fullWidth(Ui.button("prerequisites", "Change prerequisites", null, this::onAddPrerequisiteClicked));
            change.setDisable(!window.canAct());
            return List.of(Ui.box("info", "Resources can be reserved after these are completed: "
                    + String.join(", ", open)), change);
        }
        return List.of();
    }

    @Override
    String missingExplanation(Requirement missing) {
        return "The task can't be completed until you "
                + (missing.getKind() == ResourceKind.FIELD_COMMANDER ? "assign a replacement." : "decide.");
    }

    @Override
    List<Node> missingResourceActions(EventItem event, TaskItem task, Requirement missing) {
        int index = task.getResourcePackage().indexOf(missing);
        Button replace = Ui.button("replace-" + index, "Assign replacement", null, () -> onAssignReplacementClicked(index));
        replace.setDisable(!window.canAct());
        if (missing.getKind() == ResourceKind.FIELD_COMMANDER) {
            return List.of(replace); // a package must have its one commander
        }
        Button waive = Ui.button("waive-" + index, "No longer needed", null, () -> onWaiveResourceClicked(index));
        waive.setDisable(!window.canAct());
        return List.of(new FlowPane(8, 8, replace, waive));
    }

    @Override
    List<Node> taskFooter(TaskItem task) {
        if (task.isFinal()) {
            return List.of();
        }
        Button cancel = Ui.button("cancel-task", "Cancel task…", null, this::onCancelTaskClicked, "danger-solid");
        cancel.setDisable(!window.canAct());
        return List.of(Ui.styled(new VBox(cancel), "separated"));
    }

    @Override
    public boolean onShortcut(KeyCode key) {
        String id = switch (key) {
            case N -> "open-event";
            case T -> "add-task";
            case R -> "reserve";
            case A -> "allocate";
            default -> null;
        };
        Node button = id == null ? null : getView().lookup("#" + id);
        if (button instanceof Button b && !b.isDisabled()) {
            b.requestFocus();
            b.fire();
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ events

    public void onOpenEventClicked() {
        TextField name = new TextField();
        ComboBox<EventType> type = Choices.of(List.of(EventType.values()), EventType::getLabel, "Choose…");
        ComboBox<String> city = Choices.of(Stations.all(), c -> c, "Choose…");
        TextField address = new TextField();
        FormField nameField = new FormField("Event name", name, "A short name the whole team will recognise");
        FormField typeField = new FormField("Event type", type);
        FormField cityField = new FormField("City", city);
        FormField addressField = new FormField("Address or landmark", address);

        AppDialog dialog = new AppDialog(window, "siren", "Open new event", "Open event", "primary", "Back");
        dialog.add(nameField, typeField, new WrapRow(230 * window.getTextScale(), 16, cityField, addressField)).onConfirm(() -> {
            nameField.check(!name.getText().isBlank(), "Enter a name for the event");
            typeField.check(type.getValue() != null, "Choose the event type");
            cityField.check(city.getValue() != null, "Choose the city");
            addressField.check(!address.getText().isBlank(), "Enter an address or a landmark");
            if (!FormField.allValid(nameField, typeField, cityField, addressField)) {
                dialog.fitHeight();
                return;
            }
            window.run(service.openEvent(user, name.getText().trim(), type.getValue(), city.getValue(), address.getText().trim()),
                    result -> {
                        select(result.createdId(), 0);
                        closeAndShow(dialog, result);
                        focus("add-task");
                    });
        }).show();
    }

    public void onCancelEventClicked() {
        EventItem event = getSelectedEvent();
        long open = event.countOpenTasks();
        String effect = open == 0 ? "**No open tasks will be affected**." : "**" + tasks(open)
                + " in progress or waiting will be cancelled**, and their resources will be released.";
        AppDialog dialog = new AppDialog(window, "warning", "Cancel the event " + Ui.quote(event.getName()) + "?",
                "Cancel event", "danger-solid", "Keep event");
        dialog.add(Ui.rich("Use this for a false report. " + effect + " This can't be undone."))
                .onConfirm(() -> window.run(service.cancelEvent(user, event.getId()), result -> closeAndShow(dialog, result)))
                .show();
    }

    public void onCloseEventClicked() {
        EventItem event = getSelectedEvent();
        CostSummary costs = service.getCosts(event);
        VBox summary = new VBox(8,
                Ui.pair(String.format("Personnel, %.1f hours", costs.personnelHours()), shekels(costs.personnelCost())),
                Ui.pair(String.format("Equipment engine time, %.1f hours", costs.engineHours()), shekels(costs.engineCost())),
                Ui.pair("Consumables", shekels(costs.consumablesCost())),
                Ui.styled(Ui.pair("Total", shekels(costs.total())), "total-line", "strong"));
        AppDialog dialog = new AppDialog(window, "receipt", "Close " + Ui.quote(event.getName()),
                "Send and close event", "primary", "Back");
        dialog.add(Ui.label("The cost summary goes to the national settlement system. The event closes only if it is approved."),
                summary).onConfirm(() -> {
            dialog.setConfirm("Waiting for approval…", false);
            window.run(service.closeEvent(user, event.getId()), result -> {
                if (result.success()) {
                    closeAndShow(dialog, result);
                } else {
                    dialog.setConfirm("Send again", true);
                    dialog.showNotice("error", result.message());
                }
            });
        }).show();
    }

    static String shekels(int amount) {
        return String.format("₪%,d", amount);
    }

    // ------------------------------------------------------------------ tasks

    public void onCreateTaskClicked() {
        EventItem event = getSelectedEvent();
        TextField name = new TextField();
        TextField minutes = new TextField("60");
        FormField nameField = new FormField("Task name", name);
        FormField minutesField = new FormField("Estimated duration, in minutes", minutes);
        Set<Integer> prerequisites = new LinkedHashSet<>();
        Map<ResourceKind, Spinner<Integer>> amounts = new LinkedHashMap<>();

        VBox after = group("tree", "Start after", buildPrerequisiteList(event, null, prerequisites));
        double width = 80 * window.getTextScale();
        VBox resources = group("box", "Resource package",
                Ui.iconLabel("flag", "1 Field Commander, included in every task"),
                new WrapRow(230 * window.getTextScale(), 18, amountList("People", ResourceKind.of(true), width, amounts), amountList("Equipment", ResourceKind.of(false), width, amounts)));

        AppDialog dialog = new AppDialog(window, "tree", "Add task to " + Ui.quote(event.getName()), "Add task", "primary", "Back");
        dialog.add(nameField, minutesField, after, resources).onConfirm(() -> {
            nameField.check(!name.getText().isBlank(), "Enter a name for the task");
            String text = minutes.getText().trim();
            minutesField.check(text.matches("\\d{1,4}") && Integer.parseInt(text) >= 5 && Integer.parseInt(text) <= 2880,
                    "Enter a number from 5 to 2880");
            if (!FormField.allValid(nameField, minutesField)) {
                return;
            }
            List<ResourceKind> needs = new ArrayList<>();
            amounts.forEach((kind, spinner) -> {
                for (int i = 0; i < spinner.getValue(); i++) {
                    needs.add(kind);
                }
            });
            window.run(service.createTask(user, event.getId(), name.getText().trim(), Integer.parseInt(text), prerequisites, needs),
                    result -> {
                        if (result.success()) {
                            select(event.getId(), result.createdId());
                        }
                        closeAndShow(dialog, result);
                        focus("task-" + result.createdId());
                    });
        }).show();
    }

    private static VBox amountList(String title, List<ResourceKind> kinds, double width,
                                   Map<ResourceKind, Spinner<Integer>> amounts) {
        VBox list = new VBox(8, Ui.label(title, "strong"));
        for (ResourceKind kind : kinds) {
            if (kind == ResourceKind.FIELD_COMMANDER) {
                continue;
            }
            Spinner<Integer> amount = new Spinner<>(0, 5, 0);
            amount.setAccessibleText("Number of " + kind.getLabel());
            amount.setPrefWidth(width);
            amount.setMinWidth(width);
            amounts.put(kind, amount);
            Label label = Ui.iconLabel(kind.getIcon(), kind.getLabel());
            label.setLabelFor(amount);
            list.getChildren().add(Ui.row(8, label, Ui.spacer(), amount));
        }
        return list;
    }

    /** The other tasks as check boxes. A choice that would create a loop is locked, with the reason. */
    private static VBox buildPrerequisiteList(EventItem event, TaskItem self, Set<Integer> chosen) {
        VBox list = new VBox(10);
        Set<TaskItem> dependents = self == null ? Set.of() : new HashSet<>(event.getDependents(self));
        for (TaskItem task : event.getTasks()) {
            if (task == self || task.getStatus() == TaskStatus.CANCELLED) {
                continue;
            }
            boolean loop = dependents.contains(task);
            CheckBox box = new CheckBox(task.getName() + (loop
                    ? " (depends on " + Ui.quote(self.getName()) + ", so it would create a loop)"
                    : " (" + task.getStatus().getLabel() + ")"));
            box.setWrapText(true);
            box.setDisable(loop);
            box.setSelected(chosen.contains(task.getId()));
            box.selectedProperty().addListener((o, was, selected) -> {
                if (selected) {
                    chosen.add(task.getId());
                } else {
                    chosen.remove(task.getId());
                }
            });
            list.getChildren().add(box);
        }
        if (list.getChildren().isEmpty()) {
            list.getChildren().add(Ui.label("No other tasks yet. This task will be ready right away.", "secondary"));
        }
        return list;
    }

    public void onAddPrerequisiteClicked() {
        EventItem event = getSelectedEvent();
        TaskItem task = getSelectedTask();
        Set<Integer> chosen = new LinkedHashSet<>(task.getPrerequisites());
        AppDialog dialog = new AppDialog(window, "tree", "Prerequisites of " + Ui.quote(task.getName()), "Save", "primary", "Back");
        dialog.add(Ui.label("The task can start only after every selected task is completed."),
                        buildPrerequisiteList(event, task, chosen))
                .onConfirm(() -> window.run(service.setPrerequisites(user, task.getId(), chosen), r -> closeAndShow(dialog, r)))
                .show();
    }

    public void onCancelTaskClicked() {
        EventItem event = getSelectedEvent();
        TaskItem task = getSelectedTask();
        List<TaskItem> all = new ArrayList<>(List.of(task));
        event.getDependents(task).stream().filter(t -> !t.isFinal()).forEach(all::add);
        VBox list = new VBox(6);
        for (TaskItem t : all) {
            list.getChildren().add(Ui.iconLabel(t.getStatus().getIcon(), t.getName() + ", " + t.getStatus().getLabel().toLowerCase()));
        }
        AppDialog dialog = new AppDialog(window, "warning", "Cancel " + Ui.quote(task.getName()) + "?",
                "Cancel " + tasks(all.size()), "danger-solid", all.size() > 1 ? "Keep tasks" : "Keep task");
        dialog.add(Ui.rich(all.size() > 1 ? "**" + tasks(all.size()) + " will be cancelled**, because the others depend on this one:"
                        : "**1 task will be cancelled.**"), list,
                Ui.label("Their reserved resources will be released. This can't be undone."))
                .onConfirm(() -> window.run(service.cancelTask(user, task.getId()), r -> closeAndShow(dialog, r)))
                .show();
    }

    private static String tasks(long count) {
        return count + (count == 1 ? " task" : " tasks");
    }

    // ------------------------------------------------------------------ resources

    public void onReserveClicked() {
        TaskItem task = getSelectedTask();
        showReservation(task, task.getResourcePackage(), "Reserve package for " + Ui.quote(task.getName()),
                "The nearest available resources are already selected. Either the whole package is reserved, or nothing is.",
                "Reserve " + task.getResourcePackage().size() + " resources", -1);
    }

    public void onAssignReplacementClicked(int index) {
        TaskItem task = getSelectedTask();
        showReservation(task, List.of(task.getResourcePackage().get(index)), "Replacement for " + Ui.quote(task.getName()),
                "The nearest available resource is already selected.", "Assign replacement", index);
    }

    /** One list for each line of the package. replacementIndex is -1 when the whole package is reserved. */
    private void showReservation(TaskItem task, List<Requirement> lines, String title, String explanation,
                                 String confirmText, int replacementIndex) {
        String city = getSelectedEvent().getCity();
        List<ComboBox<ResourceItem>> boxes = new ArrayList<>();
        List<FormField> fields = new ArrayList<>();
        Set<ResourceItem> used = new HashSet<>();
        Set<String> none = new LinkedHashSet<>();
        for (Requirement line : lines) {
            List<ResourceItem> available = service.getAvailable(line.getKind(), city);
            ResourceItem nearest = available.stream().filter(r -> !used.contains(r)).findFirst().orElse(null);
            if (nearest == null) {
                none.add(line.getKind().getLabel());
                continue;
            }
            used.add(nearest);
            ComboBox<ResourceItem> box = Choices.of(available, r -> r.getName() + ", " + r.getStation() + ", "
                    + Stations.distanceKm(r.getStation(), city) + " km", "Choose again…");
            box.setValue(nearest);
            boxes.add(box);
            fields.add(new FormField(line.getKind().getLabel(), box));
        }
        if (!none.isEmpty()) {
            window.showMessage("error", "No available alternative for: " + String.join(", ", none) + ". Nothing was reserved.");
            return;
        }

        AppDialog dialog = new AppDialog(window, "box", title, confirmText, "primary", "Back");
        dialog.add(Ui.label(explanation));
        fields.forEach(dialog::add);
        dialog.onConfirm(() -> {
            List<ResourceItem> chosen = new ArrayList<>();
            for (int i = 0; i < boxes.size(); i++) {
                ResourceItem item = boxes.get(i).getValue();
                fields.get(i).check(item != null, "Choose an available " + lower(lines.get(i).getKind()));
                if (item != null) {
                    fields.get(i).check(!chosen.contains(item),
                            item.getName() + " is selected twice. Choose someone or something else.");
                    chosen.add(item);
                }
            }
            if (!FormField.allValid(fields.toArray(FormField[]::new))) {
                dialog.fitHeight();
                return;
            }
            List<Integer> ids = chosen.stream().map(ResourceItem::getId).toList();
            window.run(replacementIndex < 0 ? service.reservePackage(user, task.getId(), ids)
                    : service.assignReplacement(user, task.getId(), replacementIndex, ids.getFirst()), result -> {
                if (result.success() || result.taken().isEmpty()) {
                    closeAndShow(dialog, result);
                    focus("task-" + task.getId());
                } else {
                    updateAfterConflict(dialog, lines, boxes, fields, result, city);
                }
            });
        }).show();
    }

    /** Someone else was first: refresh the lists, keep every choice that is still free, and mark the rest. */
    private void updateAfterConflict(AppDialog dialog, List<Requirement> lines, List<ComboBox<ResourceItem>> boxes,
                                     List<FormField> fields, Result result, String city) {
        ComboBox<ResourceItem> first = null;
        for (int i = 0; i < boxes.size(); i++) {
            ComboBox<ResourceItem> box = boxes.get(i);
            ResourceItem old = box.getValue();
            List<ResourceItem> available = service.getAvailable(lines.get(i).getKind(), city);
            box.setValue(null);
            box.getItems().setAll(available);
            if (!result.taken().contains(old)) {
                box.setValue(old);
                continue;
            }
            fields.get(i).setError(available.isEmpty() ? "No available alternative for: " + lines.get(i).getKind().getLabel()
                    : old.getName() + " is no longer available");
            first = first == null ? box : first;
        }
        dialog.showNotice("error", result.message());
        if (first != null) {
            first.requestFocus();
        }
    }

    public void onAutoAllocateClicked() {
        TaskItem task = getSelectedTask();
        window.showMessage("info", "Finding the nearest available package for " + Ui.quote(task.getName()) + "…");
        window.setBusy(true);
        window.run(service.autoAllocate(user, task.getId()), result -> {
            window.setBusy(false);
            window.showResult(result);
            focus("task-" + task.getId());
        });
    }

    public void onWaiveResourceClicked(int index) {
        TaskItem task = getSelectedTask();
        String kind = lower(task.getResourcePackage().get(index).getKind());
        AppDialog dialog = new AppDialog(window, "info", "Finish without the " + kind + "?", "It is no longer needed", "primary", "Back");
        dialog.add(Ui.label(Ui.quote(task.getName()) + " will no longer need a " + kind
                        + ", and its Field Commander will be able to report completion."))
                .onConfirm(() -> window.run(service.waiveRequirement(user, task.getId(), index), r -> closeAndShow(dialog, r)))
                .show();
    }

    // ------------------------------------------------------------------ helpers

    private void closeAndShow(AppDialog dialog, Result result) {
        dialog.close();
        window.showResult(result);
    }

    private static VBox group(String icon, String title, Node... content) {
        VBox group = new VBox(12, Ui.heading("h3", icon, title));
        group.getChildren().addAll(content);
        return Ui.styled(group, "form-group");
    }
}
