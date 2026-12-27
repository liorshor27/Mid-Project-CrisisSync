package client.boundary;

import javafx.scene.Node;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/** The System Administrator screen: four areas that are always visible as tabs. */
public class AdminScreen implements RoleScreen {

    private final ClientWindow window;
    private final BorderPane view = new BorderPane();
    private final FlowPane tabs = Ui.styled(new FlowPane(4, 0), "tabs");
    private final ToggleGroup group = new ToggleGroup();
    private final StackPane content = new StackPane();
    private AdminPage page;

    /** One of the four areas. */
    interface AdminPage {
        Node getView();

        void refresh();

        /** True when the page has a table that takes the free height of the window. */
        boolean fillsWindow();
    }

    AdminScreen(ClientWindow window) {
        this.window = window;
        ReportScreen reports = new ReportScreen(window);
        addTab("tab-reports", "Reports", "chart", reports);
        addTab("tab-history", "Event history", "history", new EventHistoryPage(window, this));
        addTab("tab-users", "User accounts", "users", new UserAccountsPage(window));
        addTab("tab-load", "Load data", "load", new DataLoadPage(window));
        view.setTop(tabs);
        view.setCenter(content);
        ((ToggleButton) tabs.getChildren().getFirst()).setSelected(true);
        open(reports);
    }

    private void addTab(String id, String text, String icon, AdminPage target) {
        ToggleButton tab = new ToggleButton(text);
        tab.setId(id);
        Icon.addTo(tab, icon);
        tab.setToggleGroup(group);
        tab.setOnAction(e -> {
            tab.setSelected(true); // pressing the current tab again does not close it
            if (target instanceof EventHistoryPage history) {
                history.showList();
            }
            window.clearMessage();
            open(target);
        });
        tabs.getChildren().add(tab);
    }

    /** Shows a page, and also shows the same page again when its layout changed. */
    void open(AdminPage target) {
        page = target;
        page.refresh();
        VBox box = new VBox(page.getView());
        VBox.setVgrow(page.getView(), javafx.scene.layout.Priority.ALWAYS);
        box.setMaxWidth(1500 * window.getTextScale());
        box.setStyle("-fx-padding: 1.3em;");
        ScrollPane scroll = Ui.scroll(new StackPane(box));
        scroll.setId("admin-scroll");
        scroll.setFitToHeight(page.fillsWindow());
        content.getChildren().setAll(scroll);
        content.applyCss(); // so the page can receive the keyboard focus right away
        content.layout();
    }

    @Override
    public Node getView() {
        return view;
    }

    @Override
    public void refresh() {
        page.refresh();
    }
}
