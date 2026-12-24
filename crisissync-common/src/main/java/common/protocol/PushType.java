package common.protocol;

/**
 * All message types the server pushes to the clients without a request.
 */
public enum PushType {
    // Shared data changed; the payload is an UpdateNotification
    DATA_UPDATED
}
