package client.boundary;

import client.control.CrisisSyncClient;
import client.control.LoginClientController;
import client.control.LogisticsClientController;
import javafx.application.Application;
import javafx.scene.control.Alert;
import javafx.stage.Stage;

import java.io.IOException;

/**
 * Entry point of G13_Prototype_Client.jar.
 * Opens the login screen; after a successful connection it switches the same window
 * to the resource management screen and loads the equipment table.
 */
public class ClientApp extends Application {

    @Override
    public void start(Stage primaryStage) {
        // Initialize a single shared network client for the entire session
        CrisisSyncClient client = new CrisisSyncClient();

        // Inject the shared client into the controllers (Dependency Injection)
        LoginClientController loginController = new LoginClientController(client);
        LogisticsClientController logisticsController = new LogisticsClientController(client);

        // Open the login screen and define the callback to run after successful login
        LoginScreen loginScreen = new LoginScreen(primaryStage, loginController, () -> {
            // Switch the main window to the resource management screen
            ResourceManagementScreen resourceScreen = new ResourceManagementScreen(primaryStage, logisticsController);

            // Register the screen as a listener before requesting data, so it doesn't miss the response
            client.addUpdateListener(resourceScreen);

            try {
                // Trigger the initial load of equipment data from the server
                logisticsController.loadResources();
            } catch (IOException e) {
                new Alert(Alert.AlertType.ERROR, "Cannot load the equipment: " + e.getMessage()).show();
            }
        });

        // Register the login screen to receive server updates (e.g., auth success/failure)
        client.addUpdateListener(loginScreen);
    }

    public static void main(String[] args) {
        // Boot the JavaFX runtime and invoke start()
        launch(args);
    }
}