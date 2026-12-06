package com.parkingflow.parkingflow.soap.fault;

import jakarta.xml.ws.WebFault;
import com.parkingflow.parkingflow.soap.SoapNs;

/** Typed business error, mapped to a SOAP Fault by JAX-WS. */
@WebFault(name = "ParkingRuleFault", targetNamespace = SoapNs.NS)
public class ParkingRuleFault extends Exception {
    private final ParkingFaultInfo faultInfo;

    public ParkingRuleFault(String message, ParkingFaultInfo faultInfo) {
        super(message);
        this.faultInfo = faultInfo;
    }

    public ParkingRuleFault(String message, ParkingFaultInfo faultInfo, Throwable cause) {
        super(message, cause);
        this.faultInfo = faultInfo;
    }

    public ParkingFaultInfo getFaultInfo() { return faultInfo; }
}
