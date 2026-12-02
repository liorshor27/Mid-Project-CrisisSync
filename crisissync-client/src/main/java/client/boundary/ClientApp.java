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
        CrisisSyncClient client = new CrisisSyncClient();
        LoginClientController loginController = new LoginClientController(client);
        LogisticsClientController logisticsController = new LogisticsClientController(client);

        LoginScreen loginScreen = new LoginScreen(primaryStage, loginController, () -> {
            ResourceManagementScreen resourceScreen = new ResourceManagementScreen(primaryStage, logisticsController);
            client.addUpdateListener(resourceScreen);
            try {
                logisticsController.loadResources(); // first load, after the screen listens for the answer
            } catch (IOException e) {
                new Alert(Alert.AlertType.ERROR, "Cannot load the equipment: " + e.getMessage()).show();
            }
        });
        client.addUpdateListener(loginScreen);
    }

    public static void main(String[] args) {
        launch(args);
    }
}