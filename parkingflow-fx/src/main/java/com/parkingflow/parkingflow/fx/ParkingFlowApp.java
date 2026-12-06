package com.parkingflow.parkingflow.fx;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.stage.Stage;

/** ParkingFlow desktop client: REST (tab 1), SOAP proxy (tab 2), XML/XSD/XPath (tab 3). */
public class ParkingFlowApp extends Application {

    static final String REST_URL = cfg("rest.url", "REST_URL", "http://localhost:8080/parkingflow-rest/api");
    static final String SOAP_URL = cfg("soap.url", "SOAP_URL", "http://localhost:8081/parkingflow/ParkingService");

    /** system property, else environment variable, else default. */
    private static String cfg(String prop, String env, String def) {
        String v = System.getProperty(prop);
        if (v == null || v.isBlank()) v = System.getenv(env);
        return (v == null || v.isBlank()) ? def : v;
    }

    @Override
    public void start(Stage stage) {
        RestClient rest = new RestClient(REST_URL);
        SoapClient soap = new SoapClient(SOAP_URL);

        TabPane tabs = new TabPane();
        Tab crud = new CrudTab(rest);
        Tab gate = new GateTab(soap, rest);
        Tab xml = new XmlTab();
        tabs.getTabs().addAll(crud, gate, xml);

        stage.setTitle("ParkingFlow - REST: " + REST_URL + "  |  SOAP: " + SOAP_URL);
        stage.setScene(new Scene(tabs, 1150, 780));
        stage.show();
    }

    public static void main(String[] args) { launch(args); }
}
