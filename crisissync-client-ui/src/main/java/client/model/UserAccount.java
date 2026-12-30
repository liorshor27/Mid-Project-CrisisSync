package client.model;

/** A user account. A null password means that the user cannot sign in yet. */
public class UserAccount {

    private final int id;
    private String fullName;
    private String username;
    private UserRole role;
    private ResourceItem teamMember;
    private boolean enabled = true;
    private boolean passwordSet;

    public UserAccount(int id, String fullName, String username, UserRole role) {
        this.id = id;
        this.fullName = fullName;
        this.username = username;
        this.role = role;
    }

    public int getId() {
        return id;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public UserRole getRole() {
        return role;
    }

    public void setRole(UserRole role) {
        this.role = role;
    }

    public ResourceItem getTeamMember() {
        return teamMember;
    }

    public void setTeamMember(ResourceItem teamMember) {
        this.teamMember = teamMember;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isPasswordSet() {
        return passwordSet;
    }

    public void setPasswordSet(boolean passwordSet) {
        this.passwordSet = passwordSet;
    }
}
