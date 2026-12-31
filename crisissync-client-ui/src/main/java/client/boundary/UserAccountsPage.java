package client.boundary;

import client.model.ResourceItem;
import client.model.ResourceKind;
import client.model.UserAccount;
import client.model.UserRole;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.Locale;

/** User accounts. An account is disabled and not deleted, so the event history stays complete. */
class UserAccountsPage implements AdminScreen.AdminPage {

    private static final int MIN_PASSWORD_LENGTH = 8;

    private final ClientWindow window;
    private final TableView<UserAccount> table = Tables.create("User accounts", "No users");
    private final StackPane details = new StackPane();
    private final Button add = Ui.button("add-user", "Add user", "plus", () -> onEditUserClicked(null), "primary");
    private final MainAndSide work = new MainAndSide(table, details, true);
    private final VBox view;

    UserAccountsPage(ClientWindow window) {
        this.window = window;
        table.setId("users");
        table.getColumns().add(Tables.column("Name", 150, UserAccount::getFullName));
        table.getColumns().add(Tables.column("User name", 130, UserAccount::getUsername));
        table.getColumns().add(Tables.column("Role", 190, u -> u.getRole().getLabel()));
        table.getColumns().add(Tables.nodeColumn("Status", 180, u -> status(u).getText(), UserAccountsPage::status));
        table.getSelectionModel().selectedItemProperty().addListener((o, a, b) -> showDetails());
        table.setOnMouseClicked(e -> work.revealSide());
        details.setAlignment(javafx.geometry.Pos.TOP_LEFT);
        view = new VBox(16, Ui.row(10, Ui.label("User accounts", "h1"), Ui.spacer(), add),
                Ui.grow(work));
    }

    private static Label status(UserAccount user) {
        if (!user.isEnabled()) {
            return Ui.iconLabel("cancelled", "Disabled", "strong", "status-problem");
        }
        return user.isPasswordSet() ? Ui.iconLabel("done", "Active", "strong", "status-completed")
                : Ui.iconLabel("warning", "No password yet", "strong", "status-active");
    }

    @Override
    public Node getView() {
        return view;
    }

    @Override
    public boolean fillsWindow() {
        return true;
    }

    @Override
    public void refresh() {
        Tables.setTextScale(table, window.getTextScale());
        work.setWidths(670 * window.getTextScale(), 300 * window.getTextScale());
        table.setMinHeight(300 * window.getTextScale());
        UserAccount selected = table.getSelectionModel().getSelectedItem();
        table.getItems().setAll(window.getService().getUsers());
        table.sort();
        table.refresh();
        if (selected != null) {
            table.getSelectionModel().select(selected);
        }
        add.setDisable(!window.canAct());
        showDetails();
    }

    private void showDetails() {
        UserAccount user = table.getSelectionModel().getSelectedItem();
        VBox card;
        if (user == null) {
            card = Ui.card(Ui.label("Select an account to see its permissions and change it."));
        } else {
            Button edit = Ui.fullWidth(Ui.button("edit-user", "Edit account or role…", null, () -> onEditUserClicked(user)));
            edit.setDisable(!window.canAct());
            card = Ui.card(Ui.heading("h2", "user", user.getFullName()), status(user),
                    new VBox(2, Ui.label(user.getRole().getLabel(), "strong"), Ui.label(user.getRole().getPermissions())), edit);
            if (user == window.getUser()) {
                card.getChildren().add(Ui.label("This is your account, so you can't disable it.", "secondary", "small"));
            } else {
                Button toggle = Ui.fullWidth(Ui.button("toggle-user", user.isEnabled() ? "Disable account" : "Enable account", null,
                        () -> window.run(window.getService().setUserEnabled(window.getUser(), user.getId(), !user.isEnabled())),
                        user.isEnabled() ? "danger" : "primary"));
                toggle.setDisable(!window.canAct());
                card.getChildren().add(toggle);
            }
        }
        card.setMaxHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        ClientWindow.replaceContent(details, card);
    }

