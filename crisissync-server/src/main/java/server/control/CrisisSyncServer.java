package server.control;

import common.entity.AuditLogEntry;
import common.entity.ResourceStatus;
import common.protocol.Request;
import common.protocol.Response;
import common.protocol.UpdateNotification;
import ocsf.server.AbstractServer;
import ocsf.server.ConnectionToClient;
import server.dao.DBConnectionManager;

import java.net.InetAddress;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * The OCSF server of CrisisSync. Receives Requests from the clients,
 * answers each client with a Response and pushes UpdateNotifications to all clients.
 */
// Extends AbstractServer to handle TCP networking while keeping business and DB logic separated
public class CrisisSyncServer extends AbstractServer {

    // Keys used to store client network metadata inside ConnectionToClient's savedInfo map
    private static final String INFO_ADDRESS = "address";
    private static final String INFO_HOST = "host";

    // Thread-safe list of currently connected clients
    private final List<ConnectionToClient> connectedClients = new CopyOnWriteArrayList<>();
    /** Every client seen since the server started, with its current status (for the monitor screen). */
    private final Map<ConnectionToClient, String> clientStatus = new LinkedHashMap<>();
    // Thread-safe list of UI/monitor listeners notified of server events
    private final List<ServerActivityListener> listeners = new CopyOnWriteArrayList<>();
    // Thread-safe counter for generating sequential AuditLogEntry IDs
    private final AtomicInteger nextEntryId = new AtomicInteger(1);
    private final DBConnectionManager dbManager;
    private final ResourceController resourceController;

    /**
     * The screen passes only the connection details; the DAO layer stays behind this class
     * (server.boundary never depends on server.dao).
     *
     * @throws SQLException if MySQL cannot be reached with the given connection details,
     *                      or if its tables do not match the entity classes
     */
    public CrisisSyncServer(int port, String dbUrl, String dbUser, String dbPassword) throws SQLException {
        super(port);
        // Fail fast: the server does not start without a working database connection
        this.dbManager = new DBConnectionManager(dbUrl, dbUser, dbPassword);
        this.resourceController = new ResourceController(dbManager);
    }

    // Routes incoming client messages by RequestType and sends a Response back to the requester
    @Override
    protected void handleMessageFromClient(Object msg, ConnectionToClient client) {
        if (!(msg instanceof Request request)) {
            record("UNKNOWN_MESSAGE", describe(client) + " sent " + msg);
            return;
        }
        record("REQUEST_RECEIVED", request.getType() + " from " + describe(client));

        // Dispatch supported prototype commands; reject all other request types cleanly
        Response response = switch (request.getType()) {
            case GET_RESOURCES -> handleGetResources(client);
            case UPDATE_RESOURCE -> handleUpdateResource(request, client);
            default -> new Response(request.getType(), false,
                    "Request type " + request.getType() + " is not supported by the prototype", null);
        };

        try {
            client.sendToClient(response);
        } catch (Exception e) {
            record("SEND_FAILED", "Could not answer " + describe(client) + ": " + e.getMessage());
        }
    }

    // Loads all equipment items from the database and logs the read operation
    private Response handleGetResources(ConnectionToClient client) {
        Response response = resourceController.getAllResources();
        record("DB_READ", "SELECT ... FROM Equipment for " + describe(client) + " -> " + response.getMessage());
        return response;
    }

