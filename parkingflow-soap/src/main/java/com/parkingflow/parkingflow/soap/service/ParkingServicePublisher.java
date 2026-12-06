package com.parkingflow.parkingflow.soap.service;

import jakarta.xml.ws.Endpoint;
import com.parkingflow.parkingflow.core.Jpa;

import java.util.concurrent.CountDownLatch;

/**
 * Service life cycle: publication step.
 * Endpoint.publish() starts the embedded HTTP server and exposes the WSDL at ?wsdl.
 */
public class ParkingServicePublisher {

    public static final String DEFAULT_URL = "http://localhost:8081/parkingflow/ParkingService";

    public static void main(String[] args) throws InterruptedException {
        String url = args.length > 0 ? args[0] : System.getProperty("soap.url", DEFAULT_URL);
        Endpoint endpoint = Endpoint.publish(url, new ParkingServiceImpl());

        System.out.println("ParkingFlow SOAP service published.");
        System.out.println("  Endpoint : " + url);
        System.out.println("  WSDL     : " + url + "?wsdl");
        System.out.println("  Press Ctrl+C to stop.");

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            endpoint.stop();
            Jpa.close();
        }));
        new CountDownLatch(1).await();   // keep the JVM alive
    }
}
