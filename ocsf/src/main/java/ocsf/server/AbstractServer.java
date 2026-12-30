package ocsf.server;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.net.ServerSocket;
import java.net.Socket;

/**
 * Core OCSF AbstractServer class (Java 25 ready).
 * GOLDEN RULE: Do NOT modify this class! Extend il.ac.braude.ocsfplus.server.EnhancedServer instead.
 */
public abstract class AbstractServer implements Runnable {

    // Main listening socket and the background thread that accepts incoming client connections
    private ServerSocket serverSocket = null;
    private Thread connectionListener = null;
    private int port;
    // Timeout (in ms) for serverSocket.accept() so the loop can periodically check readyToStop
    private int timeout = 500;
    // Maximum number of pending incoming connections queued by the OS
    private int backlog = 50;
    // Groups all client handler threads together for easy tracking and broadcasting
    private final ThreadGroup clientThreadGroup;
    // Volatile flag ensures immediate visibility across threads when stopping the server
    private volatile boolean readyToStop = true;

    public AbstractServer(int port) {
        this.port = port;
        this.clientThreadGroup = new ThreadGroup("ConnectionToClient threads");
    }

    public final void listen() throws IOException {
        if (!isListening()) {
            // Create the ServerSocket bound to the configured port and backlog if not already open
            if (serverSocket == null) {
                serverSocket = new ServerSocket(getPort(), backlog);
            }
            serverSocket.setSoTimeout(timeout);
            readyToStop = false;
            // Start the background listener thread to accept incoming clients
            connectionListener = new Thread(this, "OCSF-ServerListener-" + port);
            connectionListener.start();
        }
    }

    public final void stopListening() {
        // Signals the accept() loop to exit on the next timeout cycle without closing existing clients
        readyToStop = true;
    }

    public final void close() throws IOException {
        if (serverSocket == null) {
            return;
        }
        stopListening();
        try {
            // Close the main listening socket so no new connections can arrive
            serverSocket.close();
        } finally {
            // Close all active client connections belonging to this server
            Thread[] clientThreads = getClientConnections();
            for (Thread t : clientThreads) {
                if (t instanceof ConnectionToClient) {
                    try {
                        ((ConnectionToClient) t).close();
                    } catch (Exception ignored) {
                    }
                }
            }
            serverSocket = null;
            serverClosed();
        }
    }

    public void sendToAllClients(Object msg) {
        // Broadcast a message to every currently connected client
        Thread[] clientThreads = getClientConnections();
        for (Thread t : clientThreads) {
            if (t instanceof ConnectionToClient) {
                try {
                    ((ConnectionToClient) t).sendToClient(msg);
                } catch (Exception ignored) {
                }
            }
        }
    }

    public final boolean isListening() {
        return connectionListener != null && connectionListener.isAlive() && !readyToStop;
    }

    public final synchronized Thread[] getClientConnections() {
        // Copy all active client handler threads from the ThreadGroup into an array
        Thread[] clientThreads = new Thread[clientThreadGroup.activeCount()];
        clientThreadGroup.enumerate(clientThreads);
        return clientThreads;
    }

    public final int getNumberOfClients() {
        return clientThreadGroup.activeCount();
    }

    public final int getPort() {
        return port;
    }

    public final void setPort(int port) {
        this.port = port;
    }

    public final void setTimeout(int timeout) {
        this.timeout = timeout;
    }

    public final void setBacklog(int backlog) {
        this.backlog = backlog;
    }

    @Override
    public final void run() {
        serverStarted();
        try {
            // Continuously wait for and accept new client connections until stopped
            while (!readyToStop) {
                try {
                    Socket clientSocket = serverSocket.accept();
                    // Synchronize to avoid creating a client thread while the server is shutting down
                    synchronized (this) {
                        if (!readyToStop) {
                            new ConnectionToClient(this.clientThreadGroup, clientSocket, this);
                        } else {
                            clientSocket.close();
                        }
                    }
                } catch (InterruptedIOException ignored) {
                    // Timeout expired; loop restarts to check readyToStop
                }
            }
        } catch (IOException exception) {
            if (!readyToStop) {
                listeningException(exception);
            }
        } finally {
            readyToStop = true;
            connectionListener = null;
            serverStopped();
        }
    }

    // Hook methods that subclasses can optionally override to react to server and client events
    protected void clientConnected(ConnectionToClient client) {
    }

    protected synchronized void clientDisconnected(ConnectionToClient client) {
    }

    protected synchronized void clientException(ConnectionToClient client, Throwable exception) {
    }

    protected void listeningException(Throwable exception) {
    }

    protected void serverStarted() {
    }

    protected void serverStopped() {
    }

    protected void serverClosed() {
    }

    // Abstract method that subclasses MUST implement to handle incoming client requests
    protected abstract void handleMessageFromClient(Object msg, ConnectionToClient client);

    /**
     * Intentionally NOT synchronized so multiple clients can be served concurrently.
     */
    final void receiveMessageFromClient(Object msg, ConnectionToClient client) {
        this.handleMessageFromClient(msg, client);
    }
}