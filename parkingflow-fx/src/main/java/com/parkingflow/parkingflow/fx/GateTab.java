package com.parkingflow.parkingflow.fx;

import com.fasterxml.jackson.databind.JsonNode;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import com.parkingflow.parkingflow.client.soap.BillingSummary;
import com.parkingflow.parkingflow.client.soap.TicketInfo;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Tab 2 - Entry / exit through the SOAP proxy; SOAP Faults are shown as readable messages. */
public class GateTab extends Tab {

    private final SoapClient soap;
    private final RestClient rest;

    private final TextField plate = new TextField("401-TUN-7789");
    private final TextField spot = new TextField("A-02");
    private final TextField entryTime = new TextField(now());
    private final TextField ticketId = new TextField();
    private final TextField exitTime = new TextField(now());

    private final GridPane resultGrid = new GridPane();
    private final Label resultTitle = new Label("Result");
    private final TextArea errorBox = new TextArea();
    private final TableView<JsonNode> openTickets = new TableView<>();

    public GateTab(SoapClient soap, RestClient rest) {
        super("2. Entry / Exit & Fee (SOAP)");
        setClosable(false);
        this.soap = soap;
        this.rest = rest;

        // ---- entry
        Button register = new Button("registerEntry()");
        register.setOnAction(e -> doRegister());
        GridPane entry = form(new String[]{"License plate", "Spot code", "Entry time (ISO)"},
                new TextField[]{plate, spot, entryTime});
        TitledPane entryPane = new TitledPane("Vehicle entry", new VBox(8, entry, register));
        entryPane.setCollapsible(false);

        // ---- exit
        Button calc = new Button("calculateExitFee()");
        calc.setOnAction(e -> doExit());
        GridPane exit = form(new String[]{"Ticket id", "Exit time (ISO)"}, new TextField[]{ticketId, exitTime});
        TitledPane exitPane = new TitledPane("Vehicle exit & billing", new VBox(8, exit, calc));
        exitPane.setCollapsible(false);

        // ---- open tickets (read through REST, to pick a ticket id)
        String[][] cols = {{"Ticket", "/id"}, {"Spot", "/spot/code"}, {"Plate", "/vehicle/licensePlate"},
                           {"Entry", "/entryTime"}};
        for (String[] c : cols) {
            TableColumn<JsonNode, String> col = new TableColumn<>(c[0]);
            col.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().at(c[1]).asText()));
            openTickets.getColumns().add(col);
        }
        openTickets.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        openTickets.getSelectionModel().selectedItemProperty().addListener((o, a, row) -> {
            if (row != null) ticketId.setText(row.path("id").asText());
        });
        Button refresh = new Button("Refresh open tickets (REST)");
        refresh.setOnAction(e -> loadOpenTickets());
        VBox right = new VBox(8, new Label("OPEN tickets - click one to fill the ticket id"), openTickets, refresh);
        VBox.setVgrow(openTickets, Priority.ALWAYS);
        right.setPrefWidth(480);

        VBox left = new VBox(12, entryPane, exitPane);
        left.setPrefWidth(480);

        // ---- result area
        resultGrid.setHgap(14);
        resultGrid.setVgap(4);
        resultTitle.setStyle("-fx-font-weight: bold; -fx-font-size: 14;");
        errorBox.setEditable(false);
        errorBox.setWrapText(true);
        errorBox.setPrefRowCount(3);
        errorBox.setVisible(false);
        errorBox.setManaged(false);
        errorBox.setStyle("-fx-text-fill: #b00020; -fx-control-inner-background: #fdecea;");
        VBox result = new VBox(8, resultTitle, resultGrid, errorBox);

        VBox root = new VBox(12, new HBox(16, left, right), result);
        root.setPadding(new Insets(12));
        setContent(root);

        loadOpenTickets();
    }

    private static String now() { return LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS).toString(); }

    private static GridPane form(String[] labels, TextField[] fields) {
        GridPane g = new GridPane();
        g.setHgap(10);
        g.setVgap(6);
        for (int i = 0; i < labels.length; i++) {
            g.add(new Label(labels[i]), 0, i);
            g.add(fields[i], 1, i);
            fields[i].setPrefWidth(260);
        }
        return g;
    }

    // ------------------------------------------------------------------ SOAP calls
    private void doRegister() {
        clearResult("Calling registerEntry ...");
        Async.run(() -> soap.registerEntry(plate.getText().trim(), spot.getText().trim(), entryTime.getText().trim()),
                (TicketInfo t) -> {
                    Map<String, String> kv = new LinkedHashMap<>();
                    kv.put("Ticket id", String.valueOf(t.getTicketId()));
                    kv.put("License plate", t.getLicensePlate());
                    kv.put("Spot", t.getSpotCode());
                    kv.put("Entry time", t.getEntryTime());
                    kv.put("Status", t.getStatus());
                    showResult("Entry registered", kv);
                    ticketId.setText(String.valueOf(t.getTicketId()));
                    loadOpenTickets();
                },
                this::showFault);
    }

    private void doExit() {
        long id;
        try {
            id = Long.parseLong(ticketId.getText().trim());
        } catch (NumberFormatException e) {
            clearResult("Result");
            showError("Ticket id must be a number");
            return;
        }
        clearResult("Calling calculateExitFee ...");
        Async.run(() -> soap.calculateExitFee(id, exitTime.getText().trim()),
                (BillingSummary b) -> {
                    Map<String, String> kv = new LinkedHashMap<>();
                    kv.put("Ticket id", String.valueOf(b.getTicketId()));
                    kv.put("License plate", b.getLicensePlate());
                    kv.put("Spot", b.getSpotCode());
                    kv.put("Entry time", b.getEntryTime());
                    kv.put("Exit time", b.getExitTime());
                    kv.put("Billed hours", String.valueOf(b.getBilledHours()));
                    kv.put("Hourly rate", b.getHourlyRate() + " " + b.getCurrency());
                    kv.put("Gross amount", b.getGrossAmount() + " " + b.getCurrency());
                    kv.put("Subscriber discount", b.getDiscountRate().multiply(new java.math.BigDecimal("100"))
                            .stripTrailingZeros().toPlainString() + " %  (-" + b.getDiscountAmount() + ")");
                    kv.put("TOTAL TO PAY", b.getTotalAmount() + " " + b.getCurrency());
                    showResult("Billing summary", kv);
                    loadOpenTickets();
                },
                this::showFault);
    }

    private void loadOpenTickets() {
        Async.run(() -> rest.send("GET", "/tickets?status=OPEN", null),
                reply -> {
                    if (!reply.ok()) return;
                    try {
                        List<JsonNode> rows = new ArrayList<>();
                        rest.mapper().readTree(reply.body()).forEach(rows::add);
                        openTickets.setItems(FXCollections.observableArrayList(rows));
                    } catch (Exception ignored) { }
                },
                err -> { /* REST may be offline: the SOAP part still works */ });
    }

    // ------------------------------------------------------------------ display
    private void clearResult(String title) {
        resultTitle.setText(title);
        resultGrid.getChildren().clear();
        errorBox.setVisible(false);
        errorBox.setManaged(false);
    }

    private void showResult(String title, Map<String, String> kv) {
        clearResult(title);
        resultTitle.setStyle("-fx-font-weight: bold; -fx-font-size: 14; -fx-text-fill: #1b7f3b;");
        int row = 0;
        for (Map.Entry<String, String> e : kv.entrySet()) {
            Label k = new Label(e.getKey() + " :");
            k.setStyle("-fx-font-weight: bold;");
            resultGrid.add(k, 0, row);
            resultGrid.add(new Label(e.getValue()), 1, row);
            row++;
        }
    }

    private void showFault(Throwable t) {
        showError(SoapClient.describe(t));
    }

    private void showError(String message) {
        resultGrid.getChildren().clear();
        resultTitle.setText("Error");
        resultTitle.setStyle("-fx-font-weight: bold; -fx-font-size: 14; -fx-text-fill: #b00020;");
        errorBox.setText(message);
        errorBox.setVisible(true);
        errorBox.setManaged(true);
    }
}
