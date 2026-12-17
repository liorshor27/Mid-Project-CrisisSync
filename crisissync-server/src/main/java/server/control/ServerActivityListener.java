package server.control;

import common.entity.AuditLogEntry;

import java.util.List;

/**
 * Observer: CrisisSyncServer notifies the server screen through this type only,
 * so server.control never depends on server.boundary.
 */
// Abstract callback class implementing the Observer pattern to decouple server logic from the UI
public abstract class ServerActivityListener {

    /**
     * @param clients one line per client: "IP | host name | CONNECTED/DISCONNECTED"
     */
    // Triggered whenever a client connects or disconnects to refresh the monitor's client list
    public abstract void onClientListChanged(List<String> clients);

    // Triggered whenever the server records a new event to append it to the live log
    public abstract void onAuditEntry(AuditLogEntry entry);
}