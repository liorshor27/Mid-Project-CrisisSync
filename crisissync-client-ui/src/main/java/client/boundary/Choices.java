package client.boundary;

import javafx.scene.control.ComboBox;
import javafx.scene.control.ListCell;
import javafx.util.StringConverter;

import java.util.List;
import java.util.function.Function;

/** Lists to choose from, that show a readable name for each value. */
final class Choices {

    private Choices() {
    }

    /** prompt is shown while nothing is chosen. */
    static <T> ComboBox<T> of(List<T> values, Function<T, String> name, String prompt) {
        ComboBox<T> box = new ComboBox<>();
        box.setConverter(new StringConverter<>() {
            @Override
            public String toString(T value) {
                return value == null ? "" : name.apply(value);
            }

            @Override
            public T fromString(String text) {
                return null; // the user can only choose, not type
            }
        });
        box.setButtonCell(new ListCell<>() {
            @Override
            protected void updateItem(T value, boolean empty) {
                super.updateItem(value, empty);
                setText(empty || value == null ? prompt : name.apply(value));
            }
        });
        box.setPromptText(prompt);
        box.getItems().setAll(values);
        box.setMaxWidth(Double.MAX_VALUE);
        return box;
    }

    /** A filter: the first choice, "All", means that nothing is filtered and is stored as null. */
    static <T> ComboBox<T> filter(List<T> values, Function<T, String> name) {
        ComboBox<T> box = of(values, v -> v == null ? "All" : name.apply(v), "All");
        box.setConverter(new StringConverter<>() {
            @Override
            public String toString(T value) {
                return value == null ? "All" : name.apply(value);
            }

            @Override
            public T fromString(String text) {
                return null;
            }
        });
        box.getItems().addFirst(null);
        box.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(T value, boolean empty) {
                super.updateItem(value, empty);
                setText(empty ? null : value == null ? "All" : name.apply(value));
            }
        });
        return box;
    }
}
