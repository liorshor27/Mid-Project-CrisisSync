package client.boundary;

import client.control.Alert;
import javafx.scene.Node;
import javafx.scene.input.KeyCode;

/** What the main window needs from the screen of each role. */
interface RoleScreen {

    Node getView();

    /** Redraws from the current data. Called after every change, also by other users. */
    void refresh();

    /** Alt and a letter. Returns true when the screen used it. */
    default boolean onShortcut(KeyCode key) {
        return false;
    }

    /** The button that a message offers for going to its task, or null when there is nothing to go to. */
    default Runnable goToTask(int taskId) {
        return null;
    }

    /** Called when an alert for this user arrives, before the screen is redrawn. */
    default void onAlert(Alert alert) {
    }
}
