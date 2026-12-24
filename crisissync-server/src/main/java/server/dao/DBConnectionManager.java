package server.dao;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import jakarta.persistence.PersistenceException;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Map;

/**
 * The only place that holds the MySQL credentials. Lives on the server only:
 * the client application has no JDBC driver, no Hibernate and no access to the database.
 */
// Centralizes the Hibernate setup, the creation of EntityManagers and transaction management on the server
public class DBConnectionManager {

    // Name of the persistence unit in META-INF/persistence.xml
    private static final String PERSISTENCE_UNIT = "crisissync";

    // Heavy object, created once per server run. It holds the entity mapping and the connection pool.
    private final EntityManagerFactory entityManagerFactory;

    /**
     * @throws SQLException if MySQL cannot be reached, or if the tables do not match the entity classes
     */
    public DBConnectionManager(String url, String user, String password) throws SQLException {
        // Fail fast with a clear message (wrong URL, user or password) before Hibernate starts
        try (Connection ignored = DriverManager.getConnection(url, user, password)) {
            // The connection works; Hibernate opens its own connections.
        }
        try {
            this.entityManagerFactory = Persistence.createEntityManagerFactory(PERSISTENCE_UNIT, Map.of(
                    "jakarta.persistence.jdbc.url", url,
                    "jakarta.persistence.jdbc.user", user,
                    "jakarta.persistence.jdbc.password", password));
        } catch (PersistenceException e) {
            throw new SQLException("The database does not match the entity classes. "
                    + "Run sql/crisissync_schema.sql first. " + rootMessage(e), e);
        }
    }

    // Opens a new EntityManager (one per request; it is not shared between client threads)
    public EntityManager getEntityManager() {
        return entityManagerFactory.createEntityManager();
    }

    // Starts a transaction, so that several statements run together as one atomic operation
    public void beginTransaction(EntityManager em) {
        em.getTransaction().begin();
    }

    // Writes the changed entities to MySQL and permanently saves the current transaction
    public void commit(EntityManager em) {
        em.getTransaction().commit();
    }

    // Undoes all uncommitted changes; does nothing if there is no active transaction
    public void rollback(EntityManager em) {
        if (em.getTransaction().isActive()) {
            em.getTransaction().rollback();
        }
    }

    // Closes the connection pool when the server stops
    public void close() {
        if (entityManagerFactory.isOpen()) {
            entityManagerFactory.close();
        }
    }

    /**
     * Hibernate wraps the original error several times; the innermost message is the useful one.
     */
    public static String rootMessage(Throwable error) {
        Throwable root = error;
        while (root.getCause() != null) {
            root = root.getCause();
        }
        return root.getMessage();
    }
}
