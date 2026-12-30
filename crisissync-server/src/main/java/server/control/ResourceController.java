package server.control;

import common.entity.Equipment;
import common.entity.Resource;
import common.entity.ResourceStatus;
import common.protocol.RequestType;
import common.protocol.Response;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;
import server.dao.DBConnectionManager;
import server.dao.ResourceDAO;

import java.util.ArrayList;
import java.util.List;

/**
 * Business logic for resources. Runs the update as one Hibernate transaction
 * with a pessimistic row lock, exactly as in sequence diagram SD1:
 * beginTransaction -> lockForUpdate (SELECT ... FOR UPDATE) -> check -> update -> commit / rollback.
 */
public class ResourceController {

    /** Every message of a rejected concurrent update starts with this text. */
    public static final String CONFLICT_PREFIX = "CONFLICT";

    private final DBConnectionManager dbManager;
    private final ResourceDAO resourceDAO;

    // Initializes the controller with the DB manager and creates the DAO for resource queries
    public ResourceController(DBConnectionManager dbManager) {
        this.dbManager = dbManager;
        this.resourceDAO = new ResourceDAO(dbManager);
    }

    // Loads all resources from the database and wraps them in a Response object
    public Response getAllResources() {
        try {
            List<Resource> resources = resourceDAO.findAll();
            // Wrap in a new ArrayList to ensure the payload is serializable over OCSF
            return new Response(RequestType.GET_RESOURCES, true,
                    "Loaded " + resources.size() + " resources", new ArrayList<>(resources));
        } catch (PersistenceException e) {
            return new Response(RequestType.GET_RESOURCES, false,
                    "Database error: " + DBConnectionManager.rootMessage(e), null);
        }
    }

    /**
     * Race Condition rule: an item can move to RESERVED only if it is still AVAILABLE
     * after this transaction got the row lock. When several clients reserve the same item
     * at the same time, the first one gets the lock and wins; the others wait for the lock,
     * then see RESERVED and get a CONFLICT response (their transaction is rolled back).
     */
    public Response updateEquipmentStatus(int equipmentId, ResourceStatus status, int stationId, int officerId) {
        // The database also rejects such a value; checking here gives the user a clear message
        if (stationId <= 0) {
            return new Response(RequestType.UPDATE_RESOURCE, false,
                    "The station ID must be a positive number", null);
        }

        EntityManager em = null;
        try {
            // Open a dedicated EntityManager for this request and start a transaction
            em = dbManager.getEntityManager();
            dbManager.beginTransaction(em);

            // Blocks here while another client's transaction holds the lock on this row.
            List<Resource> locked = resourceDAO.lockForUpdate(em, List.of(equipmentId));
            if (locked.isEmpty() || !(locked.get(0) instanceof Equipment)) {
                // There is no equipment item with this ID; abort transaction and return failure
                dbManager.rollback(em);
                return new Response(RequestType.UPDATE_RESOURCE, false,
                        "Equipment " + equipmentId + " does not exist", null);
            }

            // Enforce the concurrency rule: only an AVAILABLE item can transition to RESERVED
            Resource current = locked.get(0);
            if (status == ResourceStatus.RESERVED && !current.isAvailable()) {
                dbManager.rollback(em);
                return new Response(RequestType.UPDATE_RESOURCE, false,
                        CONFLICT_PREFIX + ": equipment " + equipmentId + " is already " + current.getStatus()
                                + ". Another client updated it first, your update was cancelled.", null);
            }

            // Apply both updates atomically and commit the transaction (releasing the row lock)
            resourceDAO.updateStatus(em, equipmentId, status);
            resourceDAO.updateStation(em, equipmentId, stationId);
            dbManager.commit(em);
            return new Response(RequestType.UPDATE_RESOURCE, true,
                    "Equipment " + equipmentId + " is now " + status + " at station " + stationId, null);

        } catch (PersistenceException e) {
            // Undo any partial changes if a database error occurred during the transaction
            rollbackQuietly(em);
            return new Response(RequestType.UPDATE_RESOURCE, false,
                    "Database error: " + DBConnectionManager.rootMessage(e), null);
        } finally {
            // Always close the EntityManager, which returns its connection to the pool
            if (em != null) {
                em.close();
            }
        }
    }

    // Attempts to roll back the transaction without masking the original exception
    private void rollbackQuietly(EntityManager em) {
        if (em != null) {
            try {
                dbManager.rollback(em);
            } catch (PersistenceException ignored) {
                // the EntityManager is closed right after
            }
        }
    }
}