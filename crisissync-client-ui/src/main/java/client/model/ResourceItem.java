package client.model;

import java.time.LocalDateTime;

/** A person or an equipment item in the resource pool. */
public class ResourceItem {

    private final int id;
    private final ResourceKind kind;
    private final String name;
    private String station;
    private ResourceStatus status = ResourceStatus.AVAILABLE;
    private String reason;
    private LocalDateTime shiftStart;
    private int engineHours;
    private LocalDateTime updatedAt;
    private String updatedBy;

    public ResourceItem(int id, ResourceKind kind, String name, String station) {
        this.id = id;
        this.kind = kind;
        this.name = name;
        this.station = station;
    }

    public boolean isCrew() {
        return kind.isCrew();
    }

    public boolean isAvailable() {
        return status == ResourceStatus.AVAILABLE;
    }

    /** The name without the ID, for screens where the ID has its own column: "Bulldozer 124" is shown as "Bulldozer". */
    public String getNameWithoutId() {
        String suffix = " " + id;
        return !isCrew() && name.endsWith(suffix) ? name.substring(0, name.length() - suffix.length()) : name;
    }

    public int getId() {
        return id;
    }

    public ResourceKind getKind() {
        return kind;
    }

    public String getName() {
        return name;
    }

    public String getStation() {
        return station;
    }

    public void setStation(String station) {
        this.station = station;
    }

    public ResourceStatus getStatus() {
        return status;
    }

    public void setStatus(ResourceStatus status) {
        this.status = status;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public LocalDateTime getShiftStart() {
        return shiftStart;
    }

    public void setShiftStart(LocalDateTime shiftStart) {
        this.shiftStart = shiftStart;
    }

    public int getEngineHours() {
        return engineHours;
    }

    public void setEngineHours(int engineHours) {
        this.engineHours = engineHours;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    public String getUpdatedBy() {
        return updatedBy;
    }

    public void setUpdatedBy(String updatedBy) {
        this.updatedBy = updatedBy;
    }
}
