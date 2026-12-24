package server.control;

import common.entity.AuditLogEntry;
import common.entity.ResourceStatus;
import common.protocol.PushType;
import common.protocol.Request;
import common.protocol.RequestType;
import common.protocol.Response;
import common.protocol.UpdateNotification;
import il.ac.braude.ocsfplus.protocol.MessageEnvelope;
import il.ac.braude.ocsfplus.server.EnhancedServer;
import il.ac.braude.ocsfplus.server.RequestHandler;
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
// Extends EnhancedServer (OCSF+), which routes each request to the handler registered for its type
public class CrisisSyncServer extends EnhancedServer {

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

        // The request types the prototype supports; EnhancedServer answers any other type with an error
        register(RequestType.GET_RESOURCES, (request, client) -> handleGetResources(client));
        register(RequestType.UPDATE_RESOURCE, this::handleUpdateResource);
    }

    /** The business part of a request handler: gets the client's Request and returns the Response. */
    @FunctionalInterface
    private interface RequestAction {
        Response handle(Request request, ConnectionToClient client);
    }

    // Adds the steps shared by all request types: logging, unpacking the Request and packing the Response
    private void register(RequestType type, RequestAction action) {
        RequestHandler handler = (envelope, client) -> {
            record("REQUEST_RECEIVED", type + " from " + describe(client));
            Response response = action.handle(envelope.payloadAs(Request.class), client);
            return toEnvelope(envelope, response);
        };
        registerHandler(type, handler);
    }

    // Converts the Response to the matching OCSF+ status: OK, CONFLICT or ERROR
    private static MessageEnvelope toEnvelope(MessageEnvelope request, Response response) {
        if (response.isSuccess()) {
            return MessageEnvelope.ok(request, response);
        }
        if (response.getMessage().startsWith(ResourceController.CONFLICT_PREFIX)) {
            return MessageEnvelope.conflict(request, response.getMessage());
        }
        return MessageEnvelope.error(request, response.getMessage());
    }

    // Loads all resources from the database and logs the read operation
    private Response handleGetResources(ConnectionToClient client) {
        Response response = resourceController.getAllResources();
        record("DB_READ", "SELECT ... FROM Resource for " + describe(client) + " -> " + response.getMessage());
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
            record("LOCK_WON + DB_WRITE", describe(client) + " got the lock: UPDATE status = "
                    + status + ", current_station_id = " + stationId + " for equipment " + equipmentId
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

    // Called by OCSF+ when a new client connects; caches IP/hostname and updates listeners
    @Override
    protected void onClientConnected(String clientId, ConnectionToClient client) {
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

    /**
     * Called by OCSF+ both for a clean disconnect and for a lost connection
     * (OCSF reports a client that closed its window as a connection error).
     * Prevents duplicate handling if the client was already removed.
     */
    @Override
    protected void onClientDisconnected(String clientId, ConnectionToClient client, String reason) {
        if (!connectedClients.remove(client)) {
            return; // already handled
        }
        synchronized (clientStatus) {
            clientStatus.put(client, "DISCONNECTED");
        }
        record("CLIENT_DISCONNECTED", describe(client));
        fireClientListChanged();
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
        sendToAllClients(MessageEnvelope.push(PushType.DATA_UPDATED, update));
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