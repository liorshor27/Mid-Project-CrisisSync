package client.control;

import java.io.IOException;

/**
 * Handles the login screen actions. In the prototype: connecting to the server
 * at the IP and port the user typed, and disconnecting.
 */
public class LoginClientController {

    private final CrisisSyncClient client;

    public LoginClientController(CrisisSyncClient client) {
        this.client = client;
    }

    /**
     * @throws IOException if the server cannot be reached at host:port
     */
    public void connect(String host, int port) throws IOException {
        client.connect(host, port);
    }

    /**
     * The prototype has no user accounts, so logout only closes the connection.
     */
    public void logout() {
        if (client.isConnected()) {
            try {
                client.closeConnection();
            } catch (IOException ignored) {
                // the connection is being dropped anyway
            }
        }
    }
}
