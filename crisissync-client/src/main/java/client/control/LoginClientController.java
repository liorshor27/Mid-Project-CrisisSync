package client.control;

import java.io.IOException;

/**
 * Handles the login screen actions. In the prototype: connecting to the server
 * at the IP and port the user typed, and disconnecting.
 */
public class LoginClientController {

    // Reference to the shared network client injected via constructor
    private final CrisisSyncClient client;

    public LoginClientController(CrisisSyncClient client) {
        this.client = client;
    }

    /**
     * Delegates the TCP connection request to the underlying OCSF client.
     *
     * @throws IOException if the server cannot be reached at host:port
     */
    public void connect(String host, int port) throws IOException {
        client.connect(host, port);
    }

    /**
     * Safely terminates the active server connection when closing the application.
     * The prototype has no user accounts, so logout only closes the connection.
     */
    public void logout() {
        // Check if the socket is open before attempting to close it
        if (client.isConnected()) {
            try {
                client.closeConnection();
            } catch (IOException ignored) {
                // Ignore socket errors since the connection is being dropped anyway
            }
        }
    }
}