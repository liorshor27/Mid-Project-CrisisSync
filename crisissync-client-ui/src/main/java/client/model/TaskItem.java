package client.model;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** One task in the task tree of an event. */
public class TaskItem {

    private final int id;
    private final String name;
    private TaskStatus status;
    private final int estimatedMinutes;
    private final Set<Integer> prerequisites = new LinkedHashSet<>();
    private final List<Requirement> resourcePackage = new ArrayList<>();
    private LocalDateTime startedAt;
    private LocalDateTime endedAt;

    public TaskItem(int id, String name, TaskStatus status, int estimatedMinutes) {
        this.id = id;
        this.name = name;
        this.status = status;
        this.estimatedMinutes = estimatedMinutes;
    }

    /** Completed and cancelled tasks do not change any more. */
    public boolean isFinal() {
        return status == TaskStatus.COMPLETED || status == TaskStatus.CANCELLED;
    }

    public long getRunningMinutes() {
        if (startedAt == null) {
            return 0;
        }
        return Duration.between(startedAt, endedAt == null ? LocalDateTime.now() : endedAt).toMinutes();
    }

    public boolean isOverdue() {
        return status == TaskStatus.ACTIVE && getRunningMinutes() > estimatedMinutes;
    }

    /** Resources that were lost during the task and were not replaced or given up yet. */
    public List<Requirement> getMissing() {
        if (status != TaskStatus.ACTIVE) {
            return List.of();
        }
        return resourcePackage.stream().filter(r -> r.getResource() == null && !r.isWaived()).toList();
    }

    /** The first line of every package is its one Field Commander. */
    public ResourceItem getCommander() {
        return resourcePackage.getFirst().getResource();
    }

    public boolean uses(ResourceItem resource) {
        return resource != null && resourcePackage.stream().anyMatch(r -> r.getResource() == resource);
    }

    /** The reserved equipment items, without the people. */
    public List<ResourceItem> getEquipment() {
        return resourcePackage.stream().map(Requirement::getResource).filter(r -> r != null && !r.isCrew()).toList();
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public TaskStatus getStatus() {
        return status;
    }

    public void setStatus(TaskStatus status) {
        this.status = status;
    }

    public int getEstimatedMinutes() {
        return estimatedMinutes;
    }

    public Set<Integer> getPrerequisites() {
        return prerequisites;
    }

    public List<Requirement> getResourcePackage() {
        return resourcePackage;
    }

    public LocalDateTime getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(LocalDateTime startedAt) {
        this.startedAt = startedAt;
    }

    public LocalDateTime getEndedAt() {
        return endedAt;
    }

    public void setEndedAt(LocalDateTime endedAt) {
        this.endedAt = endedAt;
    }
}
