package client.boundary;

import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.scene.Node;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;

import java.util.function.Function;

/** Tables that look and sort the same way on all the screens. */
final class Tables {

    private static final String SCALE = "text-scale";
    private static final double SCROLL_BAR = 16;

    private Tables() {
    }

    static <T> TableView<T> create(String name, String emptyText) {
        TableView<T> table = new TableView<>();
        table.widthProperty().addListener((o, old, width) -> fitColumns(table));
        table.setPlaceholder(Ui.label(emptyText));
        table.setAccessibleText(name);
        return table;
    }

    /** Call after the text size changed. */
    static void setTextScale(TableView<?> table, double scale) {
        table.getProperties().put(SCALE, scale);
        fitColumns(table);
    }

    /** Wide enough: the columns fill the table. Too narrow: they keep a readable width and the table scrolls sideways. */
    private static void fitColumns(TableView<?> table) {
        double scale = (Double) table.getProperties().getOrDefault(SCALE, 1.0);
        double needed = 0;
        for (TableColumn<?, ?> column : table.getColumns()) {
            needed += (Double) column.getUserData() * scale;
        }
        boolean fits = needed + SCROLL_BAR <= table.getWidth();
        table.setColumnResizePolicy(fits ? TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN
                : TableView.UNCONSTRAINED_RESIZE_POLICY);
        for (TableColumn<?, ?> column : table.getColumns()) {
            column.setMinWidth((Double) column.getUserData() * scale);
            if (!fits) {
                column.setPrefWidth(column.getMinWidth());
            }
        }
    }

    /** A column that is sorted by its value (numbers as numbers) and shows it as text. */
    static <T, V> TableColumn<T, V> column(String title, double width, Function<T, V> value) {
        TableColumn<T, V> column = new TableColumn<>(title);
        column.setPrefWidth(width);
        column.setUserData(width); // the smallest width in which its content can be read
        column.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(value.apply(cell.getValue())));
        return column;
    }

    /** A column with an icon, a status or another node in every cell. It is still sorted by its text. */
    static <T> TableColumn<T, String> nodeColumn(String title, double width, Function<T, String> sortText,
                                                 Function<T, Node> content) {
        TableColumn<T, String> column = column(title, width, sortText);
        column.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(String text, boolean empty) {
                super.updateItem(text, empty);
                T row = empty || getTableRow() == null ? null : getTableRow().getItem();
                setGraphic(row == null ? null : content.apply(row));
                setAccessibleText(text);
            }
        });
        return column;
    }
}
