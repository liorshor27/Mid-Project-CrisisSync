package client.model;

/** The states of an emergency event. */
public enum EventStatus {
    OPEN("Open", "active"),
    CLOSED("Closed", "done"),
    CANCELLED("Cancelled", "cancelled");

    private final String label;
    private final String icon;

    EventStatus(String label, String icon) {
        this.label = label;
        this.icon = icon;
    }

    /** The text shown on the screen. */
    public String getLabel() {
        return label;
    }

    /** The name of the icon in client.boundary.Icon. */
    public String getIcon() {
        return icon;
    }
}
