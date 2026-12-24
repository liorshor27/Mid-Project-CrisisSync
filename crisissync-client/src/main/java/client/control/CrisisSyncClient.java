package client.control;

import common.protocol.PushType;
import common.protocol.Request;
import common.protocol.RequestType;
import common.protocol.Response;
import common.protocol.UpdateNotification;
import il.ac.braude.ocsfplus.client.EnhancedClient;
import il.ac.braude.ocsfplus.protocol.MessageEnvelope;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * The OCSF client of CrisisSync. The server address is not fixed in the code:
 * it is given at run time by connect(host, port), from the login screen.
 */
public class CrisisSyncClient extends EnhancedClient {

    // Thread-safe list of UI listeners (Observer pattern) to prevent ConcurrentModificationException
    private final List<UpdateListener> listeners = new CopyOnWriteArrayList<>();
    // True while the connection is closed on purpose (read by the OCSF thread)
    private volatile boolean closedByUser = false;

    public CrisisSyncClient() {
        // Initialize EnhancedClient with placeholders; actual host/port are provided later
        super(null, 0);
        // Live changes that the server pushes to all clients
        onPush(PushType.DATA_UPDATED, envelope -> notifyUpdate(envelope.payloadAs(UpdateNotification.class)));
    }

    public void connect(String host, int port) throws IOException {
        // Close any existing connection before opening a new one to avoid stale sockets
        disconnect();
        setHost(host);
        setPort(port);
        // Open the TCP socket and start the OCSF background listener thread
        closedByUser = false;
        connect();
    }

    @Override
    public void disconnect() {
        // Requests that are still waiting for an answer are dropped silently when the user leaves
        closedByUser = true;
        super.disconnect();
    }

    /**
     * Sends the request without blocking the screen. The answer arrives later through
     * UpdateListener.onResponse, also when the connection is lost before the server answered.
     */
    public void sendRequest(Request request) throws IOException {
        if (!isConnected()) {
            throw new IOException("Not connected to the server");
        }
        // OCSF+ matches the answer to this request by its correlation id
        sendRequest(request.getType(), request).whenComplete((envelope, error) -> {
            if (error == null) {
                notifyResponse(toResponse(request.getType(), envelope));
            } else if (!closedByUser) {
                notifyResponse(new Response(request.getType(), false,
                        "No answer from the server: " + error.getMessage(), null));
            }
        });
    }

    // Success carries the server's Response; a rejected request carries only a status and a message
    private static Response toResponse(RequestType type, MessageEnvelope envelope) {
        if (envelope.isOk()) {
            return envelope.payloadAs(Response.class);
        }
        return new Response(type, false, envelope.getErrorMessage(), null);
    }

    private void notifyResponse(Response response) {
        for (UpdateListener listener : listeners) {
            listener.onResponse(response);
        }
    }

    private void notifyUpdate(UpdateNotification update) {
        for (UpdateListener listener : listeners) {
            listener.onUpdate(update);
        }
    }

    public void addUpdateListener(UpdateListener listener) {
        // Register a screen/component to receive server responses and live updates
        listeners.add(listener);
    }
}