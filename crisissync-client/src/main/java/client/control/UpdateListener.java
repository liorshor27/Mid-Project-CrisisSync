package client.control;

import common.protocol.Response;
import common.protocol.UpdateNotification;

/**
 * Observer: CrisisSyncClient notifies the screens through this type only,
 * so client.control never depends on client.boundary.
 * Both methods are called from the OCSF reader thread.
 */
public abstract class UpdateListener {

    // Invoked when the server pushes a live broadcast notification (e.g., data changed by another client)
    public abstract void onUpdate(UpdateNotification update);

    // Invoked when the server sends a direct reply to a specific request made by this client
    public abstract void onResponse(Response response);
}