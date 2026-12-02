package server.boundary;

import javafx.application.Application;
import javafx.stage.Stage;

/**
 * Entry point of G13_Prototype_Server.jar.
 */
public class ServerApp extends Application {

    @Override
    public void start(Stage primaryStage) {
        new ServerMonitorScreen(primaryStage);
    }

    public static void main(String[] args) {
        launch(args);
    }
}
