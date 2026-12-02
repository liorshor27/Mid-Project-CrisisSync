package client.control;

import common.protocol.Request;
import common.protocol.Response;
import common.protocol.UpdateNotification;
import ocsf.client.AbstractClient;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * The OCSF client of CrisisSync. The server address is not fixed in the code:
 * it is given at run time by connect(host, port), from the login screen.
 */
public class CrisisSyncClient extends AbstractClient {

    private final List<UpdateListener> listeners = new CopyOnWriteArrayList<>();

    public CrisisSyncClient() {
        super(null, 0); // the real host and port are set by connect()
    }

    public void connect(String host, int port) throws IOException {
        if (isConnected()) {
            closeConnection();
        }
        setHost(host);
        setPort(port);
        openConnection();
    }

    public void sendRequest(Request request) throws IOException {
        sendToServer(request);
    }

    @Override
    protected void handleMessageFromServer(Object msg) {
        if (msg instanceof Response response) {
            for (UpdateListener listener : listeners) {
                listener.onResponse(response);
            }
        } else if (msg instanceof UpdateNotification update) {
            for (UpdateListener listener : listeners) {
                listener.onUpdate(update);
            }
        }
    }

    public void addUpdateListener(UpdateListener listener) {
        listeners.add(listener);
    }
}
