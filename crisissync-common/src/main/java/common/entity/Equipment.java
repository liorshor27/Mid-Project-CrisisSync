package common.entity;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

import java.io.Serial;
import java.time.LocalDateTime;

/**
 * An equipment item. Mapped by Hibernate to the table crisissync.Equipment;
 * the id, the status and the location are in the table Resource (see Resource).
 */
// Extends Resource to inherit shared fields (resourceId, currentLocation, status)
@Entity
@DiscriminatorValue("EQUIPMENT")
public class Equipment extends Resource {

    // Ensures compatibility during object serialization/deserialization across versions
    @Serial
    private static final long serialVersionUID = 1L;

    // Equipment type cannot be changed after creation (no setter)
    @Enumerated(EnumType.STRING)
    @Column(name = "equipment_type")
    private EquipmentType equipmentType;
    @Column(name = "current_station_id")
    private int currentStationId;
    @Column(name = "engine_hours")
    private int engineHours;
    @Column(name = "last_status_update")
    private LocalDateTime lastStatusUpdate;
    /** Update counter, incremented on every update. Race Conditions are prevented by pessimistic locking (SELECT ... FOR UPDATE in ResourceDAO). */
    @Column(name = "version")
    private int version;

    // Required by Hibernate
    protected Equipment() {
    }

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

    // Read-only getter for equipmentType (the type of an item never changes)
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