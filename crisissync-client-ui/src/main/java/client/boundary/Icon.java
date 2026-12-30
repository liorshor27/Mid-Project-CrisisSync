package client.boundary;

import javafx.beans.binding.Bindings;
import javafx.beans.binding.DoubleBinding;
import javafx.scene.AccessibleRole;
import javafx.scene.Group;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.Labeled;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.SVGPath;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;
import javafx.scene.paint.Color;
import javafx.scene.transform.Scale;

import java.util.Map;

/**
 * A line icon that takes the colour and the size of the text around it, so it also grows with the text size.
 * An icon always stands beside a word, so screen readers skip it.
 */
public class Icon extends Label {

    private static final double BOX = 24;
    private static final double SIZE_IN_EM = 1.2;

    private static final Map<String, String> PATHS = Map.ofEntries(
            Map.entry("lock", "M5 11h14v9h-14z M8 11V8a4 4 0 0 1 8 0v3"),
            Map.entry("ready", "M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0z M10 8l6 4-6 4z"),
            Map.entry("active", "M3 12h4l3-8 4 16 3-8h4"),
            Map.entry("done", "M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0z M8 12.5l3 3 5.5-6.5"),
            Map.entry("cancelled", "M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0z M9 9l6 6M15 9l-6 6"),
            Map.entry("warning", "M12 3L2 20h20zM12 10v4M12 17v.1"),
            Map.entry("clock", "M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0z M12 7v5l3 3"),
            Map.entry("plus", "M12 5v14M5 12h14"),
            Map.entry("info", "M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0z M12 11v5M12 8v.1"),
            Map.entry("zoom", "M4 10.5a6.5 6.5 0 1 0 13 0a6.5 6.5 0 1 0 -13 0z M15.5 15.5L21 21"),
            Map.entry("up", "M12 19V5M6 11l6-6 6 6"),
            Map.entry("down", "M12 5v14M6 13l6 6 6-6"),
            Map.entry("more", "M6 9l6 6 6-6"),
            Map.entry("less", "M6 15l6-6 6 6"),
            Map.entry("pin", "M12 21s7-6.5 7-12a7 7 0 0 0-14 0c0 5.5 7 12 7 12z M9.5 9a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0 -5 0z"),
            Map.entry("calendar", "M4 5h16v15h-16z M4 10h16M8 3v4M16 3v4"),
            Map.entry("server", "M4 4h16v7h-16z M4 13h16v7h-16z M8 7.500v.1M8 16.500v.1"),
            Map.entry("user", "M8 8a4 4 0 1 0 8 0a4 4 0 1 0 -8 0z M4 21c0-5 3.5-7 8-7s8 2 8 7"),
            Map.entry("siren", "M6 17v-5a6 6 0 0 1 12 0v5M4 20h16M4 17h16M12 2v1.500M3.5 6l1.5 1M20.5 6L19 7"),
            Map.entry("tree", "M3 9h6v6h-6z M15 3h6v6h-6z M15 15h6v6h-6z M9 12h3M15 6h-3v12h3"),
            Map.entry("box", "M12 3l8 4.500v9L12 21l-8-4.500v-9zM4 7.500l8 4.5 8-4.500M12 12v9"),
            Map.entry("receipt", "M5 3h14v18l-3-2-2 2-2-2-2 2-2-2-3 2zM9 8h6M9 12h6"),
            Map.entry("building", "M5 21V4h9v17M14 10h5v11M3 21h18M8 8h3M8 12h3M8 16h3"),
            Map.entry("fire", "M12 3c1 4 6 6 6 11a6 6 0 0 1-12 0c0-2.5 1.5-4 2.5-5 .5 2 1.5 2.5 2 2.500C11 9 10.5 6 12 3z"),
            Map.entry("car", "M4 16v-4l2.5-5h11L20 12v4zM4 12h16 M5.7 17.5a1.8 1.8 0 1 0 3.6 0a1.8 1.8 0 1 0 -3.6 0z M14.7 17.5a1.8 1.8 0 1 0 3.6 0a1.8 1.8 0 1 0 -3.6 0z"),
            Map.entry("flask", "M9 3h6M10 3v6l-5 9c-.7 1.5 0 3 2 3h10c2 0 2.7-1.5 2-3l-5-9V3M7.5 15h9"),
            Map.entry("storm", "M7 15a4 4 0 0 1 .5-8 5 5 0 0 1 9.5 1 3.5 3.5 0 0 1 0 7M13 11l-3 5h4l-3 5"),
            Map.entry("flag", "M6 21V4M6 4h12l-3 4 3 4H6"),
            Map.entry("medic", "M4 4h16v16h-16z M12 8v8M8 12h8"),
            Map.entry("wrench", "M20 7a5 5 0 0 1-7 5l-6.5 7.500a2 2 0 0 1-3-3L11 10a5 5 0 0 1 6-6l-3 3 .5 2.500L17 10z"),
            Map.entry("ring", "M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0z M8.5 12a3.5 3.5 0 1 0 7 0a3.5 3.5 0 1 0 -7 0z M5.6 5.600l4 4M14.4 14.400l4 4M18.4 5.600l-4 4M9.6 14.400l-4 4"),
            Map.entry("ambulance", "M2 17V6h12v11M14 10h4l4 4v3H2M8 8.500v5M5.5 11h5 M5 18a2 2 0 1 0 4 0a2 2 0 1 0 -4 0z M15 18a2 2 0 1 0 4 0a2 2 0 1 0 -4 0z"),
            Map.entry("firetruck", "M2 17v-6h13v6M15 8h4l3 5v4H2M2 7l12-3M5 6.200V8M9 5.300V8 M5 18a2 2 0 1 0 4 0a2 2 0 1 0 -4 0z M15 18a2 2 0 1 0 4 0a2 2 0 1 0 -4 0z"),
            Map.entry("bulldozer", "M8 14V6h6l2 8M5 14h13M18 11h1v5l3 2 M3 14h14v6h-14z"),
            Map.entry("tent", "M12 4L3 20h18zM12 4V2M12 11l-4 9M12 11l4 9"),
            Map.entry("bolt", "M13 2L5 13h6l-1 9 9-12h-6z"),
            Map.entry("chart", "M4 4v16h16M8 16v-4M12 16V8M16 16v-6"),
            Map.entry("history", "M4 12a8 8 0 1 0 2.5-5.800L4 8.5M4 4v4.5h4.5M12 8v4l3 2"),
            Map.entry("users", "M5.5 8a3.5 3.5 0 1 0 7 0a3.5 3.5 0 1 0 -7 0z M2.5 20c0-4 3-6 6.500-6s6.5 2 6.5 6M16 5a3.500 3.500 0 0 1 0 6.500M18 14.500c2 .8 3.500 2.500 3.500 5.500"),
            Map.entry("load", "M12 15V4M8 8l4-4 4 4M4 15v5h16v-5"),
            Map.entry("back", "M19 12H5M11 6l-6 6 6 6"),
            Map.entry("undo", "M9 7L4 12l5 5M4 12h10a6 6 0 0 1 6 6"));

