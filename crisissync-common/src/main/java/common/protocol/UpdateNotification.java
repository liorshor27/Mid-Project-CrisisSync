package common.protocol;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * A live change pushed by the server to all connected clients (sendToAllClients).
 */
// Implements Serializable so notifications can be broadcast over the network streams
public class UpdateNotification implements Serializable {

    // Ensures compatibility during object serialization/deserialization across versions
    @Serial
    private static final long serialVersionUID = 1L;

    // Immutable fields describing the change that just occurred on the server
    private final int eventId;            // ID of the related event (if applicable)
    private final String targetType;      // Type of entity that changed (e.g., "EQUIPMENT")
    private final int targetId;           // ID of the specific item that changed (e.g., 103)
    private final String newStatus;       // The updated status value (e.g., "AVAILABLE")
    private final LocalDateTime timestamp;// Exact time when the change was committed

    // Initializes all fields of the update notification
    public UpdateNotification(int eventId, String targetType, int targetId,
                              String newStatus, LocalDateTime timestamp) {
        this.eventId = eventId;
        this.targetType = targetType;
        this.targetId = targetId;
        this.newStatus = newStatus;
        this.timestamp = timestamp;
    }

    // Read-only getters (no setters, keeping the notification immutable after creation)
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