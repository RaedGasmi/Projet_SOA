package com.parkingflow.parkingflow.fx;

import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import org.w3c.dom.Document;
import com.parkingflow.parkingflow.xml.ParkingReportTool;
import com.parkingflow.parkingflow.xml.ParkingReportTool.ValidationResult;
import com.parkingflow.parkingflow.xml.ParkingReportTool.XPathQuery;

import java.io.File;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** Tab 3 - XSD validation and XPath queries on parking-report.xml (JAXP, no server needed). */
public class XmlTab extends Tab {

    private final ParkingReportTool tool = new ParkingReportTool();
    private final URL xsd = ParkingReportTool.class.getResource("/parking-report.xsd");

    private URL currentXml = ParkingReportTool.class.getResource("/parking-report.xml");

    private final Label source = new Label();
    private final TextArea xmlView = new TextArea();
    private final Label validationLabel = new Label("Not validated yet");
    private final ListView<String> validationMessages = new ListView<>();
    private final ComboBox<XPathQuery> predefined = new ComboBox<>(FXCollections.observableArrayList(ParkingReportTool.PREDEFINED));
    private final TextField expression = new TextField();
    private final ListView<String> results = new ListView<>();
    private final Label xpathStatus = new Label();

    public XmlTab() {
        super("3. XML / XSD / XPath");
        setClosable(false);

        // ---- source selection
        Button sample = new Button("Valid sample");
        sample.setOnAction(e -> load(ParkingReportTool.class.getResource("/parking-report.xml")));
        Button invalid = new Button("Invalid sample (4 errors)");
        invalid.setOnAction(e -> load(ParkingReportTool.class.getResource("/parking-report-invalid.xml")));
        Button browse = new Button("Open XML file...");
        browse.setOnAction(e -> {
            FileChooser fc = new FileChooser();
            fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("XML", "*.xml"));
            File f = fc.showOpenDialog(getTabPane().getScene().getWindow());
            if (f != null) {
                try { load(f.toURI().toURL()); } catch (Exception ex) { validationLabel.setText(ex.getMessage()); }
            }
        });

        xmlView.setEditable(false);
        xmlView.setStyle("-fx-font-family: monospace;");
        VBox.setVgrow(xmlView, Priority.ALWAYS);

        VBox left = new VBox(8, new HBox(8, sample, invalid, browse), source, xmlView);
        left.setPrefWidth(560);

        // ---- validation
        Button validate = new Button("Validate against parking-report.xsd");
        validate.setOnAction(e -> validateNow());
        validationLabel.setStyle("-fx-font-weight: bold;");
        validationMessages.setPrefHeight(170);

        // ---- XPath
        predefined.setPromptText("Predefined queries");
        predefined.setPrefWidth(340);
        predefined.setOnAction(e -> {
            if (predefined.getValue() != null) expression.setText(predefined.getValue().expression());
        });
        expression.setPromptText("XPath, prefix pf: = http://parkingflow.tn/report   e.g. //pf:spot[pf:type='VIP']/pf:code");
        Button run = new Button("Run XPath");
        run.setOnAction(e -> runXPath());
        expression.setOnAction(e -> runXPath());
        xpathStatus.setWrapText(true);

        VBox right = new VBox(8,
                new Label("XSD validation (types, patterns, enumerations, minInclusive, key/keyref)"),
                validate, validationLabel, validationMessages,
                new Separator(),
                new Label("XPath queries"),
                predefined, expression, run, xpathStatus, results);
        VBox.setVgrow(results, Priority.ALWAYS);
        right.setPrefWidth(540);

        HBox root = new HBox(14, left, right);
        root.setPadding(new Insets(12));
        HBox.setHgrow(left, Priority.ALWAYS);
        setContent(root);

        load(currentXml);
    }

    private void load(URL xml) {
        currentXml = xml;
        source.setText("Source: " + xml);
        try {
            xmlView.setText(new String(xml.openStream().readAllBytes(), StandardCharsets.UTF_8));
        } catch (Exception e) {
            xmlView.setText("Cannot read file: " + e.getMessage());
        }
        validationLabel.setText("Not validated yet");
        validationLabel.setStyle("-fx-font-weight: bold;");
        validationMessages.getItems().clear();
        results.getItems().clear();
        xpathStatus.setText("");
    }

    private void validateNow() {
        ValidationResult r = tool.validate(currentXml, xsd);
        validationMessages.setItems(FXCollections.observableArrayList(r.messages()));
        if (r.valid()) {
            validationLabel.setText("VALID - the document conforms to the schema");
            validationLabel.setStyle("-fx-font-weight: bold; -fx-text-fill: #1b7f3b;");
        } else {
            validationLabel.setText("INVALID - " + r.messages().size() + " error(s)");
            validationLabel.setStyle("-fx-font-weight: bold; -fx-text-fill: #b00020;");
        }
    }

    private void runXPath() {
        String expr = expression.getText().trim();
        if (expr.isEmpty()) { xpathStatus.setText("Type or choose an XPath expression"); return; }
        try {
            Document doc = tool.parse(currentXml);
            XPathQuery known = ParkingReportTool.PREDEFINED.stream()
                    .filter(q -> q.expression().equals(expr)).findFirst().orElse(null);
            List<String> out = known != null ? tool.evaluate(doc, known) : tool.evaluateFree(doc, expr);
            results.setItems(FXCollections.observableArrayList(out));
            xpathStatus.setText(out.size() + " result(s)");
            xpathStatus.setStyle("-fx-text-fill: #1b7f3b;");
        } catch (Exception e) {
            results.getItems().clear();
            xpathStatus.setText("XPath error: " + e.getMessage());
            xpathStatus.setStyle("-fx-text-fill: #b00020;");
        }
    }
}
