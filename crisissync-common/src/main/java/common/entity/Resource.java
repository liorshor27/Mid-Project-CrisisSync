package common.entity;

import java.io.Serial;
import java.io.Serializable;

/**
 * A resource that can be reserved for a task: a crew member or an equipment item.
 */
public abstract class Resource implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private final int resourceId;
    private Location currentLocation;
    private ResourceStatus status;

    protected Resource(int resourceId, Location currentLocation, ResourceStatus status) {
        this.resourceId = resourceId;
        this.currentLocation = currentLocation;
        this.status = status;
    }

    public boolean isAvailable() {
        return status == ResourceStatus.AVAILABLE;
    }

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
