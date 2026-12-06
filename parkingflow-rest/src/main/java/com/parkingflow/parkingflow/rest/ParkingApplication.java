package com.parkingflow.parkingflow.rest;

import jakarta.ws.rs.ApplicationPath;
import org.glassfish.jersey.server.ResourceConfig;

/** Base URI: /parkingflow-rest/api  (Tomcat 10 picks this up without web.xml). */
@ApplicationPath("/api")
public class ParkingApplication extends ResourceConfig {
    public ParkingApplication() {
        packages("com.parkingflow.parkingflow.rest");
    }
}
