package com.parkingflow.parkingflow.soap.service;

import jakarta.jws.WebMethod;
import jakarta.jws.WebParam;
import jakarta.jws.WebResult;
import jakarta.jws.WebService;
import jakarta.jws.soap.SOAPBinding;
import com.parkingflow.parkingflow.soap.SoapNs;
import com.parkingflow.parkingflow.soap.fault.ParkingRuleFault;
import com.parkingflow.parkingflow.soap.model.BillingSummary;
import com.parkingflow.parkingflow.soap.model.TicketInfo;

/** Service Endpoint Interface = the WSDL contract (portType). */
@WebService(name = "ParkingServicePortType", targetNamespace = SoapNs.NS)
@SOAPBinding(style = SOAPBinding.Style.DOCUMENT, use = SOAPBinding.Use.LITERAL,
             parameterStyle = SOAPBinding.ParameterStyle.WRAPPED)
public interface ParkingService {

    /** Registers a vehicle entry. Fails with ParkingRuleFault if the spot is not AVAILABLE. */
    @WebMethod(operationName = "registerEntry")
    @WebResult(name = "ticket")
    TicketInfo registerEntry(
            @WebParam(name = "licensePlate") String licensePlate,
            @WebParam(name = "spotCode") String spotCode,
            @WebParam(name = "entryIsoDate") String entryIsoDate) throws ParkingRuleFault;

    /** Closes an OPEN ticket and computes the fee (ceil to next hour, -20% for subscribers). */
    @WebMethod(operationName = "calculateExitFee")
    @WebResult(name = "billingSummary")
    BillingSummary calculateExitFee(
            @WebParam(name = "ticketId") Long ticketId,
            @WebParam(name = "exitIsoDate") String exitIsoDate) throws ParkingRuleFault;
}
