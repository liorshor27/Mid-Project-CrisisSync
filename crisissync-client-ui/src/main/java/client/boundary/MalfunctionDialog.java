package client.boundary;

import client.model.ResourceItem;
import client.model.TaskItem;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.VBox;

import java.util.List;

/** Reporting a faulty item of a task. The Field Commander and the crew members use the same dialog. */
final class MalfunctionDialog {

    private MalfunctionDialog() {
    }

    static void show(ClientWindow window, TaskItem task) {
        List<ResourceItem> items = task.getEquipment();
        ToggleGroup choice = new ToggleGroup();
        VBox list = new VBox(12, Ui.label("Which item is faulty?", "strong"));
        for (ResourceItem item : items) {
            RadioButton button = new RadioButton(item.getName());
            button.setUserData(item);
            button.setToggleGroup(choice);
            button.setSelected(items.size() == 1);
            list.getChildren().add(button);
        }
        Label error = Ui.iconLabel("warning", "Choose the faulty item", "error-text", "small");
        list.getStyleClass().add("form-group");

        AppDialog dialog = new AppDialog(window, "warning", "Report equipment fault", "Report fault", "primary", "Back");
        dialog.add(Ui.label("The item will be released from " + Ui.quote(task.getName())
                + " right away, and the dispatcher will be alerted to assign a replacement."), list).onConfirm(() -> {
            if (choice.getSelectedToggle() == null) {
                if (!list.getChildren().contains(error)) {
                    list.getChildren().add(error);
                    dialog.fitHeight();
                }
                return;
            }
            ResourceItem item = (ResourceItem) choice.getSelectedToggle().getUserData();
            window.run(window.getService().reportMalfunction(window.getUser(), task.getId(), item.getId()), result -> {
                dialog.close();
                window.showResult(result);
            });
        }).show();
    }
}
