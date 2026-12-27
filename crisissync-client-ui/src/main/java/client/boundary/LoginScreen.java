package client.boundary;

import client.model.UserAccount;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/** Connecting to the server and then signing in. The account fields open only after the connection. */
public class LoginScreen {

    private static String lastHost = "192.168.1.10";
    private static String lastPort = "5555";
    private static boolean connected;

    private final ClientWindow window;
    private final StackPane view = new StackPane();
    private final TextField serverIpField = new TextField(lastHost);
    private final TextField portField = new TextField(lastPort);
    private final TextField usernameField = new TextField();
    private final PasswordField passwordField = new PasswordField();
    private final TextField visiblePasswordField = new TextField();
    private final FormField hostBox = new FormField("Server IP address", serverIpField);
    private final FormField portBox = new FormField("Port", portField);
    private final FormField usernameBox = new FormField("User name", usernameField);
    private final FormField passwordBox;
    private final VBox serverGroup = new VBox(14);
    private final VBox accountGroup = new VBox(14);

    LoginScreen(ClientWindow window, String notice) {
        this.window = window;

        // The same password in two fields: hidden, and visible on request
        visiblePasswordField.textProperty().bindBidirectional(passwordField.textProperty());
        visiblePasswordField.setVisible(false);
        visiblePasswordField.setAccessibleText("Password");
        passwordBox = new FormField("Password", passwordField);
        passwordBox.getChildren().remove(passwordField);
        passwordBox.getChildren().add(1, new StackPane(passwordField, visiblePasswordField));

        serverGroup.getStyleClass().add("form-group");
        accountGroup.getStyleClass().add("form-group");
        VBox page = new VBox(16, Ui.label("Sign in", "h1"), serverGroup, accountGroup, Ui.box("info",
                "This version works with sample data and is not connected to a real server yet. The password is **demo1234**. "
                        + "User names: **dispatcher**, **commander**, **crew**, **logistics**, **admin**"));
        page.setMaxWidth(440 * window.getTextScale());
        page.setStyle("-fx-padding: 3em 0;");
        page.setFillWidth(true);
        ScrollPane scroll = Ui.scroll(new StackPane(page));
        view.getChildren().add(scroll);
        draw();
        if (!notice.isEmpty()) {
            accountGroup.getChildren().add(1, Ui.box("info", notice));
        }
    }

    private void draw() {
        serverGroup.getChildren().setAll(Ui.heading("h3", "server", "Server"));
        if (connected) {
            HBox state = Ui.box("ok", "Connected to " + lastHost + ":" + lastPort);
            state.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
            state.setFillHeight(false);
            state.getChildren().add(Ui.button("change-server", "Change", null, () -> {
                connected = false;
                draw();
                serverIpField.requestFocus();
            }));
            serverGroup.getChildren().add(state);
        } else {
            HBox.setHgrow(hostBox, Priority.ALWAYS);
            portBox.setPrefWidth(110);
            portBox.setMinWidth(110);
            Button connect = Ui.fullWidth(Ui.button("connect", "Connect", null, this::onConnectClicked, "primary"));
            connect.setDefaultButton(true);
            serverGroup.getChildren().addAll(new HBox(12, hostBox, portBox), connect);
        }

        accountGroup.getChildren().setAll(Ui.heading("h3", "user", "Your account"));
        if (!connected) {
            accountGroup.getChildren().add(Ui.label("Connect to the server first.", "secondary"));
        }
        CheckBox show = new CheckBox("Show password");
        show.setSelected(visiblePasswordField.isVisible());
        show.setOnAction(e -> {
            visiblePasswordField.setVisible(show.isSelected());
            passwordField.setVisible(!show.isSelected());
        });
        Button signIn = Ui.fullWidth(Ui.button("sign-in", "Sign in", null, this::onLoginClicked, "primary"));
        signIn.setDefaultButton(connected);
        signIn.setDisable(!connected);
        usernameField.setDisable(!connected);
        passwordField.setDisable(!connected);
        show.setDisable(!connected);
        accountGroup.getChildren().addAll(usernameBox, passwordBox, show, signIn);
    }

    void focusFirstField() {
        view.applyCss(); // the fields enter the window only when the scroll pane is ready
        view.layout();
        (connected ? usernameField : serverIpField).requestFocus();
    }

    private void onConnectClicked() {
        String host = serverIpField.getText().trim();
        String port = portField.getText().trim();
        hostBox.check(isIpAddress(host), "Enter four numbers separated by dots, for example 192.168.1.10");
        portBox.check(port.matches("\\d{1,5}") && Integer.parseInt(port) >= 1 && Integer.parseInt(port) <= 65535,
                "Enter a number from 1 to 65535");
        if (!FormField.allValid(hostBox, portBox)) {
            return;
        }
        window.getService().connect(host, Integer.parseInt(port)).thenAccept(result -> {
            if (!result.success()) {
                hostBox.setError(result.message());
                return;
            }
            lastHost = host;
            lastPort = port;
            connected = true;
            draw();
            usernameField.requestFocus();
        });
    }

    private static boolean isIpAddress(String text) {
        if (!text.matches("\\d{1,3}(\\.\\d{1,3}){3}")) {
            return false;
        }
        for (String part : text.split("\\.")) {
            if (Integer.parseInt(part) > 255) {
                return false;
            }
        }
        return true;
    }

    private void onLoginClicked() {
        String username = usernameField.getText().trim();
        String password = passwordField.getText();
        usernameBox.check(!username.isEmpty(), "Enter your user name");
        passwordBox.check(!password.isEmpty(), "Enter your password");
        if (!FormField.allValid(usernameBox, passwordBox)) {
            return;
        }
        UserAccount[] account = new UserAccount[1];
        window.getService().login(username, password, user -> account[0] = user).thenAccept(result -> {
            if (result.success()) {
                window.signIn(account[0]);
            } else {
                passwordBox.setError(result.message());
                TextField field = visiblePasswordField.isVisible() ? visiblePasswordField : passwordField;
                field.requestFocus();
                field.selectAll();
            }
        });
    }

    Node getView() {
        return view;
    }
}
