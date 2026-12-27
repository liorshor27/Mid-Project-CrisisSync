package client.model;

/** The monthly reports. A new report needs a new value here and a generator on the server. */
public enum ReportType {
    SLA("Time to complete (SLA)", "No closed events in this month"),
    UTILIZATION("Resource utilization", "No reservations in this month");

    private final String label;
    private final String emptyText;

    ReportType(String label, String emptyText) {
        this.label = label;
        this.emptyText = emptyText;
    }

    public String getLabel() {
        return label;
    }

    /** What to show when the month has no data. */
    public String getEmptyText() {
        return emptyText;
    }
}
