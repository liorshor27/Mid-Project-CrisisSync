package client.boundary;

import client.model.AssignedTask;
import client.model.Requirement;
import client.model.ResourceItem;
import client.model.ResourceStatus;
import client.model.TaskItem;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/** One page without menus: my status, and my task. The buttons are large, because they are used in the field. */
public class CrewMemberScreen implements RoleScreen {

    private final ClientWindow window;
    private final StackPane view = new StackPane();
    private final ResourceItem me;

    CrewMemberScreen(ClientWindow window) {
        this.window = window;
        this.me = window.getUser().getTeamMember();
    }

    @Override
    public Node getView() {
        return view;
    }

    @Override
    public void refresh() {
        AssignedTask assigned = window.getService().getAssignedTask(me);
        VBox status = buildStatus(assigned);
        VBox task = buildTask(assigned);
        WrapRow cards = new WrapRow(400 * window.getTextScale(), 20, status, task);
        VBox page = new VBox(18, Ui.label("Hello, " + window.getUser().getFullName(), "h1"), cards);
        page.setMaxWidth(1040 * window.getTextScale());
        page.setStyle("-fx-padding: 1.6em 1.3em;");
        ScrollPane scroll = Ui.scroll(new StackPane(page));
        scroll.setId("crew-scroll");
        ClientWindow.replaceContent(view, scroll);
    }

    private VBox buildStatus(AssignedTask assigned) {
        VBox card = Ui.card(Ui.heading("h2", "user", "My status"));
        if (me.getShiftStart() == null) {
            card.getChildren().addAll(Ui.styled(Ui.iconLabel("clock", "Shift not started"), "big", "status-problem"),
                    Ui.label("You can be assigned to tasks only after you report that you are ready."),
                    action("shift-available", "Start shift, I'm available", () -> onStartShiftClicked(true), "primary"),
                    action("shift-unavailable", "Start shift, not available yet", () -> onStartShiftClicked(false)));
        } else {
            card.getChildren().add(Ui.styled(Ui.status(me), "big"));
            boolean unavailable = me.getStatus() == ResourceStatus.UNAVAILABLE;
            if (unavailable && me.getReason() != null) {
                card.getChildren().add(Ui.label("Marked by logistics: " + me.getReason()));
            }
            card.getChildren().add(Ui.iconLabel("clock", "Shift started " + Ui.dateTime(me.getShiftStart()), "secondary"));
            card.getChildren().add(unavailable
                    ? action("available", "I'm available", () -> onSetReadinessClicked(true, assigned), "primary")
                    : action("unavailable", assigned == null ? "I'm not available" : "I'm not available…",
                            () -> onSetReadinessClicked(false, assigned)));
        }
        card.getChildren().add(Ui.iconLabel(me.getKind().getIcon(), me.getKind().getLabel() + ", based in " + me.getStation(),
                "secondary", "small"));
        return card;
    }

    private Button action(String id, String text, Runnable run, String... styles) {
        Button button = Ui.fullWidth(Ui.button(id, text, null, run, styles));
        button.getStyleClass().add("large");
        button.setDisable(!window.canAct());
        return button;
    }

    private VBox buildTask(AssignedTask assigned) {
        VBox card = Ui.card(Ui.heading("h2", "tree", "My task"));
        if (assigned == null) {
            card.getChildren().addAll(Ui.label("No task right now", "big"), Ui.label(me.isAvailable()
                    ? "You are ready. When a dispatcher assigns you to a task, it appears here by itself."
                    : "Report that you are available so a dispatcher can assign you."));
            return card;
        }
        TaskItem task = assigned.task();
        card.getChildren().addAll(Ui.label(task.getName(), "big"),
                Ui.iconLabel(assigned.event().getType().getIcon(), assigned.event().getName() + ", "
                        + assigned.event().getType().getLabel().toLowerCase()),
                Ui.iconLabel("pin", assigned.event().getAddress() + ", " + assigned.event().getCity()),
                Ui.iconLabel("clock", "Running " + Ui.duration(task.getRunningMinutes()) + ", estimated "
                        + Ui.duration(task.getEstimatedMinutes())));
        if (task.isOverdue()) {
            card.getChildren().add(Ui.tag("clock", Ui.duration(task.getRunningMinutes() - task.getEstimatedMinutes())
                    + " over the estimate"));
        }
        card.getChildren().addAll(buildList("Team", task, true), buildList("Equipment", task, false));

        Button fault = action("report-fault", "Report equipment fault…", () -> MalfunctionDialog.show(window, task), "danger");
        Icon.addTo(fault, "warning");
        fault.setDisable(!window.canAct() || task.getEquipment().isEmpty());
        card.getChildren().add(fault);
        if (task.getEquipment().isEmpty()) {
            card.getChildren().add(Ui.label("No equipment is assigned to this task right now.", "muted", "small"));
        }
        return card;
    }

    private VBox buildList(String title, TaskItem task, boolean crew) {
        VBox list = new VBox(Ui.label(title, "strong"));
        for (Requirement need : task.getResourcePackage()) {
            if (need.getKind().isCrew() != crew || need.isWaived()) {
                continue;
            }
            ResourceItem resource = need.getResource();
            String name = crew || resource == null ? need.getKind().getLabel() : resource.getName();
            String value = resource == null ? "Waiting for replacement" : !crew ? "In use" : resource == me ? "You" : resource.getName();
            HBox line = Ui.row(8, Ui.iconLabel(need.getKind().getIcon(), name), Ui.spacer(), Ui.label(value));
            list.getChildren().add(Ui.styled(line, "line-item"));
        }
        if (list.getChildren().size() == 1) {
            list.getChildren().add(Ui.label("No equipment in this task.", "secondary"));
        }
        return list;
    }

    public void onStartShiftClicked(boolean available) {
        window.run(window.getService().startShift(window.getUser(), available));
    }

    public void onSetReadinessClicked(boolean available, AssignedTask assigned) {
        if (available || assigned == null) {
            window.run(window.getService().reportReadiness(window.getUser(), available));
            return;
        }
        AppDialog dialog = new AppDialog(window, "warning", "Leave your task?", "I'm not available", "danger-solid", "Stay on the task");
        dialog.add(Ui.label("You will be released from " + Ui.quote(assigned.task().getName())
                + " right away, and the dispatcher will be alerted to assign a replacement.")).onConfirm(() ->
                window.run(window.getService().reportReadiness(window.getUser(), false), result -> {
                    dialog.close();
                    window.showResult(result);
                })).show();
    }
}
