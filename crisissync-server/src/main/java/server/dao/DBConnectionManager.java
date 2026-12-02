package server.dao;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * The only place that holds the MySQL credentials. Lives on the server only:
 * the client application has no JDBC driver and no access to the database.
 */
public class DBConnectionManager {

    private final String url;
    private final String user;
    private final String password;

    public DBConnectionManager(String url, String user, String password) {
        this.url = url;
        this.user = user;
        this.password = password;
    }

    public Connection getConnection() throws SQLException {
        return DriverManager.getConnection(url, user, password);
    }

    public void beginTransaction(Connection conn) throws SQLException {
        conn.setAutoCommit(false);
    }

    public void commit(Connection conn) throws SQLException {
        conn.commit();
        conn.setAutoCommit(true);
    }

    public void rollback(Connection conn) throws SQLException {
        conn.rollback();
        conn.setAutoCommit(true);
    }
}
