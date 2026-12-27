package client.model;

/** The states of a task. */
public enum TaskStatus {
    BLOCKED("Blocked", "lock"),
    READY("Ready", "ready"),
    ACTIVE("Active", "active"),
    COMPLETED("Completed", "done"),
    CANCELLED("Cancelled", "cancelled");

    private final String label;
    private final String icon;

    TaskStatus(String label, String icon) {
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
