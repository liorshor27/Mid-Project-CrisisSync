package server.boundary;

import javafx.application.Application;
import javafx.stage.Stage;

/**
 * Entry point of G13_Prototype_Server.jar.
 */
// Extends JavaFX Application to serve as the main GUI launcher for the server monitor
public class ServerApp extends Application {

    // Called automatically by JavaFX after launching; builds and displays the main server window
    @Override
    public void start(Stage primaryStage) {
        new ServerMonitorScreen(primaryStage);
    }

    // Standard Java entry point that initializes the JavaFX runtime and triggers start()
    public static void main(String[] args) {
        launch(args);
    }
}