package common.entity;

/**
 * Type of an equipment item.
 * The values are stored by name in the column equipment_type of the table Equipment.
 */
// Enum defining the fixed set of allowed equipment categories across client and server
public enum EquipmentType {
    AMBULANCE,
    FIRE_TRUCK,
    BULLDOZER,
    DECONTAMINATION_TENT,
    GENERATOR
}