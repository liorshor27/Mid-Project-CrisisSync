package client.boundary;

/** Chooses the screen of the user who signed in, by the role. */
final class RoleScreens {

    private RoleScreens() {
    }

    static RoleScreen create(ClientWindow window) {
        return switch (window.getUser().getRole()) {
            case DISPATCHER -> new DispatcherScreen(window);
            case FIELD_COMMANDER -> new FieldCommanderScreen(window);
            case FIELD_CREW_MEMBER -> new CrewMemberScreen(window);
            case LOGISTICS_OFFICER -> new ResourceManagementScreen(window);
            case SYSTEM_ADMINISTRATOR -> new AdminScreen(window);
        };
    }
}
