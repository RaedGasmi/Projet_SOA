package com.parkingflow.parkingflow.soap.model;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlRootElement;
import jakarta.xml.bind.annotation.XmlType;

import java.math.BigDecimal;

/** Business object returned by calculateExitFee (marshalled to XML by JAXB). */
@XmlRootElement(name = "billingSummary")
@XmlAccessorType(XmlAccessType.FIELD)
@XmlType(name = "BillingSummary", propOrder = {"ticketId", "licensePlate", "spotCode", "entryTime", "exitTime",
        "billedHours", "hourlyRate", "grossAmount", "discountRate", "discountAmount", "totalAmount", "currency"})
public class BillingSummary {
    private long ticketId;
    private String licensePlate;
    private String spotCode;
    private String entryTime;
    private String exitTime;
    private int billedHours;
    private BigDecimal hourlyRate;
    private BigDecimal grossAmount;
    private BigDecimal discountRate;
    private BigDecimal discountAmount;
    private BigDecimal totalAmount;
    private String currency;

    public BillingSummary() { }

    public BillingSummary(long ticketId, String licensePlate, String spotCode, String entryTime, String exitTime,
                          int billedHours, BigDecimal hourlyRate, BigDecimal grossAmount, BigDecimal discountRate,
                          BigDecimal discountAmount, BigDecimal totalAmount, String currency) {
        this.ticketId = ticketId;
        this.licensePlate = licensePlate;
        this.spotCode = spotCode;
        this.entryTime = entryTime;
        this.exitTime = exitTime;
        this.billedHours = billedHours;
        this.hourlyRate = hourlyRate;
        this.grossAmount = grossAmount;
        this.discountRate = discountRate;
        this.discountAmount = discountAmount;
        this.totalAmount = totalAmount;
        this.currency = currency;
    }

    public long getTicketId() { return ticketId; }
    public String getLicensePlate() { return licensePlate; }
    public String getSpotCode() { return spotCode; }
    public String getEntryTime() { return entryTime; }
    public String getExitTime() { return exitTime; }
    public int getBilledHours() { return billedHours; }
    public BigDecimal getHourlyRate() { return hourlyRate; }
    public BigDecimal getGrossAmount() { return grossAmount; }
    public BigDecimal getDiscountRate() { return discountRate; }
    public BigDecimal getDiscountAmount() { return discountAmount; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public String getCurrency() { return currency; }
}
