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

        GridPane form = new GridPane();
        form.setHgap(8);
        form.setVgap(8);
        form.addRow(0, new Label("Server IP:"), serverIpField);
        form.addRow(1, new Label("Server port:"), portField);

        connectButton.setDefaultButton(true);
        connectButton.setOnAction(e -> onConnectClicked());

        VBox root = new VBox(12, form, connectButton, statusLabel);
        root.setPadding(new Insets(16));

        stage.setTitle("CrisisSync - Client (G13)");
        stage.setScene(new Scene(root, 360, 200));
        stage.setOnCloseRequest(e -> controller.logout());
        stage.show();
    }

    public void onConnectClicked() {
        String host = serverIpField.getText().trim();
        if (host.isEmpty()) {
            showError("Please enter the server IP address.");
            return;
        }
        int port;
        try {
            port = Integer.parseInt(portField.getText().trim());
        } catch (NumberFormatException e) {
            showError("The port must be a number.");
            return;
        }

        try {
            controller.connect(host, port);
        } catch (IOException e) {
            statusLabel.setStyle("-fx-text-fill: firebrick;");
            statusLabel.setText("Not connected");
            showError("Cannot connect to " + host + ":" + port + "\n" + e.getMessage());
            return;
        }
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
            Platform.runLater(() -> showError(response.getMessage()));
        }
    }
}