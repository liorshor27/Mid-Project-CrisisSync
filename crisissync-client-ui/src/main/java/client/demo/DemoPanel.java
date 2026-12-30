package client.demo;

import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/**
 * A small separate window for the demonstration. It opens more client windows on the same data, and sets up
 * situations that are hard to create by hand. It is not part of the system.
 */
public class DemoPanel {

    private final Stage stage = new Stage();
    private final VBox root = new VBox(8);
    private final Label state = new Label("Every window can sign in with another role. A change in one appears in all.");

    public DemoPanel(DemoService service, Runnable openWindow) {
        root.getStyleClass().add("demo-panel");
        state.setWrapText(true);
        state.setMinHeight(66);
        state.setAlignment(Pos.TOP_LEFT);
        root.getChildren().add(state);
        add("Open another client window", "A new client window was opened.", openWindow);
        add("Next reservation: someone else takes a resource",
                "Now press “Reserve package” and confirm.", service::simulateResourceTaken);
        add("Next automatic allocation: one conflict",
                "Now press “Allocate automatically”.", () -> service.simulateAllocationConflicts(1));
        add("Next automatic allocation: three conflicts",
                "Now press “Allocate automatically”.", () -> service.simulateAllocationConflicts(3));
        add("Next event closing: settlement is rejected",
                "Now close an event whose tasks have all ended.", service::simulateSettlementRejection);
        add("Next equipment update: a dispatcher reserves the item",
                "Now mark an available item as faulty, or move it.", service::simulateReservationDuringUpdate);
        add("Disconnect from the server for 6 seconds",
                "All windows are disconnected for 6 seconds.", () -> service.simulateDisconnection(6));
    }

    private void add(String text, String nextStep, Runnable action) {
        Button button = new Button(text);
        button.setMaxWidth(Double.MAX_VALUE);
        button.setOnAction(e -> {
            action.run();
            state.setText(nextStep);
        });
        root.getChildren().add(button);
    }

    public void show() {
        Scene scene = new Scene(root, 500, 430);
        scene.getStylesheets().add(DemoPanel.class.getResource("/client/crisissync.css").toExternalForm());
        stage.setTitle("Demo controls - not part of the system");
        stage.setScene(scene);
        stage.setX(20);
        stage.setY(20);
        stage.show();
        stage.toBack();
    }
}
