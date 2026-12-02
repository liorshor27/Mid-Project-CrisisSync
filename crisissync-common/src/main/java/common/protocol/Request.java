package common.protocol;

import java.io.Serial;
import java.io.Serializable;

/**
 * A message sent from a client to the server over OCSF.
 */
public class Request implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private final RequestType type;
    private final int userId;
    private final Object payload;

    public Request(RequestType type, int userId, Object payload) {
        this.type = type;
        this.userId = userId;
        this.payload = payload;
    }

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
