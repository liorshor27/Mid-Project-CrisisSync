package common.entity;

import java.io.Serial;
import java.time.LocalDateTime;

/**
 * An equipment item. Maps one row of the prototype table crisissync_proto.Equipment:
 * equipment_id -> resourceId, status -> status, equipment_type -> equipmentType,
 * current_station_id -> currentStationId, engine_hours -> engineHours,
 * last_status_update -> lastStatusUpdate, version -> version.
 */
public class Equipment extends Resource {

    @Serial
    private static final long serialVersionUID = 1L;

    private final EquipmentType equipmentType;
    private int currentStationId;
    private int engineHours;
    private LocalDateTime lastStatusUpdate;
    /** Update counter, incremented on every update. Race Conditions are prevented by pessimistic locking (SELECT ... FOR UPDATE in ResourceDAO). */
    private int version;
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

    @Override
    public String toString() {
        return "Equipment{id=" + getResourceId() + ", type=" + equipmentType + ", status=" + getStatus()
                + ", station=" + currentStationId + ", version=" + version + "}";
    }
}
