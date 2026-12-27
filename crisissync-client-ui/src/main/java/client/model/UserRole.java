package client.model;

/** The five kinds of users. Each one has its own screen. */
public enum UserRole {
    DISPATCHER("Dispatcher", "Opens and closes events, builds task trees and reserves resources."),
    FIELD_COMMANDER("Field Commander", "Views the events of tasks they command, and reports completion and faults."),
    FIELD_CREW_MEMBER("Field Crew Member", "Reports shift and readiness, views the assigned task and reports faults."),
    LOGISTICS_OFFICER("Logistics Officer", "Manages equipment status, moves equipment and updates staff availability."),
    SYSTEM_ADMINISTRATOR("System Administrator", "Manages accounts, loads data, and views event history and reports.");

    private final String label;
    private final String permissions;

    UserRole(String label, String permissions) {
        this.label = label;
        this.permissions = permissions;
    }

    public String getLabel() {
        return label;
    }

    public String getPermissions() {
        return permissions;
    }

    /** Commanders and crew members are also people in the resource pool. */
    public boolean needsTeamMember() {
        return this == FIELD_COMMANDER || this == FIELD_CREW_MEMBER;
    }
}
