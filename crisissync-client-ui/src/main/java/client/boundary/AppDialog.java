package client.boundary;

import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.RadioButton;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextInputControl;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Screen;
import javafx.stage.Stage;

/**
 * A question or a form above the main window. The buttons say exactly what they do.
 * Enter confirms and Esc goes back.
 */
class AppDialog {

    private final ClientWindow window;
    private final Stage stage = new Stage();
    private final VBox content = new VBox(16);
    private final VBox noticeSlot = new VBox();
    private final VBox idleSlot = new VBox();
    private final Button confirmButton;

    AppDialog(ClientWindow window, String icon, String title, String confirmText, String confirmStyle, String backText) {
        this.window = window;
        content.getChildren().add(Ui.heading("h2", icon, title));
        content.getStyleClass().add("dialog-content");

        Button backButton = Ui.button("dialog-back", backText, null, this::close);
        backButton.setCancelButton(true);
        confirmButton = Ui.button("dialog-confirm", confirmText, null, () -> { }, confirmStyle);
        confirmButton.setDefaultButton(true);
        HBox footer = Ui.row(10, Ui.spacer(), backButton, confirmButton);
        footer.getStyleClass().add("dialog-footer");

        ScrollPane scroll = Ui.scroll(content);
        VBox.setVgrow(scroll, Priority.ALWAYS);
        VBox root = new VBox(scroll, idleSlot, footer);
        root.getStyleClass().addAll("root", "dialog-root");

        Scene scene = new Scene(root, Math.min(600 * window.getTextScale(),
                Screen.getPrimary().getVisualBounds().getWidth() - 40), 200);
        window.prepare(scene);
        stage.setScene(scene);
        stage.setTitle(title);
        stage.initOwner(window.getStage());
        stage.initModality(Modality.WINDOW_MODAL);
        stage.setOnHidden(e -> window.dialogClosed(this));
    }

    AppDialog add(Node... nodes) {
        content.getChildren().addAll(nodes);
        return this;
    }

    /** What the confirm button does. The dialog stays open until close() is called. */
    AppDialog onConfirm(Runnable action) {
        confirmButton.setOnAction(e -> action.run());
        return this;
    }

    void show() {
        window.dialogOpened(this);
        stage.setOnShown(e -> {
            fitHeight();
            centerOnOwner();
            Platform.runLater(() -> { // the exact height is known only after the first layout
                fitHeight();
                centerOnOwner();
            });
        });
        stage.show();
        Node first = findInput(content);
        if (first == null) {
            first = stage.getScene().lookup("#dialog-back"); // a question: the safe answer first
        }
        first.requestFocus();
    }

    private static Node findInput(Parent parent) {
        for (Node node : parent.getChildrenUnmodifiable()) {
            if (node instanceof TextInputControl || node instanceof ComboBox || node instanceof RadioButton) {
                return node;
            }
            Node inside = node instanceof Pane pane ? findInput(pane) : null;
            if (inside != null) {
                return inside;
            }
        }
        return null;
    }

    /** As tall as the content, but never taller than the screen. */
    void fitHeight() {
        double width = stage.getScene().getWidth();
        content.applyCss();
        stage.getScene().getRoot().applyCss();
        double wanted = content.prefHeight(width) + idleSlot.prefHeight(width)
                + stage.getScene().getRoot().getChildrenUnmodifiable().getLast().prefHeight(width) + 6;
        double height = Math.min(wanted, Screen.getPrimary().getVisualBounds().getHeight() - 60);
        stage.setHeight(height + stage.getHeight() - stage.getScene().getHeight());
    }

    private void centerOnOwner() {
        stage.setX(Math.max(0, window.getStage().getX() + (window.getStage().getWidth() - stage.getWidth()) / 2));
        stage.setY(Math.max(0, window.getStage().getY() + (window.getStage().getHeight() - stage.getHeight()) / 2));
    }

    /** A message inside the dialog, for example when the server rejected the action. */
    void showNotice(String kind, String text) {
        if (!content.getChildren().contains(noticeSlot)) {
            content.getChildren().add(noticeSlot);
        }
        noticeSlot.getChildren().setAll(Ui.box(kind, text));
        fitHeight();
        Platform.runLater(() -> ((ScrollPane) content.getParent().getParent().getParent()).setVvalue(1));
    }

    void showIdleWarning(String text) {
        if (text == null) {
            idleSlot.getChildren().clear();
        } else if (idleSlot.getChildren().isEmpty()) {
            idleSlot.getChildren().setAll(Ui.box("warning", text));
        }
        fitHeight();
    }

    void setConfirm(String text, boolean enabled) {
        confirmButton.setText(text);
        confirmButton.setDisable(!enabled);
    }

    boolean isOpen() {
        return stage.isShowing();
    }

    void close() {
        stage.close();
    }
}
