package server.dao;

import common.entity.Equipment;
import common.entity.Resource;
import common.entity.ResourceStatus;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/**
 * Data access for resources (crew members and equipment), through Hibernate.
 * The queries are written in JPQL on the entity classes, always with named parameters.
 * Hibernate translates them to SQL on the tables Resource, CrewMember and Equipment
 * and builds the matching entity object from every row.
 */
public class ResourceDAO {

    // JPQL uses the names of the Java classes and fields, not of the tables and columns
    private static final String SELECT_ALL =
            "SELECT r FROM Resource r ORDER BY r.resourceId";

    private static final String SELECT_BY_IDS =
            "SELECT r FROM Resource r WHERE r.resourceId IN :ids ORDER BY r.resourceId";

    // Stores the connection manager used to open EntityManagers for read operations
    private final DBConnectionManager dbManager;

    public ResourceDAO(DBConnectionManager dbManager) {
        this.dbManager = dbManager;
    }

    /**
     * @return the resource with the given id, or null if there is no such row
     */
    public Resource findById(int resourceId) {
        // The EntityManager is closed automatically via try-with-resources
        try (EntityManager em = dbManager.getEntityManager()) {
            return em.find(Resource.class, resourceId);
        }
    }

    /**
     * @return all resources (crew members and equipment items), ordered by id
     */
    public List<Resource> findAll() {
        try (EntityManager em = dbManager.getEntityManager()) {
            return em.createQuery(SELECT_ALL, Resource.class).getResultList();
        }
    }

    /**
     * Pessimistic lock: SELECT ... FOR UPDATE inside the caller's transaction.
     * A second transaction that asks for the same rows WAITS here until the first one
     * commits or rolls back, and then reads the new values.
     * The ids are locked in ascending order to avoid deadlocks.
     *
     * @param em        an EntityManager with an active transaction (see DBConnectionManager.beginTransaction)
     * @param sortedIds the ids to lock, in ascending order
     * @return the locked resources (an id that does not exist is simply missing from the list)
     */
    public List<Resource> lockForUpdate(EntityManager em, List<Integer> sortedIds) {
        if (sortedIds.isEmpty()) {
            return new ArrayList<>();
        }
        // Note: em is NOT closed here because the caller owns the transaction lifecycle
        return em.createQuery(SELECT_BY_IDS, Resource.class)
                .setParameter("ids", sortedIds)
                .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                .getResultList();
    }

    /**
     * Sets the status. For equipment, also sets the last update time and increments version.
     * Must be called inside the transaction that holds the row lock.
     * There is no UPDATE statement here: Hibernate detects the changed fields and
     * sends the UPDATE when the transaction is committed.
     */
    public void updateStatus(EntityManager em, int resourceId, ResourceStatus status) {
        // Returns the object that lockForUpdate already loaded, without another query
        Resource resource = em.find(Resource.class, resourceId);
        resource.setStatus(status);
        if (resource instanceof Equipment equipment) {
            // The column is DATETIME (whole seconds)
            equipment.setLastStatusUpdate(LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS));
            equipment.setVersion(equipment.getVersion() + 1);
        }
    }

    /**
     * Moves the equipment item to another station.
     * Must be called inside the transaction that holds the row lock.
     */
    public void updateStation(EntityManager em, int resourceId, int stationId) {
        em.find(Equipment.class, resourceId).setCurrentStationId(stationId);
    }
}
