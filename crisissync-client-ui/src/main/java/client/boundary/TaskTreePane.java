package client.boundary;

import client.model.EventItem;
import client.model.TaskItem;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.CubicCurve;
import javafx.scene.shape.Polygon;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * The task tree, from left to right: every task stands to the right of the tasks it depends on,
 * and an arrow leads from each prerequisite to the task that waits for it.
 */
class TaskTreePane extends StackPane {

    private static final double GAP = 26;
    private static final double ARROW = 8;

    /** An arrow between two tasks. */
    private record Edge(Node from, Node to, CubicCurve line, Polygon head) {
    }

    private final HBox columns = new HBox(GAP);
    private final List<Edge> edges = new ArrayList<>();
    private final Map<Integer, Integer> levels = new HashMap<>();

    TaskTreePane(EventItem event, int selectedTaskId, double textScale, Function<TaskItem, Node> cardFactory) {
        Map<Integer, Node> nodes = new HashMap<>();
        for (TaskItem task : event.getTasks()) {
            int level = levelOf(task, event);
            while (columns.getChildren().size() <= level) {
                VBox column = new VBox(14);
                column.setAlignment(Pos.CENTER);
                column.setMinWidth(150 * textScale);
                column.setPrefWidth(150 * textScale);
                column.setMaxWidth(250 * textScale);
                HBox.setHgrow(column, Priority.ALWAYS);
                columns.getChildren().add(column);
            }
            Node card = cardFactory.apply(task);
            nodes.put(task.getId(), card);
            ((VBox) columns.getChildren().get(level)).getChildren().add(card);
        }

        Pane lines = new Pane();
        lines.setManaged(false);
        lines.setMouseTransparent(true);
        for (TaskItem task : event.getTasks()) {
            for (int prerequisite : task.getPrerequisites()) {
                boolean selected = task.getId() == selectedTaskId || prerequisite == selectedTaskId;
                CubicCurve line = Ui.styled(new CubicCurve(), "edge");
                Polygon head = Ui.styled(new Polygon(0, 0, -ARROW * 1.2, -ARROW * 0.6, -ARROW * 1.2, ARROW * 0.6), "edge-head");
                if (selected) {
                    line.getStyleClass().add("selected");
                    head.getStyleClass().add("selected");
                }
                edges.add(new Edge(nodes.get(prerequisite), nodes.get(task.getId()), line, head));
                lines.getChildren().addAll(line, head);
            }
        }
        setAlignment(Pos.TOP_LEFT);
        setMinHeight(USE_PREF_SIZE);
        getChildren().addAll(lines, columns);
    }

    /** 0 for a task without prerequisites, otherwise one more than its furthest prerequisite. */
    private int levelOf(TaskItem task, EventItem event) {
        Integer known = levels.get(task.getId());
        if (known != null) {
            return known;
        }
        int level = 0;
        for (int prerequisite : task.getPrerequisites()) {
            level = Math.max(level, 1 + levelOf(event.findTask(prerequisite), event));
        }
        levels.put(task.getId(), level);
        return level;
    }

    @Override
    protected void layoutChildren() {
        super.layoutChildren();
        columns.layout(); // the arrows need the final places of the cards
        for (Edge edge : edges) {
            double startX = xOf(edge.from()) + edge.from().getLayoutBounds().getWidth();
            double startY = yOf(edge.from()) + edge.from().getLayoutBounds().getHeight() / 2;
            double endX = xOf(edge.to()) - 1;
            double endY = yOf(edge.to()) + edge.to().getLayoutBounds().getHeight() / 2;
            double middle = (startX + endX) / 2;
            CubicCurve line = edge.line();
            line.setStartX(startX);
            line.setStartY(startY);
            line.setControlX1(middle);
            line.setControlY1(startY);
            line.setControlX2(middle);
            line.setControlY2(endY);
            line.setEndX(endX - ARROW);
            line.setEndY(endY);
            edge.head().setLayoutX(endX);
            edge.head().setLayoutY(endY);
        }
    }

    private double xOf(Node card) {
        return columns.getLayoutX() + card.getParent().getLayoutX() + card.getLayoutX();
    }

    private double yOf(Node card) {
        return columns.getLayoutY() + card.getParent().getLayoutY() + card.getLayoutY();
    }
}
