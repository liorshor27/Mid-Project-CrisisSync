package common.protocol;

import java.io.Serial;
import java.io.Serializable;

/**
 * The server's answer to one Request, sent only to the client that sent it.
 */
public class Response implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private final RequestType requestType;
    private final boolean success;
    private final String message;
    private final Object payload;

    public Response(RequestType requestType, boolean success, String message, Object payload) {
        this.requestType = requestType;
        this.success = success;
        this.message = message;
        this.payload = payload;
    }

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
