package common.entity;

/**
 * Type of an equipment item.
 * In the prototype table Equipment the values are stored as
 * 'Ambulance', 'FireTruck', 'Bulldozer', 'DecontaminationTent' and 'Generator'.
 */
// Enum defining the fixed set of allowed equipment categories across client and server
public enum EquipmentType {
    AMBULANCE,             // Maps to 'Ambulance' in the database
    FIRE_TRUCK,            // Maps to 'FireTruck' in the database
    BULLDOZER,             // Maps to 'Bulldozer' in the database
    DECONTAMINATION_TENT,  // Maps to 'DecontaminationTent' in the database
    GENERATOR              // Maps to 'Generator' in the database
}