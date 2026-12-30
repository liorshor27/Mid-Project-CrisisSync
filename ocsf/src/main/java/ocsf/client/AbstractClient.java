package ocsf.client;

import java.io.EOFException;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.InetAddress;
import java.net.Socket;
import java.net.SocketException;

/**
 * Core OCSF AbstractClient class (Java 25 ready).
 * GOLDEN RULE: Do NOT modify this class! Extend il.ac.braude.ocsfplus.client.EnhancedClient instead.
 */
public abstract class AbstractClient implements Runnable {

    // Underlying TCP socket and object streams for serializing/deserializing Java objects
    private Socket clientSocket;
    private ObjectOutputStream output;
    private ObjectInputStream input;

    // Background thread dedicated to continuously reading incoming messages from the server
    private Thread clientReader;
    // Volatile flag ensures thread visibility so all threads immediately see when the client is stopping
    private volatile boolean readyToStop = false;

    private String host;
    private int port;

    public AbstractClient(String host, int port) {
        this.host = host;
        this.port = port;
    }

    public final void openConnection() throws IOException {
        // Avoid opening duplicate connections if already connected
        if (isConnected()) {
            return;
        }
        try {
            // Establish the TCP connection and initialize object streams
            // Note: output must be created and flushed before input to prevent stream header deadlocks
            clientSocket = new Socket(host, port);
            output = new ObjectOutputStream(clientSocket.getOutputStream());
            output.flush();
            input = new ObjectInputStream(clientSocket.getInputStream());
        } catch (IOException ex) {
            // Clean up any partially opened resources before rethrowing the exception
            try {
                closeAll();
            } catch (Exception ignored) {
            }
            throw ex;
        }

        // Start the background reader thread as a daemon so it won't block the JVM from exiting
        readyToStop = false;
        clientReader = new Thread(this, "OCSF-ClientReader-" + host + ":" + port);
        clientReader.setDaemon(true);
        clientReader.start();
    }

    public final void sendToServer(Object msg) throws IOException {
        if (clientSocket == null || output == null || readyToStop) {
            throw new SocketException("Socket does not exist or is closed");
        }
        // Synchronize on output to prevent concurrent writes from corrupting the stream
        synchronized (output) {
            // Reset clears the stream's object cache so modified objects are sent with fresh values
            output.reset();
            output.writeObject(msg);
            output.flush();
        }
    }

    public final void closeConnection() throws IOException {
        readyToStop = true;
        try {
            closeAll();
        } finally {
            // Always notify subclasses that the connection is closed
            connectionClosed();
        }
    }

    public final boolean isConnected() {
        return clientReader != null && clientReader.isAlive() && !readyToStop;
    }

    public final int getPort() {
        return port;
    }

    public final void setPort(int port) {
        this.port = port;
    }

    public final String getHost() {
        return host;
    }

    public final void setHost(String host) {
        this.host = host;
    }

    public final InetAddress getInetAddress() {
        return clientSocket != null ? clientSocket.getInetAddress() : null;
    }

    @Override
    public final void run() {
        connectionEstablished();
        try {
            // Continuously block and wait for incoming objects from the server until stopped
            while (!readyToStop) {
                Object msg = input.readObject();
                if (!readyToStop) {
                    handleMessageFromServer(msg);
                }
            }
        } catch (EOFException eof) {
            // Server closed the connection gracefully (End of File / Stream)
            if (!readyToStop) {
                readyToStop = true;
                try {
                    closeAll();
                } catch (IOException ignored) {
                }
                connectionClosed();
            }
        } catch (Exception exception) {
            // Unexpected network or deserialization error
            if (!readyToStop) {
                readyToStop = true;
                try {
                    closeAll();
                } catch (IOException ignored) {
                }
                connectionException(exception);
            }
        } finally {
            clientReader = null;
        }
    }

    // Hook methods that subclasses can optionally override to react to lifecycle events
    protected void connectionClosed() {
    }

    protected void connectionException(Exception exception) {
    }

    protected void connectionEstablished() {
    }

    // Abstract method that subclasses MUST implement to process incoming server messages
    protected abstract void handleMessageFromServer(Object msg);

    // Helper method to safely close the socket and streams and release references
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