package client.model;

import java.util.List;

/** The result of checking a data file, before anything is loaded. */
public record LoadPreview(String fileName, boolean readable, List<Row> rows) {

    /** One row of the file. error is empty when the row can be loaded. */
    public record Row(int line, String kind, String name, String type, String station, String username, String error) {
        public boolean isValid() {
            return error.isEmpty();
        }
    }

    public List<Row> validRows() {
        return rows.stream().filter(Row::isValid).toList();
    }

    public List<Row> invalidRows() {
        return rows.stream().filter(r -> !r.isValid()).toList();
    }

}
