package com.parkingflow.parkingflow.fx;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Tab 1 - CRUD of spots and vehicles through the REST API (TableView + raw JSON view). */
public class CrudTab extends Tab {

    private static final String ALL = "(all)";

    private final RestClient rest;
    private final Label status = new Label("Ready");
    private final TextArea json = new TextArea();

    public CrudTab(RestClient rest) {
        super("1. Spots & Vehicles (REST)");
        setClosable(false);
        this.rest = rest;

        json.setEditable(false);
        json.setPrefRowCount(7);
        json.setStyle("-fx-font-family: monospace;");

        EntityPane spots = new EntityPane("Spots  (/spots)", "spots",
                new String[][]{{"ID", "/id"}, {"Code", "/code"}, {"Type", "/type"},
                               {"Hourly rate", "/hourlyRate"}, {"Status", "/status"}},
                List.of(text("code", "A-01", false),
                        combo("type", "STANDARD", "ELECTRIC", "PMR", "VIP"),
                        text("hourlyRate", "2.00", true),
                        combo("status", "AVAILABLE", "OCCUPIED", "MAINTENANCE")),
                new String[][]{{"status", "AVAILABLE", "OCCUPIED", "MAINTENANCE"},
                               {"type", "STANDARD", "ELECTRIC", "PMR", "VIP"}});

        EntityPane vehicles = new EntityPane("Vehicles  (/vehicles)", "vehicles",
                new String[][]{{"ID", "/id"}, {"License plate", "/licensePlate"},
                               {"Type", "/vehicleType"}, {"Subscription", "/hasSubscription"}},
                List.of(text("licensePlate", "123-TUN-4567", false),
                        combo("vehicleType", "CAR", "ELECTRIC_CAR", "MOTORCYCLE"),
                        check("hasSubscription")),
                new String[][]{{"vehicleType", "CAR", "ELECTRIC_CAR", "MOTORCYCLE"},
                               {"hasSubscription", "true", "false"}});

        status.setWrapText(true);
        VBox root = new VBox(10, spots, vehicles, new Label("Last response (JSON)"), json, status);
        root.setPadding(new Insets(10));
        VBox.setVgrow(spots, Priority.ALWAYS);
        VBox.setVgrow(vehicles, Priority.ALWAYS);
        setContent(root);

        spots.reload();
        vehicles.reload();
    }

    // ------------------------------------------------------------------ status / calls
    private void setStatus(boolean ok, String text) {
        status.setText(text);
        status.setStyle("-fx-text-fill: " + (ok ? "#1b7f3b" : "#b00020") + "; -fx-font-weight: bold;");
    }

    private void show(String method, String path, RestClient.Reply r) {
        json.setText(rest.pretty(r.body()));
        if (r.ok()) {
            setStatus(true, method + " " + path + "  ->  HTTP " + r.status());
        } else {
            setStatus(false, method + " " + path + "  ->  HTTP " + r.status() + " : " + rest.errorMessage(r));
        }
    }

    private void call(String method, String path, ObjectNode body, Runnable afterOk) {
        Async.run(() -> rest.send(method, path, body == null ? null : rest.mapper().writeValueAsString(body)),
                reply -> {
                    show(method, path, reply);
                    if (reply.ok() && afterOk != null) afterOk.run();
                },
                err -> setStatus(false, method + " " + path + "  ->  " + err.getMessage()
                        + "   (is Tomcat running and the WAR deployed?)"));
    }

    // ------------------------------------------------------------------ form fields
    private interface FormField {
        Node node();
        String label();
        void put(ObjectNode o);
        void load(JsonNode n);
        void clear();
    }

    private static FormField text(String name, String prompt, boolean number) {
        TextField tf = new TextField();
        tf.setPromptText(prompt);
        tf.setPrefWidth(120);
        return new FormField() {
            public Node node() { return tf; }
            public String label() { return name; }
            public void put(ObjectNode o) {
                String v = tf.getText().trim();
                if (!number) { o.put(name, v); return; }
                if (v.isEmpty()) { o.putNull(name); return; }
                try { o.put(name, new BigDecimal(v)); } catch (NumberFormatException e) { o.put(name, v); }
            }
            public void load(JsonNode n) { tf.setText(n.path(name).asText("")); }
            public void clear() { tf.clear(); }
        };
    }

    private static FormField combo(String name, String... values) {
        ComboBox<String> cb = new ComboBox<>(FXCollections.observableArrayList(values));
        cb.getSelectionModel().selectFirst();
        return new FormField() {
            public Node node() { return cb; }
            public String label() { return name; }
            public void put(ObjectNode o) { o.put(name, cb.getValue()); }
            public void load(JsonNode n) { cb.setValue(n.path(name).asText()); }
            public void clear() { cb.getSelectionModel().selectFirst(); }
        };
    }

