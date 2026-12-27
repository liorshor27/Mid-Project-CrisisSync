package client.boundary;

import client.model.EventItem;
import client.model.Requirement;
import client.model.TaskItem;
import client.model.TaskStatus;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;

/** The Field Commander sees only events with their own tasks, and reports completion and faults. */
public class FieldCommanderScreen extends EventStatusScreen {

    FieldCommanderScreen(ClientWindow window) {
        super(window);
        for (EventItem event : service.getOpenEvents(user)) {
            for (TaskItem task : event.getTasks()) {
                if (isOwnTask(task) && task.getStatus() == TaskStatus.ACTIVE) {
                    select(event.getId(), task.getId());
                }
            }
        }
    }

    @Override
    boolean isOwnTask(TaskItem task) {
        return task.getCommander() != null && task.getCommander() == user.getTeamMember();
    }

    @Override
    String listTitle(int count) {
        return "My events (" + count + ")";
    }

    @Override
    Node emptyView() {
        return new VBox(8, Ui.label("You have no tasks right now", "h1"), Ui.label("When a dispatcher reserves you as the "
                + "commander of a task, its event appears here by itself."));
    }

    @Override
    List<Node> listActions() {
        return List.of();
    }

    @Override
    List<Node> eventHints(EventItem event) {
        return List.of();
    }

    @Override
    List<Node> eventActions(EventItem event) {
        return List.of();
    }

    @Override
    List<Node> taskActions(EventItem event, TaskItem task) {
        if (!isOwnTask(task)) {
            return List.of(Ui.box("info", "For viewing only. You can report on the tasks you command."));
        }
        if (task.getStatus() != TaskStatus.ACTIVE) {
            return List.of();
        }
        List<Node> actions = new ArrayList<>();
        Button complete = Ui.fullWidth(Ui.button("report-completion", "Report completion…", null,
                this::onReportCompletionClicked, "primary", "large"));
        complete.setDisable(!window.canAct() || !task.getMissing().isEmpty());
        actions.add(complete);
        if (!task.getMissing().isEmpty()) {
            actions.add(Ui.box("warning", "Task is missing a required resource. The dispatcher has been alerted and will assign "
                    + "a replacement or confirm that it is no longer needed."));
        }
        Button fault = Ui.fullWidth(Ui.button("report-fault", "Report equipment fault…", "warning",
                this::onReportMalfunctionClicked, "large"));
        fault.setDisable(!window.canAct() || task.getEquipment().isEmpty());
        actions.add(fault);
        if (task.getEquipment().isEmpty()) {
            actions.add(Ui.label("This task has no equipment to report on.", "secondary", "small"));
        }
        return actions;
    }

    @Override
    String missingExplanation(Requirement missing) {
        return "The task can't be completed until the dispatcher decides.";
    }

    @Override
    List<Node> missingResourceActions(EventItem event, TaskItem task, Requirement missing) {
        return List.of();
    }

    @Override
    List<Node> taskFooter(TaskItem task) {
        return List.of();
    }

    public void onReportCompletionClicked() {
        EventItem event = getSelectedEvent();
        TaskItem task = getSelectedTask();
        long resources = task.getResourcePackage().stream().filter(r -> r.getResource() != null).count();
        List<String> next = event.getTasks().stream().filter(t -> t.getStatus() == TaskStatus.BLOCKED
                        && event.getOpenPrerequisites(t).equals(List.of(task))).map(t -> Ui.quote(t.getName())).toList();
        AppDialog dialog = new AppDialog(window, "done", "Report " + Ui.quote(task.getName()) + " as completed?",
                "Report completion", "primary", "Not yet");
        dialog.add(Ui.rich("**" + resources + " resources will be released**, including you."
                + (next.isEmpty() ? "" : " " + String.join(", ", next) + " will become ready to start.") + " This can't be undone."))
                .onConfirm(() -> window.run(service.reportCompletion(user, task.getId()), result -> {
                    dialog.close();
                    window.showResult(result);
                })).show();
    }

    public void onReportMalfunctionClicked() {
        MalfunctionDialog.show(window, getSelectedTask());
    }
}
