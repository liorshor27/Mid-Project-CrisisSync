package common.protocol;

import java.io.Serial;
import java.io.Serializable;

/**
 * A message sent from a client to the server over OCSF.
 */
// Implements Serializable so Request objects can be sent over the network streams
public class Request implements Serializable {

    // Ensures compatibility during object serialization/deserialization across versions
    @Serial
    private static final long serialVersionUID = 1L;

    // Immutable fields describing the client's request
    private final RequestType type;   // Action the client wants the server to perform (e.g., GET_RESOURCES)
    private final int userId;         // ID of the user sending the request (0 in the prototype without login)
    private final Object payload;     // Optional request data (e.g., null or an Object[] of parameters)

    // Initializes all fields of the request
    public Request(RequestType type, int userId, Object payload) {
        this.type = type;
        this.userId = userId;
        this.payload = payload;
    }

    // Read-only getters (no setters, keeping the message immutable after creation)
    public RequestType getType() {
        return type;
    }

    public int getUserId() {
        return userId;
    }

    public Object getPayload() {
        return payload;
    }
}