package common.protocol;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * A live change pushed by the server to all connected clients (sendToAllClients).
 */
public class UpdateNotification implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private final int eventId;
    private final String targetType;
    private final int targetId;
    private final String newStatus;
    private final LocalDateTime timestamp;

    public UpdateNotification(int eventId, String targetType, int targetId,
                              String newStatus, LocalDateTime timestamp) {
        this.eventId = eventId;
        this.targetType = targetType;
        this.targetId = targetId;
        this.newStatus = newStatus;
        this.timestamp = timestamp;
    }

    public int getEventId() {
        return eventId;
    }

    public String getTargetType() {
        return targetType;
    }

    public int getTargetId() {
        return targetId;
    }

    public String getNewStatus() {
        return newStatus;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }
}
