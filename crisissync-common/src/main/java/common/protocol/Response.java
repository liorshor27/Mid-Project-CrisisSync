package common.protocol;

import java.io.Serial;
import java.io.Serializable;

/**
 * The server's answer to one Request, sent only to the client that sent it.
 */
// Implements Serializable so Response objects can be transmitted over the network streams
public class Response implements Serializable {

    // Ensures compatibility during object serialization/deserialization across versions
    @Serial
    private static final long serialVersionUID = 1L;

    // Immutable fields representing the outcome of a processed client request
    private final RequestType requestType; // Echoes the original RequestType so the client knows which request is being answered
    private final boolean success;         // True if the operation succeeded, false if it failed or was rejected
    private final String message;          // Human-readable status or error message (e.g., conflict explanation)
    private final Object payload;          // Optional returned data (e.g., list of Equipment items) or null on failure

    // Initializes all fields of the response
    public Response(RequestType requestType, boolean success, String message, Object payload) {
        this.requestType = requestType;
        this.success = success;
        this.message = message;
        this.payload = payload;
    }

    // Read-only getters (no setters, keeping the response immutable after creation)
    public RequestType getRequestType() {
        return requestType;
    }

    public boolean isSuccess() {
        return success;
    }

    public String getMessage() {
        return message;
    }

    public Object getPayload() {
        return payload;
    }
}