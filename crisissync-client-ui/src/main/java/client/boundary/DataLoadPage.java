package client.boundary;

import client.model.LoadPreview;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.TableView;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

/** Loading initial data from a file. The file is checked first, and the user sees what will be loaded and what not. */
class DataLoadPage implements AdminScreen.AdminPage {

    private static final long MAX_FILE_SIZE = 2_000_000;
    private static final String SAMPLE_FILE = "/client/sample.csv";

    private final ClientWindow window;
    private final Button choose = Ui.button("choose-file", "Choose a CSV or JSON file…", null, this::onChooseFileClicked);
    private final Button sample = Ui.button("sample-file", "Use the sample file", null, this::onSampleFileClicked);
    private final StackPane result = new StackPane();
    private final VBox view;
    private LoadPreview preview;

    DataLoadPage(ClientWindow window) {
        this.window = window;
        view = new VBox(14, Ui.label("Load data", "h1"), Ui.label("Add users, people and equipment to the system from a file."),
                Ui.card(Ui.heading("h2", "load", "1. Choose a file"), new FlowPane(10, 8, choose, sample),
                        Ui.label("Columns: kind, name, type, station, username. Kind is crew, equipment or user, "
                                + "and for a user the type is the role.", "muted", "small")), result);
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
        choose.setDisable(!window.canAct());
        sample.setDisable(!window.canAct());
        if (preview == null) {
            result.getChildren().clear();
        } else if (!preview.readable()) {
            result.getChildren().setAll(Ui.box("error", "**" + preview.fileName() + " can't be read.** Check that it is a CSV file "
                    + "with a header row, or a JSON list, with the columns above."));
        } else {
            ClientWindow.replaceContent(result, buildPreview());
        }
    }

    private Node buildPreview() {
        List<LoadPreview.Row> valid = preview.validRows();
        List<LoadPreview.Row> invalid = preview.invalidRows();
        VBox card = Ui.card(Ui.label("2. Check and load " + preview.fileName(), "h2"), Ui.rich("**" + valid.size() + "** "
                + (valid.size() == 1 ? "row is" : "rows are") + " ready to load."
                + (invalid.isEmpty() ? "" : " **" + invalid.size() + "** can't be loaded:")));
        if (!invalid.isEmpty()) {
            VBox errors = new VBox(4);
            for (LoadPreview.Row row : invalid) {
                errors.getChildren().add(Ui.iconLabel("warning", "Line " + row.line() + ", "
                        + (row.name().isEmpty() ? "no name" : row.name()) + ": " + row.error(), "error-text"));
            }
            card.getChildren().addAll(errors,
                    Ui.label("You can load the ready rows now, or fix the file and choose it again.", "secondary"));
        }
        if (!valid.isEmpty()) {
            TableView<LoadPreview.Row> table = Tables.create("Rows to load", "");
            table.getColumns().add(Tables.column("Line", 70, LoadPreview.Row::line));
            table.getColumns().add(Tables.column("Kind", 110, LoadPreview.Row::kind));
            table.getColumns().add(Tables.column("Name", 150, LoadPreview.Row::name));
            table.getColumns().add(Tables.column("Type or role", 190, LoadPreview.Row::type));
            table.getColumns().add(Tables.column("Station", 110, LoadPreview.Row::station));
            Tables.setTextScale(table, window.getTextScale());
            table.getItems().setAll(valid);
            table.setPrefHeight(Math.min(valid.size() + 1.7, 9) * 44 * window.getTextScale());
            table.setMinHeight(table.getPrefHeight());
            card.getChildren().add(table);
        }
        Button load = Ui.button("load-rows", "Load " + valid.size() + (valid.size() == 1 ? " row" : " rows"), null,
                this::onLoadInitialDataClicked, "primary");
        load.setDisable(valid.isEmpty() || !window.canAct());
        card.getChildren().add(Ui.row(10, load, Ui.button("clear-file", "Clear", null, () -> {
            preview = null;
            refresh();
        })));
        return card;
    }

    private void onChooseFileClicked() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Choose a data file");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV or JSON", "*.csv", "*.json"));
        File file = chooser.showOpenDialog(window.getStage());
        if (file != null) {
            checkFile(file);
        }
    }

    void checkFile(File file) {
        window.clearMessage();
        try {
            preview = file.length() > MAX_FILE_SIZE ? new LoadPreview(file.getName(), false, List.of())
                    : window.getService().checkDataFile(file.getName(), Files.readString(file.toPath()));
        } catch (IOException e) {
            preview = new LoadPreview(file.getName(), false, List.of()); // also when it is not a text file
        }
        refresh();
    }

    private void onSampleFileClicked() {
        window.clearMessage();
        try (var stream = DataLoadPage.class.getResourceAsStream(SAMPLE_FILE)) {
            preview = window.getService().checkDataFile("sample.csv", new String(stream.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            preview = new LoadPreview("sample.csv", false, List.of());
        }
        refresh();
    }

    public void onLoadInitialDataClicked() {
        window.run(window.getService().loadInitialData(window.getUser(), preview), answer -> {
            preview = null;
            window.showResult(answer);
        });
    }
}
