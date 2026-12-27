package client.boundary;

import client.demo.DemoPanel;
import client.demo.DemoService;
import javafx.application.Application;
import javafx.scene.text.Font;
import javafx.stage.Stage;

/**
 * Starts the client with sample data. This is the only screen class that knows which service is used:
 * to work with the real server, create the OCSF service here instead of DemoService and remove DemoPanel.
 */
public class ClientApp extends Application {

    @Override
    public void start(Stage primaryStage) {
        loadFonts();
        DemoService service = new DemoService();
        new ClientWindow(primaryStage, service, RoleScreens::create);
        new DemoPanel(service, () -> new ClientWindow(new Stage(), service, RoleScreens::create)).show();
    }

    /** The font is inside the JAR, so the screens look the same on every computer. */
    static void loadFonts() {
        for (String name : new String[]{"IBMPlexSans-Regular.ttf", "IBMPlexSans-SemiBold.ttf"}) {
            Font.loadFont(ClientApp.class.getResourceAsStream("/client/fonts/" + name), 15);
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
