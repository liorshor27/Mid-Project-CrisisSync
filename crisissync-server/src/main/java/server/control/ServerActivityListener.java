package server.control;

import common.entity.AuditLogEntry;

import java.util.List;

/**
 * Observer: CrisisSyncServer notifies the server screen through this type only,
 * so server.control never depends on server.boundary.
 */
public abstract class ServerActivityListener {

    /**
     * @param clients one line per client: "IP | host name | CONNECTED/DISCONNECTED"
     */
    public abstract void onClientListChanged(List<String> clients);

    public abstract void onAuditEntry(AuditLogEntry entry);
}
