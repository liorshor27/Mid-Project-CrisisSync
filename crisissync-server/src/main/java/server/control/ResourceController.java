package server.control;

import common.entity.Resource;
import common.entity.ResourceStatus;
import common.protocol.RequestType;
import common.protocol.Response;
import server.dao.DBConnectionManager;
import server.dao.ResourceDAO;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Business logic for resources (equipment). Runs the update as one JDBC transaction
 * with a pessimistic row lock, exactly as in sequence diagram SD1:
 * beginTransaction -> lockForUpdate (SELECT ... FOR UPDATE) -> check -> update -> commit / rollback.
 */
public class ResourceController {

    /** Every message of a rejected concurrent update starts with this text. */
    public static final String CONFLICT_PREFIX = "CONFLICT";

    private final DBConnectionManager dbManager;
    private final ResourceDAO resourceDAO;

    // Initializes the controller with the DB manager and creates the DAO for equipment queries
    public ResourceController(DBConnectionManager dbManager) {
        this.dbManager = dbManager;
        this.resourceDAO = new ResourceDAO(dbManager);
    }

    // Loads all equipment items from the database and wraps them in a Response object
    public Response getAllResources() {
        try {
            List<Resource> resources = resourceDAO.findAll();
            // Wrap in a new ArrayList to ensure the payload is serializable over OCSF
            return new Response(RequestType.GET_RESOURCES, true,
                    "Loaded " + resources.size() + " equipment items", new ArrayList<>(resources));
        } catch (SQLException e) {
            return new Response(RequestType.GET_RESOURCES, false, "Database error: " + e.getMessage(), null);
        }
    }

    /**
     * Race Condition rule: an item can move to RESERVED only if it is still AVAILABLE
     * after this transaction got the row lock. When several clients reserve the same item
     * at the same time, the first one gets the lock and wins; the others wait for the lock,
     * then see RESERVED and get a CONFLICT response (their transaction is rolled back).
     */
    public Response updateEquipmentStatus(int equipmentId, ResourceStatus status, int stationId, int officerId) {
        Connection conn = null;
        try {
            // Open a dedicated DB connection and start a manual JDBC transaction (autoCommit = false)
            conn = dbManager.getConnection();
            dbManager.beginTransaction(conn);

            // Blocks here while another client's transaction holds the lock on this row.
            List<Resource> locked = resourceDAO.lockForUpdate(conn, List.of(equipmentId));
            if (locked.isEmpty()) {
                // Equipment ID does not exist; abort transaction and return failure
                dbManager.rollback(conn);
                return new Response(RequestType.UPDATE_RESOURCE, false,
                        "Equipment " + equipmentId + " does not exist", null);
            }

            // Enforce the concurrency rule: only an AVAILABLE item can transition to RESERVED
            Resource current = locked.get(0);
            if (status == ResourceStatus.RESERVED && !current.isAvailable()) {
                dbManager.rollback(conn);
                return new Response(RequestType.UPDATE_RESOURCE, false,
                        CONFLICT_PREFIX + ": equipment " + equipmentId + " is already " + current.getStatus()
                                + ". Another client updated it first, your update was cancelled.", null);
            }

            // Apply both updates atomically and commit the transaction (releasing the row lock)
            resourceDAO.updateStatus(conn, equipmentId, status);
            resourceDAO.updateStation(conn, equipmentId, stationId);
            dbManager.commit(conn);
            return new Response(RequestType.UPDATE_RESOURCE, true,
                    "Equipment " + equipmentId + " is now " + status + " at station " + stationId, null);

        } catch (SQLException e) {
            // Undo any partial changes if a database error occurred during the transaction
            rollbackQuietly(conn);
            return new Response(RequestType.UPDATE_RESOURCE, false, "Database error: " + e.getMessage(), null);
        } finally {
            // Always close the connection to return resources and avoid leaks
            closeQuietly(conn);
        }
    }

    // Attempts to roll back the transaction without masking the original exception
    private void rollbackQuietly(Connection conn) {
        if (conn != null) {
            try {
                dbManager.rollback(conn);
            } catch (SQLException ignored) {
                // the connection is closed right after
            }
        }
    }

    // Safely closes the JDBC connection, ignoring any close-time errors
    private static void closeQuietly(Connection conn) {
        if (conn != null) {
            try {
                conn.close();
            } catch (SQLException ignored) {
                // nothing more to do
            }
        }
    }
}