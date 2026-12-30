package client.model;

/** The states of a resource. UNAVAILABLE is for people, OUT_OF_SERVICE is for equipment. */
public enum ResourceStatus {
    AVAILABLE("Available", "done"),
    RESERVED("Reserved for a task", "lock"),
    UNAVAILABLE("Not available", "cancelled"),
    OUT_OF_SERVICE("Faulty / in maintenance", "warning");

    private final String label;
    private final String icon;

    ResourceStatus(String label, String icon) {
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