    private static FormField check(String name) {
        CheckBox c = new CheckBox();
        return new FormField() {
            public Node node() { return c; }
            public String label() { return name; }
            public void put(ObjectNode o) { o.put(name, c.isSelected()); }
            public void load(JsonNode n) { c.setSelected(n.path(name).asBoolean(false)); }
            public void clear() { c.setSelected(false); }
        };
    }

    // ------------------------------------------------------------------ one CRUD panel
    private class EntityPane extends VBox {
        private final String path;
        private final TableView<JsonNode> table = new TableView<>();
        private final List<FormField> fields;
        private final Map<String, ComboBox<String>> filters = new LinkedHashMap<>();

        EntityPane(String title, String path, String[][] cols, List<FormField> fields, String[][] filterDefs) {
            super(6);
            this.path = path;
            this.fields = fields;

            Label heading = new Label(title);
            heading.setStyle("-fx-font-weight: bold; -fx-font-size: 14;");

            for (String[] c : cols) {
                TableColumn<JsonNode, String> col = new TableColumn<>(c[0]);
                col.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().at(c[1]).asText()));
                table.getColumns().add(col);
            }
            table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
            table.setPrefHeight(150);
            VBox.setVgrow(table, Priority.ALWAYS);
            table.getSelectionModel().selectedItemProperty().addListener((o, a, row) -> {
                if (row != null) fields.forEach(f -> f.load(row));
            });

            HBox filterBar = new HBox(8, new Label("Filters:"));
            for (String[] fd : filterDefs) {
                List<String> items = new ArrayList<>();
                items.add(ALL);
                for (int i = 1; i < fd.length; i++) items.add(fd[i]);
                ComboBox<String> cb = new ComboBox<>(FXCollections.observableArrayList(items));
                cb.setValue(ALL);
                filters.put(fd[0], cb);
                filterBar.getChildren().addAll(new Label("?" + fd[0] + "="), cb);
            }
            Button refresh = new Button("Refresh / Apply filters");
            refresh.setOnAction(e -> reload());
            filterBar.getChildren().add(refresh);

            HBox form = new HBox(8);
            for (FormField f : fields) form.getChildren().addAll(new Label(f.label()), f.node());

            Button create = new Button("Create (POST)");
            create.setOnAction(e -> call("POST", "/" + path, body(), this::reload));
            Button update = new Button("Update selected (PUT)");
            update.setOnAction(e -> {
                JsonNode sel = table.getSelectionModel().getSelectedItem();
                if (sel == null) { setStatus(false, "Select a row first"); return; }
                call("PUT", "/" + path + "/" + sel.path("id").asLong(), body(), this::reload);
            });
            Button delete = new Button("Delete selected (DELETE)");
            delete.setOnAction(e -> {
                JsonNode sel = table.getSelectionModel().getSelectedItem();
                if (sel == null) { setStatus(false, "Select a row first"); return; }
                long id = sel.path("id").asLong();
                new Alert(Alert.AlertType.CONFIRMATION, "Delete " + path + "/" + id + " ?",
                        ButtonType.YES, ButtonType.NO).showAndWait()
                        .filter(b -> b == ButtonType.YES)
                        .ifPresent(b -> call("DELETE", "/" + path + "/" + id, null, this::reload));
            });
            Button clear = new Button("Clear form");
            clear.setOnAction(e -> { table.getSelectionModel().clearSelection(); fields.forEach(FormField::clear); });

            getChildren().addAll(heading, filterBar, table, form, new HBox(8, create, update, delete, clear));
        }

        private ObjectNode body() {
            ObjectNode o = rest.mapper().createObjectNode();
            fields.forEach(f -> f.put(o));
            return o;
        }

        void reload() {
            String query = filters.entrySet().stream()
                    .filter(e -> e.getValue().getValue() != null && !ALL.equals(e.getValue().getValue()))
                    .map(e -> e.getKey() + "=" + e.getValue().getValue())
                    .collect(Collectors.joining("&"));
            String url = "/" + path + (query.isEmpty() ? "" : "?" + query);
            Async.run(() -> rest.send("GET", url, null),
                    reply -> {
                        show("GET", url, reply);
                        if (reply.ok()) {
                            try {
                                JsonNode arr = rest.mapper().readTree(reply.body());
                                List<JsonNode> rows = new ArrayList<>();
                                arr.forEach(rows::add);
                                table.setItems(FXCollections.observableArrayList(rows));
                            } catch (Exception ex) {
                                setStatus(false, "Cannot parse JSON: " + ex.getMessage());
                            }
                        }
                    },
                    err -> setStatus(false, "GET " + url + "  ->  " + err.getMessage()
                            + "   (is Tomcat running and the WAR deployed?)"));
        }
    }
}
