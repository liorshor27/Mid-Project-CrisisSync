package client.boundary;

import client.model.ReportData;
import client.model.ReportType;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;

/**
 * The monthly reports. The last month is already chosen, and only months that have ended can be chosen.
 * Every report is drawn by the same code from ReportData, so a new report type needs no change here.
 */
public class ReportScreen implements AdminScreen.AdminPage {

    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH);
    private static final int MONTHS_BACK = 12;

    private final ClientWindow window;
    private final ComboBox<ReportType> typeBox = Choices.of(List.of(ReportType.values()), ReportType::getLabel, "");
    private final ComboBox<YearMonth> monthBox;
    private final StackPane report = new StackPane();
    private final VBox view;

    ReportScreen(ClientWindow window) {
        this.window = window;
        monthBox = Choices.of(IntStream.rangeClosed(1, MONTHS_BACK).mapToObj(YearMonth.now()::minusMonths).toList(),
                m -> m.format(MONTH), "");
        typeBox.setValue(ReportType.SLA);
        monthBox.getSelectionModel().selectFirst();
        typeBox.valueProperty().addListener((o, a, b) -> onSelectionChanged());
        monthBox.valueProperty().addListener((o, a, b) -> onSelectionChanged());
        FormField typeField = new FormField("Report", typeBox);
        FormField monthField = new FormField("Month", monthBox);
        WrapRow fields = new WrapRow(230, 12, typeField, monthField);
        fields.setMaxWidth(640);
        view = new VBox(14, Ui.label("Reports", "h1"), fields, report);
    }

    private void onSelectionChanged() {
        window.clearMessage();
        refresh();
    }

    @Override
    public Node getView() {
        return view;
    }

    @Override
    public boolean fillsWindow() {
        return false;
    }

    @Override
    public void refresh() {
        ReportType type = typeBox.getValue();
        YearMonth month = monthBox.getValue();
        ReportData data = window.getService().getReport(type, month);
        VBox card = Ui.card(Ui.heading("h2", "chart", type.getLabel() + ", " + month.format(MONTH)));
        if (data == null) {
            Button generate = Ui.button("generate", "Generate report", null, this::onRequestReportClicked, "primary");
            generate.setDisable(!window.canAct());
            card.getChildren().addAll(Ui.label("This report has not been generated yet."), generate);
        } else {
            card.getChildren().add(Ui.label("Generated " + (data.onRequest() ? "on request" : "automatically") + " on "
                    + Ui.dateTime(data.generatedAt()) + ". Read-only.", "secondary", "small"));
            if (data.sections().isEmpty()) {
                card.getChildren().add(Ui.box("info", type.getEmptyText()));
            } else {
                card.getChildren().add(Ui.label(data.explanation()));
                data.sections().forEach(section -> card.getChildren().add(buildChart(section)));
            }
        }
        ClientWindow.replaceContent(report, card);
    }

    public void onRequestReportClicked() {
        window.run(window.getService().requestReport(window.getUser(), typeBox.getValue(), monthBox.getValue()));
    }

    /** Horizontal bars, with the exact value beside each one. */
    private static Node buildChart(ReportData.Section section) {
        boolean counts = section.countTitle() != null;
        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.getColumnConstraints().addAll(percent(32), percent(counts ? 52 : 68));
        if (counts) {
            grid.getColumnConstraints().add(percent(16));
        }
        grid.addRow(0, cell(Ui.label(section.nameTitle(), "strong", "secondary"), true),
                cell(Ui.label(section.valueTitle(), "strong", "secondary"), true));
        if (counts) {
            grid.add(cell(Ui.label(section.countTitle(), "strong", "secondary"), true), 2, 0);
        }
        int row = 1;
        for (ReportData.Row line : section.rows()) {
            Label value = Ui.label(line.value(), "strong");
            value.setMinWidth(Region.USE_PREF_SIZE);
            Region bar = Ui.styled(new Region(), "bar");
            HBox barLine = Ui.row(10, bar, value);
            // The longest bar leaves room for its value
            bar.prefWidthProperty().bind(barLine.widthProperty().multiply(line.share() * 0.8));
            bar.setMinWidth(3);
            barLine.setMinWidth(0);
            barLine.setPrefWidth(100);
            grid.addRow(row, cell(Ui.iconLabel(line.icon(), line.name()), false), cell(barLine, false));
            if (counts) {
                grid.add(cell(Ui.label(line.count(), "secondary"), false), 2, row);
            }
            row++;
        }
        VBox box = new VBox(8);
        if (section.title() != null) {
            box.getChildren().add(Ui.label(section.title(), "strong"));
        }
        box.getChildren().add(grid);
        return box;
    }

    private static Node cell(Region content, boolean header) {
        HBox cell = new HBox(Ui.grow(content));
        content.setMaxWidth(Double.MAX_VALUE);
        cell.setAlignment(Pos.CENTER_LEFT);
        cell.setStyle("-fx-padding: 0.45em 0; -fx-border-width: 0 0 1 0; -fx-border-color: transparent transparent "
                + (header ? "-border-strong" : "-border-subtle") + " transparent;");
        return cell;
    }

    private static ColumnConstraints percent(double width) {
        ColumnConstraints column = new ColumnConstraints();
        column.setPercentWidth(width);
        return column;
    }
}