    /**
     * Payload of UPDATE_RESOURCE: Object[] { Integer equipmentId, ResourceStatus status, Integer stationId }.
     */
    private Response handleUpdateResource(Request request, ConnectionToClient client) {
        Object[] payload = (Object[]) request.getPayload();
        int equipmentId = (Integer) payload[0];
        ResourceStatus status = (ResourceStatus) payload[1];
        int stationId = (Integer) payload[2];

        // Delegate the transactional update (with pessimistic locking) to ResourceController
        Response response = resourceController.updateEquipmentStatus(
                equipmentId, status, stationId, request.getUserId());

        if (response.isSuccess()) {
            record("LOCK_WON + DB_WRITE", describe(client) + " got the lock: UPDATE Equipment SET status = "
                    + status + ", current_station_id = " + stationId + " WHERE equipment_id = " + equipmentId
                    + " -> COMMIT");

            // Live sync: every connected client (including this one) reloads its table.
            broadcastUpdate(new UpdateNotification(0, "Equipment", equipmentId, status.name(), LocalDateTime.now()));
            record("BROADCAST", "sendToAllClients: equipment " + equipmentId + " changed ("
                    + getNumberOfClients() + " clients)");
        } else if (response.getMessage().startsWith(ResourceController.CONFLICT_PREFIX)) {
            record("BLOCKED (CONFLICT)", describe(client) + " waited for the lock on equipment " + equipmentId
                    + " -> ROLLBACK: " + response.getMessage());
        } else {
            record("UPDATE_FAILED", describe(client) + ": " + response.getMessage());
        }
        return response;
    }

    // Called by OCSF when a new client connects; caches IP/hostname and updates listeners
    @Override
    protected void clientConnected(ConnectionToClient client) {
        // Save the address now: after a disconnect the socket (and its address) is gone.
        InetAddress address = client.getInetAddress();
        client.setInfo(INFO_ADDRESS, address.getHostAddress());
        client.setInfo(INFO_HOST, address.getHostName());

        connectedClients.add(client);
        synchronized (clientStatus) {
            clientStatus.put(client, "CONNECTED");
        }
        record("CLIENT_CONNECTED", describe(client));
        fireClientListChanged();
    }

    // Called when a client disconnects; prevents duplicate handling if already removed
    @Override
    protected synchronized void clientDisconnected(ConnectionToClient client) {
        if (!connectedClients.remove(client)) {
            return; // already handled
        }
        synchronized (clientStatus) {
            clientStatus.put(client, "DISCONNECTED");
        }
        record("CLIENT_DISCONNECTED", describe(client));
        fireClientListChanged();
    }

    /**
     * OCSF reports a client that closed its window (connection reset) as an exception,
     * not as a disconnect, so both cases are handled the same way.
     */
    @Override
    protected synchronized void clientException(ConnectionToClient client, Throwable exception) {
        clientDisconnected(client);
    }

    // Called by OCSF after the server was stopped and all clients were disconnected
    @Override
    protected void serverClosed() {
        closeDatabase();
    }

    // Closes the database connections; also used when the server could not start listening
    public void closeDatabase() {
        dbManager.close();
    }

    // Sends a live UpdateNotification to all currently connected clients
    public void broadcastUpdate(UpdateNotification update) {
        sendToAllClients(update);
    }

    // Registers a listener (e.g., ServerMonitorScreen) to receive log entries and client list updates
    public void addServerListener(ServerActivityListener listener) {
        listeners.add(listener);
    }

    // ---------------------------------------------------------------------
    // Helpers
    // ---------------------------------------------------------------------

    // Creates a new AuditLogEntry and notifies all registered listeners
    private void record(String action, String details) {
        AuditLogEntry entry = new AuditLogEntry(nextEntryId.getAndIncrement(), LocalDateTime.now(),
                action, "Server", 0, details);
        for (ServerActivityListener listener : listeners) {
            listener.onAuditEntry(entry);
        }
    }

    // Formats the history of seen clients and pushes the updated list to all listeners
    private void fireClientListChanged() {
        List<String> lines = new ArrayList<>();
        synchronized (clientStatus) {
            clientStatus.forEach((client, status) -> lines.add(
                    client.getInfo(INFO_ADDRESS) + " | " + client.getInfo(INFO_HOST) + " | " + status));
        }
        for (ServerActivityListener listener : listeners) {
            listener.onClientListChanged(lines);
        }
    }

    // Builds a readable client label from the cached host name and IP address
    private static String describe(ConnectionToClient client) {
        return client.getInfo(INFO_HOST) + " (" + client.getInfo(INFO_ADDRESS) + ")";
    }
}