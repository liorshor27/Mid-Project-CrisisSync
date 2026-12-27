package client.boundary;

import javafx.scene.control.ComboBox;
import javafx.scene.control.Control;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextInputControl;
import javafx.scene.layout.VBox;

/** A field with its name above it, an optional hint, and an error message that appears right below it. */
class FormField extends VBox {

    private final Label errorLabel = Ui.iconLabel("warning", "", "error-text", "small");
    private final Control control;
    private final String hint;

    FormField(String name, Control control) {
        this(name, control, null);
    }

    FormField(String name, Control control, String hint) {
        super(4);
        this.control = control;
        this.hint = hint;
        Label nameLabel = Ui.label(name);
        nameLabel.setLabelFor(control);
        control.setAccessibleText(name);
        control.setAccessibleHelp(hint);
        control.setMaxWidth(Double.MAX_VALUE);
        getStyleClass().add("form-field");
        getChildren().addAll(nameLabel, control);
        if (hint != null) {
            getChildren().add(Ui.label(hint, "muted", "small"));
        }
        getChildren().add(errorLabel);
        setError("");

        // The error disappears as soon as the user starts to fix it
        if (control instanceof TextInputControl text) {
            text.textProperty().addListener((o, a, b) -> setError(""));
        } else if (control instanceof ComboBox<?> box) {
            box.valueProperty().addListener((o, a, b) -> setError(""));
        } else if (control instanceof DatePicker date) {
            date.valueProperty().addListener((o, a, b) -> setError(""));
        }
    }

    /** An empty text removes the error. */
    void setError(String message) {
        boolean invalid = !message.isEmpty();
        errorLabel.setText(message);
        errorLabel.setVisible(invalid);
        errorLabel.setManaged(invalid);
        getStyleClass().remove("invalid");
        if (invalid) {
            getStyleClass().add("invalid");
        }
        control.setAccessibleHelp(invalid ? "Error: " + message : hint);
    }

    /** Shows the message if the value is wrong, and returns whether it is right. */
    boolean check(boolean valid, String message) {
        setError(valid ? "" : message);
        return valid;
    }

    boolean hasError() {
        return !errorLabel.getText().isEmpty();
    }

    Control getControl() {
        return control;
    }

    /** Moves the keyboard to the first field with an error. Returns true when there is none. */
    static boolean allValid(FormField... fields) {
        for (FormField field : fields) {
            if (field.hasError()) {
                field.control.requestFocus();
                return false;
            }
        }
        return true;
    }
}
