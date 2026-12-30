package common.entity;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

import java.io.Serial;

/**
 * A crew member. Mapped by Hibernate to the table crisissync.CrewMember;
 * the id, the status and the location are in the table Resource (see Resource).
 */
@Entity
@DiscriminatorValue("CREW_MEMBER")
public class CrewMember extends Resource {

    // Ensures compatibility during object serialization/deserialization across versions
    @Serial
    private static final long serialVersionUID = 1L;

    @Column(name = "name")
    private String name;
    @Enumerated(EnumType.STRING)
    @Column(name = "crew_role")
    private CrewRole crewRole;

    // Required by Hibernate
    protected CrewMember() {
    }

    public CrewMember(int resourceId, Location currentLocation, ResourceStatus status,
                      String name, CrewRole crewRole) {
        super(resourceId, currentLocation, status);
        this.name = name;
        this.crewRole = crewRole;
    }

    public String getName() {
        return name;
    }

    public CrewRole getCrewRole() {
        return crewRole;
    }

    @Override
    public String toString() {
        return "CrewMember{id=" + getResourceId() + ", name=" + name + ", role=" + crewRole
                + ", status=" + getStatus() + "}";
    }
}
