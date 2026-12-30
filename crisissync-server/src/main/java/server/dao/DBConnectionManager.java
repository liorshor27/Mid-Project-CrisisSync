package server.dao;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * The only place that holds the MySQL credentials. Lives on the server only:
 * the client application has no JDBC driver and no access to the database.
 */
// Centralizes database connection creation and manual JDBC transaction management on the server
public class DBConnectionManager {

    // Immutable MySQL connection parameters provided by the server monitor at startup
    private final String url;
    private final String user;
    private final String password;

    // Stores the database credentials for creating new connections on demand
    public DBConnectionManager(String url, String user, String password) {
        this.url = url;
        this.user = user;
        this.password = password;
    }

    // Opens and returns a new JDBC connection to the MySQL database
    public Connection getConnection() throws SQLException {
        return DriverManager.getConnection(url, user, password);
    }

    // Disables auto-commit so multiple SQL statements run together as one atomic transaction
    public void beginTransaction(Connection conn) throws SQLException {
        conn.setAutoCommit(false);
    }

    // Permanently saves all changes made in the current transaction and restores auto-commit mode
    public void commit(Connection conn) throws SQLException {
        conn.commit();
        conn.setAutoCommit(true);
    }

    // Undoes all uncommitted changes in the current transaction and restores auto-commit mode
    public void rollback(Connection conn) throws SQLException {
        conn.rollback();
        conn.setAutoCommit(true);
    }
}