package common.entity;

import java.io.Serial;
import java.io.Serializable;

/**
 * A resource that can be reserved for a task: a crew member or an equipment item.
 */
// Abstract base class for all assignable resources; implements Serializable for network transfer
public abstract class Resource implements Serializable {

    // Ensures compatibility during object serialization/deserialization across versions
    @Serial
    private static final long serialVersionUID = 1L;

    // Unique identifier that cannot be changed after creation
    private final int resourceId;
    // Mutable fields tracking the resource's live location and availability status
    private Location currentLocation;
    private ResourceStatus status;

    // Protected constructor so only subclasses (e.g., Equipment) can initialize these base fields
    protected Resource(int resourceId, Location currentLocation, ResourceStatus status) {
        this.resourceId = resourceId;
        this.currentLocation = currentLocation;
        this.status = status;
    }

    // Convenience helper to quickly check if the resource is free for assignment
    public boolean isAvailable() {
        return status == ResourceStatus.AVAILABLE;
    }

    // Read-only getter for the immutable resource ID
    public int getResourceId() {
        return resourceId;
    }

    public Location getCurrentLocation() {
        return currentLocation;
    }

    public void setCurrentLocation(Location currentLocation) {
        this.currentLocation = currentLocation;
    }

    public ResourceStatus getStatus() {
        return status;
    }

    public void setStatus(ResourceStatus status) {
        this.status = status;
    }
}