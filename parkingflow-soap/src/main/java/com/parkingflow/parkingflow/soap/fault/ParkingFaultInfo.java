package com.parkingflow.parkingflow.soap.fault;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlType;

/** Fault bean: the XML payload carried in the &lt;detail&gt; of the SOAP Fault. */
@XmlAccessorType(XmlAccessType.FIELD)
@XmlType(name = "ParkingFaultInfo", propOrder = {"code", "detail"})
public class ParkingFaultInfo {
    private String code;
    private String detail;

    public ParkingFaultInfo() { }
    public ParkingFaultInfo(String code, String detail) { this.code = code; this.detail = detail; }

    public String getCode() { return code; }
    public String getDetail() { return detail; }
}
