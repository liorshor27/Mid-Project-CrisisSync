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
import java.sql.Connection;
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
public class CrisisSyncServer extends AbstractServer {

    private static final String INFO_ADDRESS = "address";
    private static final String INFO_HOST = "host";

    private final List<ConnectionToClient> connectedClients = new CopyOnWriteArrayList<>();
    /** Every client seen since the server started, with its current status (for the monitor screen). */
    private final Map<ConnectionToClient, String> clientStatus = new LinkedHashMap<>();
    private final List<ServerActivityListener> listeners = new CopyOnWriteArrayList<>();
    private final AtomicInteger nextEntryId = new AtomicInteger(1);
    private final DBConnectionManager dbManager;
    private final ResourceController resourceController;

    /**
     * The screen passes only the connection details; the DAO layer stays behind this class
     * (server.boundary never depends on server.dao).
     *
     * @throws SQLException if MySQL cannot be reached with the given connection details
     */
    public CrisisSyncServer(int port, String dbUrl, String dbUser, String dbPassword) throws SQLException {
        super(port);
        this.dbManager = new DBConnectionManager(dbUrl, dbUser, dbPassword);
        try (Connection ignored = dbManager.getConnection()) {
            // Fail fast: the server does not start without a working database connection.
        }
        this.resourceController = new ResourceController(dbManager);
    }

    @Override
    protected void handleMessageFromClient(Object msg, ConnectionToClient client) {
        if (!(msg instanceof Request request)) {
            record("UNKNOWN_MESSAGE", describe(client) + " sent " + msg);
            return;
        }
        record("REQUEST_RECEIVED", request.getType() + " from " + describe(client));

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

    public void broadcastUpdate(UpdateNotification update) {
        sendToAllClients(update);
    }

    public void addServerListener(ServerActivityListener listener) {
        listeners.add(listener);
    }

    // ---------------------------------------------------------------------
    // Helpers
    // ---------------------------------------------------------------------

    private void record(String action, String details) {
        AuditLogEntry entry = new AuditLogEntry(nextEntryId.getAndIncrement(), LocalDateTime.now(),
                action, "Server", 0, details);
        for (ServerActivityListener listener : listeners) {
            listener.onAuditEntry(entry);
        }
    }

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

    private static String describe(ConnectionToClient client) {
        return client.getInfo(INFO_HOST) + " (" + client.getInfo(INFO_ADDRESS) + ")";
    }
}