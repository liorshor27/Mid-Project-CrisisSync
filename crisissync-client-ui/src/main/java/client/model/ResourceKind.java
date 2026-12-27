package client.model;

import java.util.Arrays;
import java.util.List;

/** The closed lists of crew roles and equipment types that a task can require. */
public enum ResourceKind {
    FIELD_COMMANDER("Field Commander", "flag", true),
    PARAMEDIC("Paramedic", "medic", true),
    HEAVY_EQUIPMENT_OPERATOR("Heavy Equipment Operator", "wrench", true),
    FIREFIGHTER("Firefighter", "fire", true),
    HAZMAT_SPECIALIST("Hazmat Specialist", "flask", true),
    RESCUER("Rescuer", "ring", true),
    AMBULANCE("Ambulance", "ambulance", false),
    FIRE_TRUCK("Fire Truck", "firetruck", false),
    BULLDOZER("Bulldozer", "bulldozer", false),
    DECONTAMINATION_TENT("Decontamination Tent", "tent", false),
    GENERATOR("Generator", "bolt", false);

    private final String label;
    private final String icon;
    private final boolean crew;

    ResourceKind(String label, String icon, boolean crew) {
        this.label = label;
        this.icon = icon;
        this.crew = crew;
    }

    /** The kinds of people (crew = true) or of equipment (crew = false). */
    public static List<ResourceKind> of(boolean crew) {
        return Arrays.stream(values()).filter(k -> k.crew == crew).toList();
    }

    public String getLabel() {
        return label;
    }

    public String getIcon() {
        return icon;
    }

    /** True for a person, false for an equipment item. */
    public boolean isCrew() {
        return crew;
    }
}
