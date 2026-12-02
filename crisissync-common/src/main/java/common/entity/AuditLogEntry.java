package common.entity;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * One line of the audit log. In the prototype it is also used by the server
 * monitor screen to show connection events and requests in real time.
 */
public class AuditLogEntry implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private final int entryId;
    private final LocalDateTime timestamp;
    private final String action;
    private final String targetType;
    private final int targetId;
    private final String details;

    public AuditLogEntry(int entryId, LocalDateTime timestamp, String action,
                         String targetType, int targetId, String details) {
        this.entryId = entryId;
        this.timestamp = timestamp;
        this.action = action;
        this.targetType = targetType;
        this.targetId = targetId;
        this.details = details;
    }

    public int getEntryId() {
        return entryId;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    public String getAction() {
        return action;
    }

    public String getTargetType() {
        return targetType;
    }

    public int getTargetId() {
        return targetId;
    }

    public String getDetails() {
        return details;
    }
}
