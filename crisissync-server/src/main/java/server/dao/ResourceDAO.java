package server.dao;

import common.entity.Equipment;
import common.entity.EquipmentType;
import common.entity.Resource;
import common.entity.ResourceStatus;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Data access for resources. In the prototype it works on the table
 * crisissync_proto.Equipment. All SQL uses PreparedStatement.
 *
 * The table stores the values exactly as in the assignment script
 * ('Available', 'OutOfService', 'FireTruck', ...); this class maps them
 * to and from the enums of the class model (AVAILABLE, OUT_OF_SERVICE, FIRE_TRUCK, ...).
 */
public class ResourceDAO {

    // Shared column list reused across SELECT queries to keep mapping consistent
    private static final String COLUMNS =
            "equipment_id, equipment_type, status, current_station_id, engine_hours, last_status_update, version";

    // Parameterized SQL statements (using PreparedStatement prevents SQL injection)
    private static final String SELECT_BY_ID =
            "SELECT " + COLUMNS + " FROM Equipment WHERE equipment_id = ?";

    private static final String SELECT_ALL =
            "SELECT " + COLUMNS + " FROM Equipment ORDER BY equipment_id";

    // Updates status, records the current DB timestamp, and increments the version counter
    private static final String UPDATE_STATUS =
            "UPDATE Equipment SET status = ?, last_status_update = NOW(), version = version + 1 "
                    + "WHERE equipment_id = ?";

    private static final String UPDATE_STATION =
            "UPDATE Equipment SET current_station_id = ? WHERE equipment_id = ?";

    private final DBConnectionManager dbManager;

    // Stores the connection manager used to open connections for read operations
    public ResourceDAO(DBConnectionManager dbManager) {
        this.dbManager = dbManager;
    }

    /**
     * @return the equipment item with the given id, or null if there is no such row
     */
    public Resource findById(int resourceId) throws SQLException {
        // Opens a connection and automatically closes resources via try-with-resources
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(SELECT_BY_ID)) {
            ps.setInt(1, resourceId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? toEquipment(rs) : null;
            }
        }
    }

    /**
     * @return all equipment items, ordered by id
     */
    public List<Resource> findAll() throws SQLException {
        List<Resource> resources = new ArrayList<>();
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(SELECT_ALL);
             ResultSet rs = ps.executeQuery()) {
            // Convert each database row into an Equipment entity
            while (rs.next()) {
                resources.add(toEquipment(rs));
            }
        }
        return resources;
    }

    /**
     * Pessimistic lock: SELECT ... FOR UPDATE inside the caller's transaction.
     * A second transaction that asks for the same rows WAITS here until the first one
     * commits or rolls back, and then reads the new values.
     * The ids are locked in ascending order to avoid deadlocks.
     *
     * @param conn      a connection with autoCommit = false (see DBConnectionManager.beginTransaction)
     * @param sortedIds the ids to lock, in ascending order
     * @return the locked rows (an id that does not exist is simply missing from the list)
     */
    public List<Resource> lockForUpdate(Connection conn, List<Integer> sortedIds) throws SQLException {
        if (sortedIds.isEmpty()) {
            return new ArrayList<>();
        }
        // Build the dynamic "?, ?, ?" placeholder list matching the number of requested IDs
        String placeholders = String.join(", ", Collections.nCopies(sortedIds.size(), "?"));
        String sql = "SELECT " + COLUMNS + " FROM Equipment WHERE equipment_id IN (" + placeholders + ") "
                + "ORDER BY equipment_id FOR UPDATE";

        List<Resource> locked = new ArrayList<>();
        // Note: conn is NOT closed here because the caller owns the transaction lifecycle
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < sortedIds.size(); i++) {
                ps.setInt(i + 1, sortedIds.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    locked.add(toEquipment(rs));
                }
            }
        }
        return locked;
    }

    /**
     * Sets the status, sets last_status_update = NOW() and increments version.
     * Must be called inside the transaction that holds the row lock.
     */
    public void updateStatus(Connection conn, int resourceId, ResourceStatus status) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(UPDATE_STATUS)) {
            ps.setString(1, toDbValue(status));
            ps.setInt(2, resourceId);
            ps.executeUpdate();
        }
    }

    /**
     * Moves the equipment item to another station.
     * Must be called inside the transaction that holds the row lock.
     */
    public void updateStation(Connection conn, int resourceId, int stationId) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(UPDATE_STATION)) {
            ps.setInt(1, stationId);
            ps.setInt(2, resourceId);
            ps.executeUpdate();
        }
    }

    // ---------------------------------------------------------------------
    // Row <-> entity mapping
    // ---------------------------------------------------------------------

    // Converts the current ResultSet row into an Equipment object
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

    // Maps database status strings to the Java ResourceStatus enum
    private static ResourceStatus toResourceStatus(String dbValue) {
        return switch (dbValue) {
            case "Available" -> ResourceStatus.AVAILABLE;
            case "Reserved" -> ResourceStatus.RESERVED;
            case "OutOfService" -> ResourceStatus.OUT_OF_SERVICE;
            default -> throw new IllegalArgumentException("Unknown status in DB: " + dbValue);
        };
    }

    // Maps the Java ResourceStatus enum back to the database string representation
    private static String toDbValue(ResourceStatus status) {
        return switch (status) {
            case AVAILABLE -> "Available";
            case RESERVED -> "Reserved";
            case OUT_OF_SERVICE -> "OutOfService";
            case UNAVAILABLE -> throw new IllegalArgumentException("UNAVAILABLE is not used by the Equipment table");
        };
    }

    // Maps database equipment_type strings to the Java EquipmentType enum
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