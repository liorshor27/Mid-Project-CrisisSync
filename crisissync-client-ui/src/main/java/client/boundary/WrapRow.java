package client.boundary;

import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.layout.Pane;

import java.util.List;

/** Equal columns, side by side. When the width is not enough for all of them, the rest move to the next row. */
class WrapRow extends Pane {

    private final double minColumnWidth;
    private final double gap;

    WrapRow(double minColumnWidth, double gap, Node... children) {
        super(children);
        this.minColumnWidth = minColumnWidth;
        this.gap = gap;
        setMinHeight(USE_PREF_SIZE);
    }

    private int columnsIn(double width) {
        int fit = (int) ((width + gap) / (minColumnWidth + gap));
        return Math.clamp(fit, 1, Math.max(1, getManagedChildren().size()));
    }

    /** Places the children, or only measures them. Returns the height of all the rows. */
    private double arrange(double width, boolean place) {
        List<Node> nodes = getManagedChildren();
        int columns = columnsIn(width);
        double columnWidth = (width - gap * (columns - 1)) / columns;
        double y = 0;
        for (int start = 0; start < nodes.size(); start += columns) {
            List<Node> row = nodes.subList(start, Math.min(start + columns, nodes.size()));
            double height = row.stream().mapToDouble(n -> n.prefHeight(columnWidth)).max().orElse(0);
            if (place) {
                for (int i = 0; i < row.size(); i++) {
                    row.get(i).resizeRelocate(snapPositionX(i * (columnWidth + gap)), snapPositionY(y),
                            snapSizeX(columnWidth), snapSizeY(row.get(i).prefHeight(columnWidth)));
                }
            }
            y += height + gap;
        }
        return Math.max(0, y - gap);
    }

    @Override
    public Orientation getContentBias() {
        return Orientation.HORIZONTAL;
    }

    @Override
    protected double computeMinWidth(double height) {
        return 0;
    }

    @Override
    protected double computePrefWidth(double height) {
        int count = getManagedChildren().size();
        return count * minColumnWidth + gap * Math.max(0, count - 1);
    }

    @Override
    protected double computePrefHeight(double width) {
        return arrange(width > 0 ? width : getWidth() > 0 ? getWidth() : computePrefWidth(-1), false);
    }

    @Override
    protected void layoutChildren() {
        arrange(getWidth(), true);
    }
}
