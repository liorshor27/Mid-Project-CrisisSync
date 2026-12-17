package common.entity;

import java.io.Serial;
import java.time.LocalDateTime;

/**
 * An equipment item. Maps one row of the prototype table crisissync_proto.Equipment:
 * equipment_id -> resourceId, status -> status, equipment_type -> equipmentType,
 * current_station_id -> currentStationId, engine_hours -> engineHours,
 * last_status_update -> lastStatusUpdate, version -> version.
 */
// Extends Resource to inherit shared fields (resourceId, currentLocation, status)
public class Equipment extends Resource {

    // Ensures compatibility during object serialization/deserialization across versions
    @Serial
    private static final long serialVersionUID = 1L;

    // Equipment type cannot be changed after creation
    private final EquipmentType equipmentType;
    private int currentStationId;
    private int engineHours;
    private LocalDateTime lastStatusUpdate;
    /** Update counter, incremented on every update. Race Conditions are prevented by pessimistic locking (SELECT ... FOR UPDATE in ResourceDAO). */
    private int version;

    // Initializes inherited Resource fields along with Equipment-specific attributes
    public Equipment(int resourceId, Location currentLocation, ResourceStatus status,
                     EquipmentType equipmentType, int currentStationId, int engineHours,
                     LocalDateTime lastStatusUpdate, int version) {
        super(resourceId, currentLocation, status);
        this.equipmentType = equipmentType;
        this.currentStationId = currentStationId;
        this.engineHours = engineHours;
        this.lastStatusUpdate = lastStatusUpdate;
        this.version = version;
    }

    // Read-only getter for equipmentType (no setter because the field is final)
    public EquipmentType getEquipmentType() {
        return equipmentType;
    }

    public int getCurrentStationId() {
        return currentStationId;
    }

    public void setCurrentStationId(int currentStationId) {
        this.currentStationId = currentStationId;
    }

    public int getEngineHours() {
        return engineHours;
    }

    public void setEngineHours(int engineHours) {
        this.engineHours = engineHours;
    }

    public LocalDateTime getLastStatusUpdate() {
        return lastStatusUpdate;
    }

    public void setLastStatusUpdate(LocalDateTime lastStatusUpdate) {
        this.lastStatusUpdate = lastStatusUpdate;
    }

    public int getVersion() {
        return version;
    }

    public void setVersion(int version) {
        this.version = version;
    }

    // Returns a compact text representation of the equipment item for logging and debugging
    @Override
    public String toString() {
        return "Equipment{id=" + getResourceId() + ", type=" + equipmentType + ", status=" + getStatus()
                + ", station=" + currentStationId + ", version=" + version + "}";
    }
}