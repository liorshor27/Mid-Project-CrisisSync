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
public class ServerMonitorScreen extends ServerActivityListener {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final TextField portField = new TextField("5555");
    private final TextField dbUrlField = new TextField("jdbc:mysql://localhost:3306/crisissync_proto");
    private final TextField dbUserField = new TextField("root");
    private final PasswordField dbPasswordField = new PasswordField();
    private final Button startButton = new Button("Start Server");
    private final Button stopButton = new Button("Stop Server");
    private final ListView<String> clientList = new ListView<>();
    private final TextArea logArea = new TextArea();

    private CrisisSyncServer server;

    public ServerMonitorScreen(Stage stage) {
        GridPane settings = new GridPane();
        settings.setHgap(8);
        settings.setVgap(8);
        settings.addRow(0, new Label("Server port:"), portField);
        settings.addRow(1, new Label("MySQL URL:"), dbUrlField);
        settings.addRow(2, new Label("MySQL user:"), dbUserField);
        settings.addRow(3, new Label("MySQL password:"), dbPasswordField);
        GridPane.setHgrow(dbUrlField, Priority.ALWAYS);

        startButton.setOnAction(e -> onStartServerClicked());
        stopButton.setOnAction(e -> onStopServerClicked());
        stopButton.setDisable(true);
        HBox buttons = new HBox(8, startButton, stopButton);

        clientList.setPrefHeight(120);
        logArea.setEditable(false);
        logArea.setWrapText(true);
        VBox.setVgrow(logArea, Priority.ALWAYS);

        VBox root = new VBox(10, settings, buttons,
                new Label("Clients (IP | host name | status):"), clientList,
                new Label("Event log:"), logArea);
        root.setPadding(new Insets(12));

        stage.setTitle("CrisisSync - Server Monitor (G13)");
        stage.setScene(new Scene(root, 640, 600));
        stage.setOnCloseRequest(e -> {
            onStopServerClicked();
            Platform.exit();
            System.exit(0);
        });
        stage.show();
    }

    public void onStartServerClicked() {
        int port;
        try {
            port = Integer.parseInt(portField.getText().trim());
        } catch (NumberFormatException e) {
            appendLog("Invalid port: " + portField.getText());
            return;
        }

        try {
            server = new CrisisSyncServer(port,
                    dbUrlField.getText().trim(), dbUserField.getText().trim(), dbPasswordField.getText());
        } catch (SQLException e) {
            appendLog("Cannot connect to MySQL: " + e.getMessage());
            return;
        }
        appendLog("Connected to MySQL: " + dbUrlField.getText().trim());

        server.addServerListener(this);
        try {
            server.listen();
        } catch (IOException e) {
            appendLog("Cannot listen on port " + port + ": " + e.getMessage());
            server = null;
            return;
        }
        appendLog("Server is listening on port " + port);
        setRunning(true);
    }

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

    private void appendLog(String text) {
        String line = "[" + java.time.LocalTime.now().format(TIME_FORMAT) + "] " + text;
        Platform.runLater(() -> logArea.appendText(line + System.lineSeparator()));
    }

    private void setRunning(boolean running) {
        startButton.setDisable(running);
        stopButton.setDisable(!running);
        portField.setDisable(running);
        dbUrlField.setDisable(running);
        dbUserField.setDisable(running);
        dbPasswordField.setDisable(running);
    }
}