    public Icon(String name) {
        SVGPath path = new SVGPath();
        path.setContent(PATHS.get(name));
        path.setFill(null);
        path.setStrokeWidth(2);
        path.setStrokeLineCap(StrokeLineCap.ROUND);
        path.setStrokeLineJoin(StrokeLineJoin.ROUND);
        path.strokeProperty().bind(textFillProperty());

        // The invisible square gives all icons the same size
        Group drawing = new Group(new Rectangle(BOX, BOX, Color.TRANSPARENT), path);
        DoubleBinding scale = Bindings.createDoubleBinding(() -> getFont().getSize() * SIZE_IN_EM / BOX, fontProperty());
        Scale transform = new Scale();
        transform.xProperty().bind(scale);
        transform.yProperty().bind(scale);
        drawing.getTransforms().add(transform);

        setGraphic(new Group(drawing));
        setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        setMinSize(USE_PREF_SIZE, USE_PREF_SIZE);
        getStyleClass().add("icon");
        setAccessibleRole(AccessibleRole.NODE);
        setMouseTransparent(true);
    }

    /** Puts an icon inside a button or a label, in the same colour as its text. */
    static void addTo(Labeled owner, String name) {
        Icon icon = new Icon(name);
        icon.textFillProperty().bind(owner.textFillProperty());
        icon.fontProperty().bind(owner.fontProperty());
        owner.setGraphic(icon);
        owner.setGraphicTextGap(7);
    }
}
