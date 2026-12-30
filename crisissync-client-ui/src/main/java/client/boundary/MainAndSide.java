package client.boundary;

import javafx.application.Platform;
import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;

/** The main content with its details beside it. In a narrow window the details move below the main content. */
class MainAndSide extends Pane {

    private static final double GAP = 20;

    private final Region main;
    private final Region side;
    private final boolean fillHeight;
    private double sideWidth;
    private double minMainWidth;

    /** With fillHeight, the main content takes all the free height, as a table does. */
    MainAndSide(Region main, Region side, boolean fillHeight) {
        super(main, side);
        this.main = main;
        this.side = side;
        this.fillHeight = fillHeight;
        // The needed height depends on the width, so the page is measured again after a change
        widthProperty().addListener((o, old, width) -> Platform.runLater(this::requestLayout));
    }

    void setWidths(double newMinMainWidth, double newSideWidth) {
        minMainWidth = newMinMainWidth;
        sideWidth = newSideWidth;
        requestLayout();
    }

    private boolean isStacked(double width) {
        return width < minMainWidth + GAP + sideWidth;
    }

    /** After a click in the main content: when the details are below it, scrolls just enough to show them. */
    void revealSide() {
        if (!isStacked(getWidth())) {
            return;
        }
        Platform.runLater(() -> {
            Parent parent = getParent();
            while (parent != null && !(parent instanceof ScrollPane)) {
                parent = parent.getParent();
            }
            if (!(parent instanceof ScrollPane scroll)) {
                return;
            }
            Node page = scroll.getContent();
            double pageHeight = page.getLayoutBounds().getHeight();
            double visible = scroll.getViewportBounds().getHeight();
            double top = page.sceneToLocal(side.localToScene(0, 0)).getY();
            double hidden = pageHeight - visible;
            double now = scroll.getVvalue() * hidden;
            double wanted = Math.min(top, top + side.getHeight() - visible + GAP);
            if (hidden > 0 && wanted > now) {
                scroll.setVvalue(Math.min(1, wanted / hidden));
            }
        });
    }

    private double heightFor(double given, boolean smallest) {
        double width = getWidth() > 0 ? getWidth() : given > 0 ? given : computePrefWidth(-1);
        boolean stacked = isStacked(width);
        double mainWidth = stacked ? width : width - GAP - sideWidth;
        double mainHeight = smallest && fillHeight ? main.minHeight(mainWidth) : main.prefHeight(mainWidth);
        double sideHeight = side.prefHeight(stacked ? width : sideWidth);
        return stacked ? mainHeight + GAP + sideHeight : Math.max(mainHeight, sideHeight);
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
        return minMainWidth + GAP + sideWidth;
    }

    @Override
    protected double computeMinHeight(double width) {
        return heightFor(width, true);
    }

    @Override
    protected double computePrefHeight(double width) {
        return heightFor(width, false);
    }

    @Override
    protected void layoutChildren() {
        double width = getWidth();
        if (isStacked(width)) {
            double sideHeight = side.prefHeight(width);
            double mainHeight = fillHeight ? Math.max(main.minHeight(width), getHeight() - GAP - sideHeight)
                    : main.prefHeight(width);
            main.resizeRelocate(0, 0, width, mainHeight);
            side.resizeRelocate(0, mainHeight + GAP, width, sideHeight);
        } else {
            double mainWidth = width - GAP - sideWidth;
            main.resizeRelocate(0, 0, mainWidth, fillHeight ? getHeight() : main.prefHeight(mainWidth));
            side.resizeRelocate(mainWidth + GAP, 0, sideWidth, side.prefHeight(sideWidth));
        }
    }
}
