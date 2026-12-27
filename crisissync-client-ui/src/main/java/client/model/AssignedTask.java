package client.model;

/** A task together with the event it belongs to. */
public record AssignedTask(EventItem event, TaskItem task) {
}
