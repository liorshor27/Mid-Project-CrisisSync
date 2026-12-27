package client.model;

/** The closed list of event types. */
public enum EventType {
    BUILDING_COLLAPSE("Building collapse", "building"),
    FIRE("Fire", "fire"),
    ROAD_ACCIDENT("Road accident", "car"),
    HAZMAT_LEAK("Hazmat leak", "flask"),
    NATURAL_DISASTER("Natural disaster", "storm");

    private final String label;
    private final String icon;

    EventType(String label, String icon) {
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