    /** user is null for a new account. */
    private void onEditUserClicked(UserAccount user) {
        boolean hasPassword = user != null && user.isPasswordSet();
        TextField fullName = new TextField(user == null ? "" : user.getFullName());
        TextField username = new TextField(user == null ? "" : user.getUsername());
        ComboBox<UserRole> role = Choices.of(List.of(UserRole.values()), UserRole::getLabel, "Choose…");
        ComboBox<ResourceItem> member = Choices.of(List.of(), r -> r.getName() + ", " + r.getKind().getLabel(), "Choose…");
        PasswordField password = new PasswordField();
        Label permissions = Ui.label("", "muted", "small");

        FormField nameField = new FormField("Full name", fullName);
        FormField usernameField = new FormField("User name", username, "Letters and digits, without spaces");
        FormField roleField = new FormField("Role", role);
        FormField memberField = new FormField("Team member", member, "Connects the account to a person in the resource pool");
        FormField passwordField = new FormField(hasPassword ? "New password" : "Password", password,
                "At least " + MIN_PASSWORD_LENGTH + " characters" + (hasPassword ? ". Leave empty to keep the current one." : ""));
        roleField.getChildren().add(2, permissions);

        AppDialog dialog = new AppDialog(window, "user", user == null ? "Add user" : "Edit " + user.getFullName(),
                user == null ? "Add user" : "Save changes", "primary", "Back");

        // The role explains itself, and only commanders and crew members need a team member
        Runnable roleChanged = () -> {
            UserRole chosen = role.getValue();
            permissions.setText(chosen == null ? "" : chosen.getPermissions());
            boolean needed = chosen != null && chosen.needsTeamMember();
            memberField.setVisible(needed);
            memberField.setManaged(needed);
            member.getItems().setAll(needed ? freeTeamMembers(user, chosen) : List.of());
            boolean keeps = needed && user != null && member.getItems().contains(user.getTeamMember());
            member.setValue(keeps ? user.getTeamMember() : null);
        };
        role.valueProperty().addListener((o, a, b) -> {
            roleChanged.run();
            dialog.fitHeight();
        });
        if (user != null) {
            role.setValue(user.getRole());
            role.setDisable(user == window.getUser()); // so there is always an administrator
        } else {
            roleChanged.run();
        }

        dialog.add(nameField, usernameField, roleField, memberField, passwordField).onConfirm(() -> {
            String login = username.getText().trim().toLowerCase(Locale.ROOT);
            boolean memberNeeded = role.getValue() != null && role.getValue().needsTeamMember();
            nameField.check(!fullName.getText().isBlank(), "Enter the full name");
            usernameField.check(login.matches("[a-z0-9]+"), "Enter letters and digits, without spaces");
            roleField.check(role.getValue() != null, "Choose a role");
            memberField.check(!memberNeeded || member.getValue() != null, "Choose the team member");
            passwordField.check(password.getText().length() >= MIN_PASSWORD_LENGTH || hasPassword && password.getText().isEmpty(),
                    "Enter at least " + MIN_PASSWORD_LENGTH + " characters");
            if (!FormField.allValid(nameField, usernameField, roleField, memberField, passwordField)) {
                dialog.fitHeight();
                return;
            }
            window.run(window.getService().saveUser(window.getUser(), user == null ? 0 : user.getId(), fullName.getText().trim(),
                    login, role.getValue(), member.getValue(), password.getText()), result -> {
                if (!result.success()) {
                    usernameField.setError(result.message());
                    dialog.fitHeight();
                    username.requestFocus();
                    return;
                }
                dialog.close();
                window.showResult(result);
                table.getItems().stream().filter(u -> u.getId() == result.createdId()).findFirst()
                        .ifPresent(u -> table.getSelectionModel().select(u));
            });
        }).show();
    }

    /** People who fit the role and have no account yet. */
    private List<ResourceItem> freeTeamMembers(UserAccount user, UserRole role) {
        List<UserAccount> users = window.getService().getUsers();
        return window.getService().getResources().stream().filter(ResourceItem::isCrew)
                .filter(r -> (r.getKind() == ResourceKind.FIELD_COMMANDER) == (role == UserRole.FIELD_COMMANDER))
                .filter(r -> users.stream().noneMatch(u -> u != user && u.getTeamMember() == r)).toList();
    }
}
