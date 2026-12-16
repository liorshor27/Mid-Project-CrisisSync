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

    // Thread-safe list of UI listeners (Observer pattern) to prevent ConcurrentModificationException
    private final List<UpdateListener> listeners = new CopyOnWriteArrayList<>();

    public CrisisSyncClient() {
        // Initialize AbstractClient with placeholders; actual host/port are provided later
        super(null, 0);
    }

    public void connect(String host, int port) throws IOException {
        // Close any existing connection before opening a new one to avoid stale sockets
        if (isConnected()) {
            closeConnection();
        }
        setHost(host);
        setPort(port);
        // Open the TCP socket and start the OCSF background listener thread
        openConnection();
    }

    public void sendRequest(Request request) throws IOException {
        // Serialize and send the Request object over the network to the server
        sendToServer(request);
    }

    @Override
    protected void handleMessageFromServer(Object msg) {
        // Called automatically on the OCSF thread when an object arrives from the server
        if (msg instanceof Response response) {
            // Direct reply to a request sent by this client
            for (UpdateListener listener : listeners) {
                listener.onResponse(response);
            }
        } else if (msg instanceof UpdateNotification update) {
            // Broadcast notification pushed by the server when data changes
            for (UpdateListener listener : listeners) {
                listener.onUpdate(update);
            }
        }
    }

    public void addUpdateListener(UpdateListener listener) {
        // Register a screen/component to receive server responses and live updates
        listeners.add(listener);
    }
}