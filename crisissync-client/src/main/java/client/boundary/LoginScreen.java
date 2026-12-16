package client.boundary;

import client.control.LoginClientController;
import client.control.UpdateListener;
import common.protocol.RequestType;
import common.protocol.Response;
import common.protocol.UpdateNotification;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.io.IOException;

/**
 * The first client screen. The user types the server IP address and port:
 * nothing is fixed in the code, so each lab computer can reach the server machine.
 */
public class LoginScreen extends UpdateListener {

    // UI controls for server connection details and status feedback
    private final TextField serverIpField = new TextField();
    private final TextField portField = new TextField("5555");
    private final Button connectButton = new Button("Connect");
    private final Label statusLabel = new Label("Not connected");

    private final LoginClientController controller;
    /** What to open after a successful connection (set by ClientApp). */
    private final Runnable onConnected;

    public LoginScreen(Stage stage, LoginClientController controller, Runnable onConnected) {
        this.controller = controller;
        this.onConnected = onConnected;

        serverIpField.setPromptText("e.g. 192.168.1.10");

        // Arrange input labels and text fields in a clean 2-column grid
        GridPane form = new GridPane();
        form.setHgap(8);
        form.setVgap(8);
        form.addRow(0, new Label("Server IP:"), serverIpField);
        form.addRow(1, new Label("Server port:"), portField);

        // Trigger connection on button click or when pressing Enter
        connectButton.setDefaultButton(true);
        connectButton.setOnAction(e -> onConnectClicked());

        VBox root = new VBox(12, form, connectButton, statusLabel);
        root.setPadding(new Insets(16));

        // Configure the primary window and ensure clean logout when closed
        stage.setTitle("CrisisSync - Client (G13)");
        stage.setScene(new Scene(root, 360, 200));
        stage.setOnCloseRequest(e -> controller.logout());
        stage.show();
    }

    public void onConnectClicked() {
        // Validate that the host field is not empty
        String host = serverIpField.getText().trim();
        if (host.isEmpty()) {
            showError("Please enter the server IP address.");
            return;
        }

        // Validate that the port input is a valid integer
        int port;
        try {
            port = Integer.parseInt(portField.getText().trim());
        } catch (NumberFormatException e) {
            showError("The port must be a number.");
            return;
        }

        // Attempt to open the network connection via the controller
        try {
            controller.connect(host, port);
        } catch (IOException e) {
            statusLabel.setStyle("-fx-text-fill: firebrick;");
            statusLabel.setText("Not connected");
            showError("Cannot connect to " + host + ":" + port + "\n" + e.getMessage());
            return;
        }

        // Update UI status and execute the screen-switch callback provided by ClientApp
        statusLabel.setStyle("-fx-text-fill: green; -fx-font-weight: bold;");
        statusLabel.setText("Connected to " + host + ":" + port);
        onConnected.run();
    }

    public void showError(String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR, message);
        alert.setHeaderText(null);
        alert.showAndWait();
    }

    @Override
    public void onUpdate(UpdateNotification update) {
        // Live updates are shown by ResourceManagementScreen.
    }

    @Override
    public void onResponse(Response response) {
        // Only login answers belong to this screen; equipment answers go to ResourceManagementScreen.
        if (response.getRequestType() == RequestType.LOGIN && !response.isSuccess()) {
            // Marshal UI updates from the OCSF network thread back to the JavaFX Application Thread
            Platform.runLater(() -> showError(response.getMessage()));
        }
    }
}