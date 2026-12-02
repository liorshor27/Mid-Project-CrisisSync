package server.dao;

import common.entity.Equipment;
import common.entity.EquipmentType;
import common.entity.Resource;
import common.entity.ResourceStatus;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * Data access for resources. In the prototype it works on the table
 * crisissync_proto.Equipment. All SQL uses PreparedStatement.
 *
 * The table stores the values exactly as in the assignment script
 * ('Available', 'OutOfService', 'FireTruck', ...); this class maps them
 * to and from the enums of the class model (AVAILABLE, OUT_OF_SERVICE, FIRE_TRUCK, ...).
 */
public class ResourceDAO {

    private static final String SELECT_BY_ID =
            "SELECT equipment_id, equipment_type, status, current_station_id, engine_hours, "
                    + "last_status_update, version FROM Equipment WHERE equipment_id = ?";

    private final DBConnectionManager dbManager;

    public ResourceDAO(DBConnectionManager dbManager) {
        this.dbManager = dbManager;
    }

    /**
     * @return the equipment item with the given id, or null if there is no such row
     */
    public Resource findById(int resourceId) throws SQLException {
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(SELECT_BY_ID)) {
            ps.setInt(1, resourceId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? toEquipment(rs) : null;
            }
        }
    }

    // ---------------------------------------------------------------------
    // Row <-> entity mapping
    // ---------------------------------------------------------------------

    private static Equipment toEquipment(ResultSet rs) throws SQLException {
        return new Equipment(
                rs.getInt("equipment_id"),
                null, // the prototype table stores a station id, not a geographic location
                toResourceStatus(rs.getString("status")),
                toEquipmentType(rs.getString("equipment_type")),
                rs.getInt("current_station_id"),
                rs.getInt("engine_hours"),
                rs.getTimestamp("last_status_update").toLocalDateTime(),
                rs.getInt("version"));
    }

    private static ResourceStatus toResourceStatus(String dbValue) {
        return switch (dbValue) {
            case "Available" -> ResourceStatus.AVAILABLE;
            case "Reserved" -> ResourceStatus.RESERVED;
            case "OutOfService" -> ResourceStatus.OUT_OF_SERVICE;
            default -> throw new IllegalArgumentException("Unknown status in DB: " + dbValue);
        };
    }

    private static EquipmentType toEquipmentType(String dbValue) {
        return switch (dbValue) {
            case "Ambulance" -> EquipmentType.AMBULANCE;
            case "FireTruck" -> EquipmentType.FIRE_TRUCK;
            case "Bulldozer" -> EquipmentType.BULLDOZER;
            case "DecontaminationTent" -> EquipmentType.DECONTAMINATION_TENT;
            case "Generator" -> EquipmentType.GENERATOR;
            default -> throw new IllegalArgumentException("Unknown equipment type in DB: " + dbValue);
        };
    }
}
