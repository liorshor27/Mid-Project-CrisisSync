package client.boundary;

import client.model.EventStatus;
import client.model.ResourceItem;
import client.model.ResourceStatus;
import client.model.TaskStatus;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Small building blocks that all the screens share, so the same thing always looks the same. */
final class Ui {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.ENGLISH);

    private Ui() {
    }

    // ----- text -----

    static Label label(String text, String... styles) {
        Label label = new Label(text);
        label.setWrapText(true);
        label.setMinHeight(Region.USE_PREF_SIZE); // never cut a wrapped text
        label.getStyleClass().addAll(styles);
        return label;
    }

    static Label iconLabel(String icon, String text, String... styles) {
        Label label = label(text, styles);
        Icon.addTo(label, icon);
        return label;
    }

    /** A heading with an icon in a quieter colour. level is h1, h2 or h3. */
    static HBox heading(String level, String icon, String text) {
        Label title = label(text, level);
        HBox row = row(8, title);
        row.getStyleClass().add("heading");
        if (icon != null) {
            Icon image = new Icon(icon);
            if (level.equals("h1")) {
                image.getStyleClass().add("big-icon");
            }
            row.getChildren().addFirst(image);
        }
        return row;
    }

    /** Text in which **double stars** mark bold words. */
    static TextFlow rich(String text) {
        TextFlow flow = new TextFlow();
        flow.getStyleClass().add("rich");
        String[] parts = text.split("\\*\\*", -1);
        for (int i = 0; i < parts.length; i++) {
            if (!parts[i].isEmpty()) {
                Text part = new Text(parts[i]);
                if (i % 2 == 1) {
                    part.getStyleClass().add("strong");
                }
                flow.getChildren().add(part);
            }
        }
        flow.setMinHeight(Region.USE_PREF_SIZE);
        return flow;
    }

    static String plain(String richText) {
        return richText.replace("**", "");
    }

    /** A coloured box with an icon and words. kind is ok, error, info or warning. */
    static HBox box(String kind, String text) {
        TextFlow flow = rich(text);
        HBox.setHgrow(flow, Priority.ALWAYS);
        HBox box = new HBox(10, new Icon(iconOf(kind)), flow);
        box.getStyleClass().addAll("box", kind);
        box.setMinHeight(Region.USE_PREF_SIZE);
        return box;
    }

    static String iconOf(String messageKind) {
        return switch (messageKind) {
            case "ok" -> "done";
            case "info" -> "info";
            default -> "warning";
        };
    }

    // ----- buttons -----

    static Button button(String id, String text, String icon, Runnable action, String... styles) {
        Button button = new Button(text);
        button.setId(id);
        button.getStyleClass().addAll(styles);
        button.setMinWidth(Region.USE_PREF_SIZE);
        button.setOnAction(e -> action.run());
        if (icon != null) {
            Icon.addTo(button, icon);
        }
        return button;
    }

    /** Shows the keyboard shortcut on the button itself. */
    static Button withShortcut(Button button, String keys) {
        Label shortcut = new Label(keys);
        shortcut.getStyleClass().add("shortcut");
        shortcut.textFillProperty().bind(button.textFillProperty());
        Node icon = button.getGraphic();
        Label text = new Label(button.getText());
        text.textFillProperty().bind(button.textFillProperty());
        text.fontProperty().bind(button.fontProperty());
        HBox content = row(8, text, shortcut);
        if (icon != null) {
            content.getChildren().addFirst(icon);
        }
        content.setAlignment(Pos.CENTER);
        button.setAccessibleText(button.getText() + ", " + keys);
        button.setText(null);
        button.setGraphic(content);
        return button;
    }

    static <T extends Region> T fullWidth(T region) {
        region.setMaxWidth(Double.MAX_VALUE);
        return region;
    }

    // ----- layout -----

    static HBox row(double gap, Node... children) {
        HBox row = new HBox(gap, children);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    static VBox column(double gap, Node... children) {
        return new VBox(gap, children);
    }

    static VBox card(Node... children) {
        VBox card = new VBox(12, children);
        card.getStyleClass().add("card");
        card.setMinHeight(Region.USE_PREF_SIZE);
        return card;
    }

    static Region spacer() {
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        return spacer;
    }

    static <T extends Node> T grow(T node) {
        HBox.setHgrow(node, Priority.ALWAYS);
        VBox.setVgrow(node, Priority.ALWAYS);
        return node;
    }

    static <T extends Node> T styled(T node, String... styles) {
        node.getStyleClass().addAll(styles);
        return node;
    }

    /** Scrolls up and down only; the content is as wide as the window. */
    static ScrollPane scroll(Node content) {
        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setFocusTraversable(false);
        return scroll;
    }

    /** A name on the left and its value on the right. */
    static HBox pair(String name, String value) {
        Label right = label(value);
        right.setMinWidth(Region.USE_PREF_SIZE);
        return row(12, label(name, "secondary"), spacer(), right);
    }

    // ----- statuses: always an icon, a word and a colour together -----

    static Label status(TaskStatus status) {
        return iconLabel(status.getIcon(), status.getLabel(), "strong", styleOf(status));
    }

    static String styleOf(TaskStatus status) {
        return switch (status) {
            case READY -> "status-ready";
            case ACTIVE -> "status-active";
            case COMPLETED -> "status-completed";
            case BLOCKED, CANCELLED -> "status-blocked";
        };
    }

    static Label status(ResourceItem item) {
        return status(item.getStatus());
    }

    static Label status(ResourceStatus status) {
        return iconLabel(status.getIcon(), status.getLabel(), "strong", switch (status) {
            case AVAILABLE -> "status-completed";
            case RESERVED -> "status-reserved";
            case UNAVAILABLE, OUT_OF_SERVICE -> "status-problem";
        });
    }

    static Label status(EventStatus status) {
        return iconLabel(status.getIcon(), status.getLabel(), "strong", switch (status) {
            case OPEN -> "status-active";
            case CLOSED -> "status-completed";
            case CANCELLED -> "status-blocked";
        });
    }

    /** A red tag for something that needs attention. */
    static Label tag(String icon, String text) {
        Label tag = iconLabel(icon, text, "tag", "small");
        tag.setMaxWidth(Region.USE_PREF_SIZE);
        return tag;
    }

    // ----- times -----

    static String duration(long minutes) {
        long m = Math.max(0, minutes);
        return m < 60 ? m + " min" : m / 60 + " h " + String.format("%02d", m % 60) + " min";
    }

    static String dateTime(LocalDateTime time) {
        return time.format(DATE_TIME);
    }

    static String quote(String name) {
        return "“" + name + "”";
    }
}
