package client.boundary;

import client.control.CrisisSyncClient;
import client.control.LoginClientController;
import javafx.application.Application;
import javafx.stage.Stage;

/**
 * Entry point of G13_Prototype_Client.jar.
 */
public class ClientApp extends Application {

    @Override
    public void start(Stage primaryStage) {
        CrisisSyncClient client = new CrisisSyncClient();
        LoginClientController loginController = new LoginClientController(client);
        LoginScreen loginScreen = new LoginScreen(primaryStage, loginController);
        client.addUpdateListener(loginScreen);
    }

    public static void main(String[] args) {
        launch(args);
    }
}
