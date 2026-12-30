package client.control;

/** Observer: the service tells every open window about changes that came from other users. */
public interface ServiceListener {

    /** Something in the shared data changed, so the screen should be redrawn. */
    void onDataChanged();

    /** The connection to the server was lost or restored. */
    void onConnectionChanged(boolean connected);
}
