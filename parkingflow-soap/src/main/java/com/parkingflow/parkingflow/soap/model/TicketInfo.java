package com.parkingflow.parkingflow.soap.model;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlRootElement;
import jakarta.xml.bind.annotation.XmlType;

/** Business object returned by registerEntry (marshalled to XML by JAXB). */
@XmlRootElement(name = "ticketInfo")
@XmlAccessorType(XmlAccessType.FIELD)
@XmlType(name = "TicketInfo", propOrder = {"ticketId", "licensePlate", "spotCode", "entryTime", "status"})
public class TicketInfo {
    private long ticketId;
    private String licensePlate;
    private String spotCode;
    private String entryTime;
    private String status;

    public TicketInfo() { }

    public TicketInfo(long ticketId, String licensePlate, String spotCode, String entryTime, String status) {
        this.ticketId = ticketId;
        this.licensePlate = licensePlate;
        this.spotCode = spotCode;
        this.entryTime = entryTime;
        this.status = status;
    }

    public long getTicketId() { return ticketId; }
    public String getLicensePlate() { return licensePlate; }
    public String getSpotCode() { return spotCode; }
    public String getEntryTime() { return entryTime; }
    public String getStatus() { return status; }
}
