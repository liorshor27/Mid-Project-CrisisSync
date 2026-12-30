package client.model;

/** One line of a task's resource package: what is needed, and who or what was reserved for it. */
public class Requirement {

    private final ResourceKind kind;
    private ResourceItem resource;
    private boolean waived;
    private String lostName;

    public Requirement(ResourceKind kind) {
        this.kind = kind;
    }

    public ResourceKind getKind() {
        return kind;
    }

    public ResourceItem getResource() {
        return resource;
    }

    public void setResource(ResourceItem resource) {
        this.resource = resource;
    }

    public boolean isWaived() {
        return waived;
    }

    public void setWaived(boolean waived) {
        this.waived = waived;
    }

    public String getLostName() {
        return lostName;
    }

    public void setLostName(String lostName) {
        this.lostName = lostName;
    }
}
