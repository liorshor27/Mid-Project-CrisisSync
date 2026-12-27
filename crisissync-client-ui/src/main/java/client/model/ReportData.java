package client.model;

import java.time.LocalDateTime;
import java.util.List;

/** A generated report, ready to draw. A report type that has the same shape needs no new screen code. */
public record ReportData(LocalDateTime generatedAt, boolean onRequest, String explanation, List<Section> sections) {

    /** One table of bars. countTitle is null when the rows have no count. */
    public record Section(String title, String nameTitle, String valueTitle, String countTitle, List<Row> rows) {
    }

    /** One bar: share is its length from 0 to 1, and value is the exact text beside it. */
    public record Row(String icon, String name, double share, String value, String count) {
    }

}
