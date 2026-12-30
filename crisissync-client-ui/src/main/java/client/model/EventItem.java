package client.model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** An emergency event with its task tree and its timeline. */
public class EventItem {

    private final int id;
    private final String name;
    private final EventType type;
    private final String city;
    private final String address;
    private final LocalDateTime openedAt;
    private EventStatus status = EventStatus.OPEN;
    private LocalDateTime endedAt;
    private String transaction;
    private final List<TaskItem> tasks = new ArrayList<>();
    private final List<LogEntry> timeline = new ArrayList<>();

    public EventItem(int id, String name, EventType type, String city, String address, LocalDateTime openedAt) {
        this.id = id;
        this.name = name;
        this.type = type;
        this.city = city;
        this.address = address;
        this.openedAt = openedAt;
    }

    public TaskItem findTask(int taskId) {
        return tasks.stream().filter(t -> t.getId() == taskId).findFirst().orElse(null);
    }

    public long count(TaskStatus wanted) {
        return tasks.stream().filter(t -> t.getStatus() == wanted).count();
    }

    public long countOpenTasks() {
        return tasks.stream().filter(t -> !t.isFinal()).count();
    }

    /** An event can be closed when it has tasks and all of them are completed or cancelled. */
    public boolean canClose() {
        return !tasks.isEmpty() && countOpenTasks() == 0;
    }

    /** Prerequisites that are not completed yet, so they still block the task. */
    public List<TaskItem> getOpenPrerequisites(TaskItem task) {
        return tasks.stream().filter(t -> task.getPrerequisites().contains(t.getId())
                && t.getStatus() != TaskStatus.COMPLETED).toList();
    }

    /** Every task that depends on the given task, directly or through other tasks. */
    public List<TaskItem> getDependents(TaskItem task) {
        Set<Integer> found = new HashSet<>();
        collectDependents(task.getId(), found);
        return tasks.stream().filter(t -> found.contains(t.getId())).toList();
    }

    private void collectDependents(int taskId, Set<Integer> found) {
        for (TaskItem t : tasks) {
            if (t.getPrerequisites().contains(taskId) && found.add(t.getId())) {
                collectDependents(t.getId(), found);
            }
        }
    }

    public boolean isCommandedBy(ResourceItem person) {
        return person != null && tasks.stream().anyMatch(t -> t.getCommander() == person);
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public EventType getType() {
        return type;
    }

    public String getCity() {
        return city;
    }

    public String getAddress() {
        return address;
    }

    public LocalDateTime getOpenedAt() {
        return openedAt;
    }

    public EventStatus getStatus() {
        return status;
    }

    public void setStatus(EventStatus status) {
        this.status = status;
    }

    public LocalDateTime getEndedAt() {
        return endedAt;
    }

    public void setEndedAt(LocalDateTime endedAt) {
        this.endedAt = endedAt;
    }

    public String getTransaction() {
        return transaction;
    }

    public void setTransaction(String transaction) {
        this.transaction = transaction;
    }

    public List<TaskItem> getTasks() {
        return tasks;
    }

    public List<LogEntry> getTimeline() {
        return timeline;
    }
}
