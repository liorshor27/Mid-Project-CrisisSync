package client.boundary;

import client.control.Alert;
import client.control.CrisisSyncService;
import client.control.Result;
import client.control.ServiceListener;
import client.model.UserAccount;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBoxBase;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.input.InputEvent;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.TextFlow;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * The frame around every screen: top bar with the clock, the connection and the text size, one fixed place
 * for messages, and sign-out after 15 minutes without activity. The content is the screen of the user's role.
 */
public class ClientWindow implements ServiceListener {

    private static final int IDLE_LIMIT_SECONDS = 15 * 60;
    private static final int IDLE_WARNING_SECONDS = 14 * 60;
    private static final int REDRAW_SECONDS = 20;
    private static final int PREFERRED_WIDTH = 1380;
    private static final int PREFERRED_HEIGHT = 860;
    private static final double SHARE_OF_LARGE_SCREEN = 0.8;
    private static final int MIN_WIDTH = 480;
    private static final int MIN_HEIGHT = 420;
    private static final double LARGE_WIDTH = 1700;
    private static final double LARGE_HEIGHT = 900;
    private static final double MAX_WINDOW_SCALE = 1.5;
    private static final int BASE_FONT_SIZE = 15;
    private static final int MIN_ZOOM = 90;
    private static final int MAX_ZOOM = 150;
    private static final String IDLE_WARNING =
            "You will be signed out in less than a minute because of inactivity. Press any key and keep working.";

    private final Stage stage;
    private final CrisisSyncService service;
    private final Function<ClientWindow, RoleScreen> screenFactory;
    private final BorderPane root = new BorderPane();
    private final Label clockTime = Ui.iconLabel("clock", "", "clock-time");
    private final Label clockDate = Ui.iconLabel("calendar", "");
    private final StackPane connectionSlot = new StackPane();
    private final Label zoomLabel = Ui.iconLabel("zoom", "100%");
    private final Button zoomOut = Ui.button("zoom-out", "", "down", () -> zoom(-10));
    private final Button zoomIn = Ui.button("zoom-in", "", "up", () -> zoom(10));
    private final VBox messageSlot = new VBox();
    private final VBox topBarSlot = new VBox();
    private int topBarRows;
    private final Timeline ticker;

    private UserAccount user;
    private RoleScreen screen;
    private AppDialog dialog;
    private Message message;
    private int zoom = 100;
    private double windowScale = 1;
    private boolean busy;
    private long lastActivity = System.nanoTime();
    private int seconds;

    /** The one message that is shown now. */
    private record Message(String kind, String text, int taskId, Supplier<Result> undo) {
    }

