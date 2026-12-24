package client.boundary;

import client.control.LogisticsClientController;
import client.control.UpdateListener;
import common.entity.Equipment;
import common.entity.Resource;
import common.entity.ResourceStatus;
import common.protocol.RequestType;
import common.protocol.Response;
import common.protocol.UpdateNotification;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.io.IOException;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Function;

/**
 * The Logistics Officer screen: a live table of all equipment items and a form
 * to change the status and station of the selected item.
 * The table reloads by itself whenever the server broadcasts a change.
 */
public class ResourceManagementScreen extends UpdateListener {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");

    // UI components for displaying equipment and editing the selected row
    private final TableView<Equipment> equipmentTable = new TableView<>();
    private final ComboBox<ResourceStatus> statusBox = new ComboBox<>();
    private final TextField stationField = new TextField();
    private final Button updateButton = new Button("Update");
    private final Label feedbackLabel = new Label();

    private final LogisticsClientController controller;
    /** The id of the item whose values are currently shown in the form. */
    private int formItemId = -1;

    public ResourceManagementScreen(Stage stage, LogisticsClientController controller) {
        this.controller = controller;

        // Build table columns using method references to extract fields from Equipment objects
        equipmentTable.getColumns().add(column("ID", Equipment::getResourceId));
        equipmentTable.getColumns().add(column("Type", Equipment::getEquipmentType));
        equipmentTable.getColumns().add(column("Status", Equipment::getStatus));
        equipmentTable.getColumns().add(column("Station", Equipment::getCurrentStationId));
        equipmentTable.getColumns().add(column("Engine hours", Equipment::getEngineHours));
        equipmentTable.getColumns().add(column("Last update", e -> e.getLastStatusUpdate().format(TIME_FORMAT)));
        equipmentTable.getColumns().add(column("Version", Equipment::getVersion));
        equipmentTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        VBox.setVgrow(equipmentTable, Priority.ALWAYS);

        // Closed list of statuses, as required by the assignment (UNAVAILABLE is for crew members only).
        statusBox.getItems().setAll(ResourceStatus.AVAILABLE, ResourceStatus.RESERVED, ResourceStatus.OUT_OF_SERVICE);
        statusBox.setPromptText("New status");
        stationField.setPromptText("New station ID");
        stationField.setPrefWidth(120);
        updateButton.setOnAction(e -> onUpdateEquipmentStatusClicked());

        // Selecting another row fills the form with that item's current values
        // (a live refresh of the same row does not overwrite what the user is typing).
        equipmentTable.getSelectionModel().selectedItemProperty().addListener((obs, old, selected) -> {
            if (selected != null && selected.getResourceId() != formItemId) {
                formItemId = selected.getResourceId();
                statusBox.setValue(selected.getStatus());
                stationField.setText(String.valueOf(selected.getCurrentStationId()));
            }
        });

        // Assemble layout and display the main screen
        HBox form = new HBox(8, new Label("Selected item:"), statusBox, stationField, updateButton);
        VBox root = new VBox(10, new Label("Equipment (live)"), equipmentTable, form, feedbackLabel);
        root.setPadding(new Insets(12));

        stage.setTitle("CrisisSync - Resource Management (G13)");
        stage.setScene(new Scene(root, 820, 480));
        stage.show();
    }

    public void showResources(List<Resource> resources) {
        // Save the currently selected item ID before clearing the table
        Equipment selected = equipmentTable.getSelectionModel().getSelectedItem();
        Integer selectedId = selected == null ? null : selected.getResourceId();

        // Filter and populate the table with Equipment instances only
        equipmentTable.getItems().clear();
        for (Resource resource : resources) {
            if (resource instanceof Equipment equipment) {
                equipmentTable.getItems().add(equipment);
            }
        }

        // Keep the same row selected after a live refresh.
        if (selectedId != null) {
            for (Equipment equipment : equipmentTable.getItems()) {
                if (equipment.getResourceId() == selectedId) {
                    equipmentTable.getSelectionModel().select(equipment);
                    break;
                }
            }
        }
    }

    public void onUpdateEquipmentStatusClicked() {
        // Validate user selection and form inputs before sending a network request
        Equipment selected = equipmentTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showError("Please select an equipment item in the table.");
            return;
        }
        if (statusBox.getValue() == null) {
            showError("Please choose a new status.");
            return;
        }
        int stationId;
        try {
            stationId = Integer.parseInt(stationField.getText().trim());
        } catch (NumberFormatException e) {
            showError("The station ID must be a number.");
            return;
        }

        // Send the update command to the server asynchronously via the controller
        try {
            controller.updateEquipmentStatus(selected.getResourceId(), statusBox.getValue(), stationId);
            feedbackLabel.setStyle("-fx-text-fill: gray;");
            feedbackLabel.setText("Sending update for equipment " + selected.getResourceId() + "...");
        } catch (IOException e) {
            showError("Cannot reach the server: " + e.getMessage());
        }
    }

    /** Called from the OCSF thread when the server broadcasts a change: reload the table. */
    @Override
    public void onUpdate(UpdateNotification update) {
        try {
            controller.loadResources();
        } catch (IOException e) {
            Platform.runLater(() -> showError("Cannot reach the server: " + e.getMessage()));
        }
    }

    /** Called from the OCSF thread with the server's answer to this client's own request. */
    @Override
    @SuppressWarnings("unchecked")
    public void onResponse(Response response) {
        // Ensure all JavaFX UI updates execute safely on the JavaFX Application Thread
        Platform.runLater(() -> {
            if (response.getRequestType() == RequestType.GET_RESOURCES) {
                if (response.isSuccess()) {
                    showResources((List<Resource>) response.getPayload());
                } else {
                    showError(response.getMessage());
                }
            } else if (response.getRequestType() == RequestType.UPDATE_RESOURCE) {
                if (response.isSuccess()) {
                    feedbackLabel.setStyle("-fx-text-fill: green; -fx-font-weight: bold;");
                    feedbackLabel.setText("✔ " + response.getMessage());
                } else {
                    feedbackLabel.setStyle("-fx-text-fill: firebrick; -fx-font-weight: bold;");
                    feedbackLabel.setText("✖ " + response.getMessage());
                    // Only a lost race is a conflict; other failures (e.g. no connection) are plain errors
                    if (response.getMessage().startsWith("CONFLICT")) {
                        showConflict(response.getMessage());
                    } else {
                        showError(response.getMessage());
                    }
                }
            }
        });
    }

    private void showConflict(String message) {
        Alert alert = new Alert(Alert.AlertType.WARNING, message);
        alert.setTitle("Conflict");
        alert.setHeaderText("Update rejected - another client changed this item first");
        alert.show();
    }

    private void showError(String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR, message);
        alert.setHeaderText(null);
        alert.show();
    }

    // Helper factory method to bind an Equipment getter to a TableColumn cleanly
    private static <T> TableColumn<Equipment, T> column(String title, Function<Equipment, T> value) {
        TableColumn<Equipment, T> column = new TableColumn<>(title);
        column.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(value.apply(cell.getValue())));
        return column;
    }
}