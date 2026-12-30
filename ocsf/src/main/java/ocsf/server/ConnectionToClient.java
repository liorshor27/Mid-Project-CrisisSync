package ocsf.server;

import java.io.EOFException;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.InetAddress;
import java.net.Socket;
import java.net.SocketException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Core OCSF ConnectionToClient class (Java 25 ready).
 * GOLDEN RULE: Do NOT modify this class!
 */
public class ConnectionToClient extends Thread {

    // Reference to the parent server that owns this client connection
    private final AbstractServer server;
    // Dedicated TCP socket and object streams for this specific client
    private Socket clientSocket;
    private ObjectInputStream input;
    private ObjectOutputStream output;
    // Volatile flag ensures immediate visibility across threads when closing the connection
    private volatile boolean readyToStop;
    // Thread-safe map to store per-client metadata (e.g., user ID, role, session info)
    private final Map<String, Object> savedInfo = new ConcurrentHashMap<>();

    ConnectionToClient(ThreadGroup group, Socket clientSocket, AbstractServer server) throws IOException {
        // Assign this thread to the server's client ThreadGroup for collective management
        super(group, (Runnable) null);
        this.clientSocket = clientSocket;
        this.server = server;

        // Infinite read timeout (0): keep waiting until the client sends data or disconnects
        clientSocket.setSoTimeout(0);
        try {
            // Create and flush output before input to avoid object stream header deadlocks
            output = new ObjectOutputStream(clientSocket.getOutputStream());
            output.flush();
            input = new ObjectInputStream(clientSocket.getInputStream());
        } catch (IOException ex) {
            try {
                closeAll();
            } catch (Exception ignored) {
            }
            throw ex;
        }

        // Start this client's dedicated reader thread immediately
        readyToStop = false;
        start();
    }

    public final void sendToClient(Object msg) throws IOException {
        if (clientSocket == null || output == null || readyToStop) {
            throw new SocketException("Socket does not exist or is closed");
        }
        // Synchronize on output to prevent concurrent writes (e.g., broadcast + direct reply) from corrupting the stream
        synchronized (output) {
            // Clear the object serialization cache so updated objects are sent with fresh field values
            output.reset();
            output.writeObject(msg);
            output.flush();
        }
    }

    public final void close() throws IOException {
        readyToStop = true;
        try {
            closeAll();
        } finally {
            // Always notify the server that this client has disconnected
            server.clientDisconnected(this);
        }
    }

    public final InetAddress getInetAddress() {
        return clientSocket == null ? null : clientSocket.getInetAddress();
    }

    @Override
    public String toString() {
        return clientSocket == null
                ? "DisconnectedClient"
                : clientSocket.getInetAddress().getHostName() + " (" + clientSocket.getInetAddress().getHostAddress() + ")";
    }

    // Store custom session attributes associated with this client (e.g., logged-in user)
    public void setInfo(String infoType, Object info) {
        if (info == null) {
            savedInfo.remove(infoType);
        } else {
            savedInfo.put(infoType, info);
        }
    }

    // Retrieve previously stored session attributes for this client
    public Object getInfo(String infoType) {
        return savedInfo.get(infoType);
    }

    @Override
    public final void run() {
        // Notify the server that the connection is fully established and ready
        server.clientConnected(this);
        try {
            // Continuously wait for incoming objects from this client until stopped
            while (!readyToStop) {
                Object msg = input.readObject();
                if (!readyToStop) {
                    // Forward the message to the server (non-synchronized for concurrent handling)
                    server.receiveMessageFromClient(msg, this);
                }
            }
        } catch (EOFException eof) {
            // Client closed the connection gracefully
            if (!readyToStop) {
                readyToStop = true;
                try {
                    closeAll();
                } catch (IOException ignored) {
                }
                server.clientDisconnected(this);
            }
        } catch (Exception exception) {
            // Unexpected network or deserialization error
            if (!readyToStop) {
                readyToStop = true;
                try {
                    closeAll();
                } catch (IOException ignored) {
                }
                server.clientException(this, exception);
            }
        }
    }

    // Safely close the socket and streams and release references
    private void closeAll() throws IOException {
        try {
            if (clientSocket != null) {
                clientSocket.close();
            }
        } finally {
            if (output != null) {
                try { output.close(); } catch (IOException ignored) {}
            }
            if (input != null) {
                try { input.close(); } catch (IOException ignored) {}
            }
            output = null;
            input = null;
            clientSocket = null;
        }
    }
}