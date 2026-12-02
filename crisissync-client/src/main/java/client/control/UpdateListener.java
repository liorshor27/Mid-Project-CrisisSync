package client.control;

import common.protocol.Response;
import common.protocol.UpdateNotification;

/**
 * Observer: CrisisSyncClient notifies the screens through this type only,
 * so client.control never depends on client.boundary.
 * Both methods are called from the OCSF reader thread.
 */
public abstract class UpdateListener {

    public abstract void onUpdate(UpdateNotification update);

    public abstract void onResponse(Response response);
}
