package client.control;

import common.entity.ResourceStatus;
import common.protocol.Request;
import common.protocol.RequestType;

import java.io.IOException;

/**
 * Handles the actions of the resource management screen (Logistics Officer).
 * Requests are sent asynchronously; the answers arrive later through
 * UpdateListener.onResponse, and live changes through UpdateListener.onUpdate.
 */
public class LogisticsClientController {

    /** The prototype has no user accounts, so every request is sent with user id 0. */
    private static final int NO_USER = 0;

    private final CrisisSyncClient client;

    public LogisticsClientController(CrisisSyncClient client) {
        this.client = client;
    }

    /**
     * Asks the server for all equipment items (answer: Response of type GET_RESOURCES).
     */
    public void loadResources() throws IOException {
        client.sendRequest(new Request(RequestType.GET_RESOURCES, NO_USER, null));
    }

    /**
     * Asks the server to change the status and station of one equipment item
     * (answer: Response of type UPDATE_RESOURCE, success or CONFLICT).
     */
    public void updateEquipmentStatus(int equipmentId, ResourceStatus status, int stationId) throws IOException {
        Object[] payload = {equipmentId, status, stationId};
        client.sendRequest(new Request(RequestType.UPDATE_RESOURCE, NO_USER, payload));
    }
}