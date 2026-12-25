package server.boundary;

import common.entity.AuditLogEntry;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import server.control.CrisisSyncServer;
import server.control.ServerActivityListener;

import java.io.IOException;
import java.sql.SQLException;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * The server monitor window: server port and MySQL connection details,
 * start/stop, the list of connected clients and a live event log.
 * The MySQL credentials are typed here, on the server machine only.
 */
// Extends ServerActivityListener to receive real-time callbacks from the server controller
public class ServerMonitorScreen extends ServerActivityListener {

    // Formats timestamps shown in the event log (e.g., 18:10:55)
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");

    // UI input fields with default values for port and MySQL connection
    private final TextField portField = new TextField("5555");
    private final TextField dbUrlField = new TextField("jdbc:mysql://localhost:3306/crisissync");
    private final TextField dbUserField = new TextField("root");
    private final PasswordField dbPasswordField = new PasswordField();

    // Control buttons and live display components
    private final Button startButton = new Button("Start Server");
    private final Button stopButton = new Button("Stop Server");
    private final ListView<String> clientList = new ListView<>();
    private final TextArea logArea = new TextArea();

    // Reference to the active server instance (null when stopped)
    private CrisisSyncServer server;

    // Builds the JavaFX layout, wires button actions, and displays the window
    public ServerMonitorScreen(Stage stage) {
        // Arrange connection settings in a 2-column grid
        GridPane settings = new GridPane();
        settings.setHgap(8);
        settings.setVgap(8);
        settings.addRow(0, new Label("Server port:"), portField);
        settings.addRow(1, new Label("MySQL URL:"), dbUrlField);
        settings.addRow(2, new Label("MySQL user:"), dbUserField);
        settings.addRow(3, new Label("MySQL password:"), dbPasswordField);
        GridPane.setHgrow(dbUrlField, Priority.ALWAYS);

        // Bind button click handlers and disable Stop until the server starts
        startButton.setOnAction(e -> onStartServerClicked());
        stopButton.setOnAction(e -> onStopServerClicked());
        stopButton.setDisable(true);
        HBox buttons = new HBox(8, startButton, stopButton);

        // Configure read-only log area to wrap text and expand vertically
        clientList.setPrefHeight(120);
        logArea.setEditable(false);
        logArea.setWrapText(true);
        VBox.setVgrow(logArea, Priority.ALWAYS);

        // Assemble all UI elements vertically with padding
        VBox root = new VBox(10, settings, buttons,
                new Label("Clients (IP | host name | status):"), clientList,
                new Label("Event log:"), logArea);
        root.setPadding(new Insets(12));

        stage.setTitle("CrisisSync - Server Monitor (G13)");
        stage.setScene(new Scene(root, 640, 600));
        // Ensure the server is cleanly stopped and all background threads exit when the window closes
        stage.setOnCloseRequest(e -> {
            onStopServerClicked();
            Platform.exit();
            System.exit(0);
        });
        stage.show();
    }

    // Validates input, connects to MySQL, registers this UI as a listener, and starts listening
    public void onStartServerClicked() {
        int port;
        try {
            port = Integer.parseInt(portField.getText().trim());
        } catch (NumberFormatException e) {
            appendLog("Invalid port: " + portField.getText());
            return;
        }

        // Attempt to initialize the server and open the database connection
        try {
            server = new CrisisSyncServer(port,
                    dbUrlField.getText().trim(), dbUserField.getText().trim(), dbPasswordField.getText());
        } catch (SQLException e) {
            appendLog("Cannot connect to MySQL: " + e.getMessage());
            return;
        }
        appendLog("Connected to MySQL: " + dbUrlField.getText().trim());

        // Subscribe to server events and begin accepting client connections
        server.addServerListener(this);
        try {
            server.listen();
        } catch (IOException e) {
            appendLog("Cannot listen on port " + port + ": " + e.getMessage());
            server.closeDatabase();
            server = null;
            return;
        }
        appendLog("Server is listening on port " + port);
        setRunning(true);
    }

    // Closes the active server socket and resets the UI to the stopped state
    public void onStopServerClicked() {
        if (server == null) {
            return;
        }
        try {
            server.close();
        } catch (IOException e) {
            appendLog("Error while stopping the server: " + e.getMessage());
        }
        server = null;
        appendLog("Server stopped");
        setRunning(false);
    }

    /** Called from OCSF threads, so the UI is updated on the JavaFX thread. */
    @Override
    public void onClientListChanged(List<String> clients) {
        Platform.runLater(() -> clientList.getItems().setAll(clients));
    }

    /** Called from OCSF threads, so the UI is updated on the JavaFX thread. */
    @Override
    public void onAuditEntry(AuditLogEntry entry) {
        String line = "[" + entry.getTimestamp().format(TIME_FORMAT) + "] "
                + entry.getAction() + " - " + entry.getDetails();
        Platform.runLater(() -> logArea.appendText(line + System.lineSeparator()));
    }

    // Appends a timestamped status message to the log area on the JavaFX thread
    private void appendLog(String text) {
        String line = "[" + java.time.LocalTime.now().format(TIME_FORMAT) + "] " + text;
        Platform.runLater(() -> logArea.appendText(line + System.lineSeparator()));
    }

    // Toggles button and input field availability so settings cannot be edited while running
    private void setRunning(boolean running) {
        startButton.setDisable(running);
        stopButton.setDisable(!running);
        portField.setDisable(running);
        dbUrlField.setDisable(running);
        dbUserField.setDisable(running);
        dbPasswordField.setDisable(running);
    }
}