    /** screenFactory creates the screen that fits the role of the user who signed in. */
    ClientWindow(Stage stage, CrisisSyncService service, Function<ClientWindow, RoleScreen> screenFactory) {
        this.screenFactory = screenFactory;
        this.stage = stage;
        this.service = service;
        root.getStyleClass().add("root");
        Scene scene = new Scene(root);
        prepare(scene);
        scene.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (e.isAltDown() && !e.isControlDown() && screen != null && dialog == null && screen.onShortcut(e.getCode())) {
                e.consume();
            }
        });
        zoomOut.setAccessibleText("Smaller text");
        zoomIn.setAccessibleText("Larger text");

        stage.setScene(scene);
        fitToScreen();
        ticker = new Timeline(new KeyFrame(Duration.seconds(1), e -> onSecond()));
        ticker.setCycleCount(Animation.INDEFINITE);
        ticker.play();
        service.addListener(this);
        stage.setOnHidden(e -> {
            ticker.stop();
            service.removeListener(this);
        });
        scene.widthProperty().addListener((o, old, width) -> Platform.runLater(this::updateWindowScale));
        scene.heightProperty().addListener((o, old, height) -> Platform.runLater(this::updateWindowScale));
        showLogin("");
        stage.show();
    }

    /** Never larger than the free area of the screen, also when Windows enlarges everything (125%, 150%...). */
    private void fitToScreen() {
        Rectangle2D screenArea = Screen.getPrimary().getVisualBounds();
        double width = Math.min(Math.max(PREFERRED_WIDTH, screenArea.getWidth() * SHARE_OF_LARGE_SCREEN), screenArea.getWidth());
        double height = Math.min(Math.max(PREFERRED_HEIGHT, screenArea.getHeight() * SHARE_OF_LARGE_SCREEN), screenArea.getHeight());
        stage.setMinWidth(Math.min(MIN_WIDTH, width));
        stage.setMinHeight(Math.min(MIN_HEIGHT, height));
        stage.setWidth(width);
        stage.setHeight(height);
        stage.setX(screenArea.getMinX() + (screenArea.getWidth() - width) / 2);
        stage.setY(screenArea.getMinY() + (screenArea.getHeight() - height) / 2);
    }

    // ------------------------------------------------------------------ signing in and out

    /** notice explains why the user is back here, or is empty. */
    void showLogin(String notice) {
        user = null;
        screen = null;
        message = null;
        busy = false;
        if (dialog != null) {
            dialog.close();
        }
        updateClock();
        HBox top = Ui.styled(Ui.row(16, Ui.label("CrisisSync", "brand"), Ui.spacer(), clockTime, clockDate), "topbar");
        root.setTop(top);
        LoginScreen login = new LoginScreen(this, notice);
        root.setCenter(login.getView());
        stage.setTitle("CrisisSync - Sign in (G13)");
        login.focusFirstField();
    }

    void signIn(UserAccount account) {
        user = account;
        message = null;
        touch();
        screen = screenFactory.apply(this);
        stage.setTitle("CrisisSync - " + account.getRole().getLabel() + " (G13)");
        VBox header = new VBox(topBarSlot, messageSlot);
        drawTopBar();
        root.setTop(header);
        root.setCenter(screen.getView());
        onDataChanged();
        screen.getView().requestFocus(); // Tab starts from the content and not from the top bar
    }

    /** One row, or more rows when the window is small or the text is large. */
    private void drawTopBar() {
        updateClock();
        Label who = Ui.iconLabel("user", user.getFullName() + ", " + user.getRole().getLabel());
        Button signOut = Ui.button("sign-out", "Sign out", null, () -> showLogin(""));
        HBox size = Ui.row(8, zoomOut, zoomLabel, zoomIn);
        Label brand = Ui.label("CrisisSync", "brand");
        topBarRows = rowsOfTopBar();
        Pane bar = switch (topBarRows) {
            case 1 -> Ui.row(16, brand, connectionSlot, Ui.spacer(), clockTime, clockDate, Ui.spacer(), who, size, signOut);
            case 2 -> new VBox(8, Ui.row(16, brand, connectionSlot, Ui.spacer(), clockTime, clockDate),
                    Ui.row(16, who, Ui.spacer(), size, signOut));
            default -> new FlowPane(16, 8, brand, connectionSlot, clockTime, clockDate, who, size, signOut);
        };
        topBarSlot.getChildren().setAll(Ui.styled(bar, "topbar"));
        for (Region part : List.of(brand, connectionSlot, clockTime, clockDate, who, size, zoomLabel)) {
            part.setMinWidth(Region.USE_PREF_SIZE);
        }
    }

    private void redrawTopBar() {
        Node focused = stage.getScene().getFocusOwner();
        if (user != null) {
            drawTopBar();
        }
        if (focused == zoomIn || focused == zoomOut) {
            focused.requestFocus();
        }
    }

    /** 3 means as many rows as needed. */
    private int rowsOfTopBar() {
        double width = stage.getScene().getWidth() / getTextScale();
        return width >= 1120 ? 1 : width >= 620 ? 2 : 3;
    }

    // ------------------------------------------------------------------ messages

    /** Shows the result of an action in the message line. It stays until it is dismissed or replaced. */
    void showMessage(String kind, String text) {
        message = new Message(kind, text, 0, null);
        drawMessages();
    }

    void showResult(Result result) {
        message = new Message(result.success() ? "ok" : "error", result.message(), 0, result.undo());
        drawMessages();
    }

    void clearMessage() {
        message = null;
        drawMessages();
    }

    private void drawMessages() {
        if (screen != null && isInside(stage.getScene().getFocusOwner(), messageSlot)) {
            screen.getView().requestFocus(); // the pressed button is about to disappear
        }
        messageSlot.getChildren().clear();
        if (!service.isConnected()) {
            messageSlot.getChildren().add(messageLine("error", "**Connection to the server was lost.** What you see may be "
                    + "out of date. Trying to reconnect. Actions are off until then."));
        }
        if (message == null) {
            return;
        }
        HBox line = messageLine(message.kind(), message.text());
        if (message.undo() != null && service.isConnected()) {
            Supplier<Result> undo = message.undo();
            line.getChildren().add(Ui.button("message-undo", "Undo", "undo", () -> {
                message = null;
                showResult(undo.get());
            }));
        }
        Runnable go = message.taskId() == 0 || screen == null ? null : screen.goToTask(message.taskId());
        if (go != null) {
            line.getChildren().add(Ui.button("message-go", "Go to task", null, go));
        }
        line.getChildren().add(Ui.button("message-dismiss", "Dismiss", null, this::clearMessage));
        messageSlot.getChildren().add(line);
    }

    private static HBox messageLine(String kind, String text) {
        TextFlow flow = Ui.rich(text);
        HBox.setHgrow(flow, Priority.ALWAYS);
        HBox line = new HBox(10, new Icon(Ui.iconOf(kind)), flow);
        line.setFillHeight(false);
        line.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        line.getStyleClass().addAll("message", kind);
        line.setAccessibleRole(javafx.scene.AccessibleRole.TEXT);
        line.setAccessibleText(Ui.plain(text));
        return line;
    }

    // ------------------------------------------------------------------ actions

    /**
     * Runs one action and handles the answer on the JavaFX thread. By default the answer is shown in the
     * message line; onAnswer runs after that, for example to select a new task.
     */
    void run(CompletableFuture<Result> action, Consumer<Result> onAnswer) {
        action.whenComplete((result, error) -> onFxThread(() -> {
            if (user == null) {
                return; // signed out before the answer arrived
            }
            onAnswer.accept(error == null ? result
                    : Result.failed("The server did not answer, so the result is not known. Check the screen before trying again."));
            refresh();
        }));
    }

    void run(CompletableFuture<Result> action) {
        run(action, this::showResult);
    }

    private static void onFxThread(Runnable work) {
        if (Platform.isFxApplicationThread()) {
            work.run();
        } else {
            Platform.runLater(work);
        }
    }

    /** False while there is no connection, or while the server works on this window's action. */
    boolean canAct() {
        return service.isConnected() && !busy;
    }

    void setBusy(boolean value) {
        busy = value;
        refresh();
    }

    // ------------------------------------------------------------------ changes from other users

    @Override
    public void onDataChanged() {
        if (user == null) {
            return;
        }
        List<Alert> alerts = service.takeAlerts(user);
        if (!alerts.isEmpty()) {
            // An alert that needs an action wins over the ones that only inform
            Alert shown = alerts.stream().filter(Alert::urgent).reduce((a, b) -> b).orElse(alerts.getLast());
            screen.onAlert(shown);
            message = new Message(shown.urgent() ? "error" : "info", shown.text(), shown.taskId(), null);
        }
        refresh();
    }

    @Override
    public void onConnectionChanged(boolean connected) {
        if (user != null) {
            message = connected ? new Message("ok", "Connected again. The screen is up to date.", 0, null) : null;
            refresh();
        }
    }

    void refresh() {
        if (screen == null) {
            return;
        }
        boolean online = service.isConnected();
        Label state = Ui.iconLabel(online ? "done" : "warning", online ? "Connected" : "No connection");
        connectionSlot.getChildren().setAll(Ui.styled(new StackPane(state), online ? "connected" : "disconnected"));
        if (online) {
            state.getGraphic().getStyleClass().add("status-completed");
            Icon icon = (Icon) state.getGraphic();
            icon.textFillProperty().unbind();
        }
        boolean working = isInside(stage.getScene().getFocusOwner(), screen.getView());
        screen.refresh();
        if (working && !isInside(stage.getScene().getFocusOwner(), screen.getView())) {
            screen.getView().requestFocus();
        }
        drawMessages();
    }

    /**
     * Replaces the content of a pane and keeps the keyboard focus and the scroll positions, so a live update
     * does not disturb the user. It works by the IDs of the controls.
     */
    static void replaceContent(Pane host, Node... content) {
        Scene scene = host.getScene();
        Node focused = scene == null ? null : scene.getFocusOwner();
        String focusedId = focused != null && isInside(focused, host) ? focused.getId() : null;
        java.util.Map<String, double[]> positions = new java.util.HashMap<>();
        for (Node node : host.lookupAll(".scroll-pane")) {
            if (node instanceof ScrollPane scroll && scroll.getId() != null) {
                positions.put(scroll.getId(), new double[]{scroll.getHvalue(), scroll.getVvalue()});
            }
        }
        host.getChildren().setAll(content);
        if (focusedId == null && positions.isEmpty()) {
            return;
        }
        host.applyCss();
        host.layout();
        positions.forEach((id, position) -> {
            if (host.lookup("#" + id) instanceof ScrollPane scroll) {
                scroll.setHvalue(position[0]);
                scroll.setVvalue(position[1]);
            }
        });
        Node again = focusedId == null ? null : host.lookup("#" + focusedId);
        if (again != null && !again.isDisabled()) {
            again.requestFocus();
        } else if (focusedId != null) {
            host.requestFocus(); // the control is gone, so Tab continues from the same area
        }
    }

    private static boolean isInside(Node node, Node ancestor) {
        for (Node n = node; n != null; n = n.getParent()) {
            if (n == ancestor) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ clock and inactivity

    private void onSecond() {
        updateClock();
        if (user == null) {
            return;
        }
        checkIdle((System.nanoTime() - lastActivity) / 1_000_000_000L);
        // Running times on the screen move forward, unless the user has a list open
        boolean listOpen = stage.getScene().getFocusOwner() instanceof ComboBoxBase<?> box && box.isShowing();
        if (user != null && ++seconds % REDRAW_SECONDS == 0 && dialog == null && !listOpen) {
            screen.refresh();
        }
    }

    void checkIdle(long idleSeconds) {
        boolean warned = message != null && message.text().equals(IDLE_WARNING);
        if (idleSeconds >= IDLE_LIMIT_SECONDS) {
            showLogin("You were signed out after 15 minutes without activity. Sign in to continue.");
        } else if (idleSeconds >= IDLE_WARNING_SECONDS) {
            if (dialog != null) {
                dialog.showIdleWarning(IDLE_WARNING);
            } else if (!warned) {
                showMessage("warning", IDLE_WARNING);
            }
        } else if (warned) {
            clearMessage();
        }
    }

    private void touch() {
        lastActivity = System.nanoTime();
        if (dialog != null) {
            dialog.showIdleWarning(null);
        }
    }

    private void updateClock() {
        LocalDateTime now = LocalDateTime.now();
        clockTime.setText(now.format(DateTimeFormatter.ofPattern("HH:mm")));
        clockDate.setText(now.format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.ENGLISH)));
    }

    // ------------------------------------------------------------------ text size

    private void zoom(int change) {
        zoom = Math.clamp(zoom + change, MIN_ZOOM, MAX_ZOOM);
        zoomLabel.setText(zoom + "%");
        applyTextSize(stage.getScene());
        if (rowsOfTopBar() != topBarRows) {
            redrawTopBar();
        }
        zoomOut.setDisable(zoom == MIN_ZOOM);
        zoomIn.setDisable(zoom == MAX_ZOOM);
        refresh();
    }

    double getTextScale() {
        return zoom / 100.0 * windowScale;
    }

    /** On a very large window everything grows a little, so it stays easy to read. */
    private void updateWindowScale() {
        Scene scene = stage.getScene();
        double exact = Math.min(scene.getWidth() / LARGE_WIDTH, scene.getHeight() / LARGE_HEIGHT);
        double scale = Math.clamp(Math.round(exact * 10) / 10.0, 1, MAX_WINDOW_SCALE);
        if (scale != windowScale) {
            windowScale = scale;
            applyTextSize(scene);
            refresh();
        }
        if (user != null && rowsOfTopBar() != topBarRows) {
            redrawTopBar();
        }
    }

    private void applyTextSize(Scene scene) {
        scene.getRoot().setStyle("-fx-font-size: " + BASE_FONT_SIZE * getTextScale() + "px;");
    }

    /** Gives a scene the shared style and text size, and counts its keys and clicks as activity. */
    void prepare(Scene scene) {
        scene.getStylesheets().add(ClientWindow.class.getResource("/client/crisissync.css").toExternalForm());
        applyTextSize(scene);
        scene.addEventFilter(InputEvent.ANY, e -> {
            if (e.getEventType() == KeyEvent.KEY_PRESSED || e.getEventType() == MouseEvent.MOUSE_PRESSED) {
                touch();
            }
        });
    }

    // ------------------------------------------------------------------ dialogs and access

    void dialogOpened(AppDialog opened) {
        dialog = opened;
        root.setOpacity(0.45); // the window behind is not active now
    }

    void dialogClosed(AppDialog closed) {
        if (dialog == closed) {
            dialog = null;
            root.setOpacity(1);
            refresh();
        }
    }

    Stage getStage() {
        return stage;
    }

    CrisisSyncService getService() {
        return service;
    }

    UserAccount getUser() {
        return user;
    }

    /** The screen of the signed-in user, or null on the sign-in page. Used by the demo panel. */
    RoleScreen getScreen() {
        return screen;
    }
}
