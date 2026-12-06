package com.parkingflow.parkingflow.soap.service;

import jakarta.jws.WebService;
import jakarta.persistence.EntityManager;
import com.parkingflow.parkingflow.core.Jpa;
import com.parkingflow.parkingflow.core.dao.SpotDao;
import com.parkingflow.parkingflow.core.dao.TicketDao;
import com.parkingflow.parkingflow.core.dao.VehicleDao;
import com.parkingflow.parkingflow.core.model.*;
import com.parkingflow.parkingflow.soap.SoapNs;
import com.parkingflow.parkingflow.soap.fault.ParkingFaultInfo;
import com.parkingflow.parkingflow.soap.fault.ParkingRuleFault;
import com.parkingflow.parkingflow.soap.model.BillingSummary;
import com.parkingflow.parkingflow.soap.model.TicketInfo;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/** Business engine (skeleton side of the contract). */
@WebService(endpointInterface = "com.parkingflow.parkingflow.soap.service.ParkingService",
            serviceName = "ParkingService", portName = "ParkingServicePort",
            targetNamespace = SoapNs.NS)
public class ParkingServiceImpl implements ParkingService {

    private static final BigDecimal SUBSCRIBER_DISCOUNT = new BigDecimal("0.20");
    private static final DateTimeFormatter ISO = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

    /** Thrown inside a transaction to roll back and report a business rule violation. */
    private static final class RuleViolation extends RuntimeException {
        final String code;
        RuleViolation(String code, String message) { super(message, null, false, false); this.code = code; }
    }

    // ------------------------------------------------------------------ registerEntry
    @Override
    public TicketInfo registerEntry(String licensePlate, String spotCode, String entryIsoDate)
            throws ParkingRuleFault {
        try {
            require(licensePlate, "licensePlate");
            require(spotCode, "spotCode");
            LocalDateTime entry = parse(entryIsoDate, "entryIsoDate");
            return Jpa.tx(em -> doRegister(em, licensePlate.trim(), spotCode.trim(), entry));
        } catch (RuleViolation v) {
            throw toFault(v);
        } catch (RuntimeException e) {
            throw internal(e);
        }
    }

    private TicketInfo doRegister(EntityManager em, String plate, String spotCode, LocalDateTime entry) {
        Vehicle vehicle = new VehicleDao(em).findByPlate(plate);
        if (vehicle == null) {
            throw new RuleViolation("VEHICLE_NOT_FOUND", "Unknown vehicle: " + plate);
        }
        Spot spot = new SpotDao(em).findByCode(spotCode, true);          // SELECT ... FOR UPDATE
        if (spot == null) {
            throw new RuleViolation("SPOT_NOT_FOUND", "Unknown spot: " + spotCode);
        }
        if (spot.getStatus() != SpotStatus.AVAILABLE) {                   // rule 1 (mandatory)
            throw new RuleViolation("SPOT_NOT_AVAILABLE",
                    "Spot " + spotCode + " is " + spot.getStatus() + ", it must be AVAILABLE");
        }
        if (spot.getType() == SpotType.ELECTRIC && vehicle.getVehicleType() != VehicleType.ELECTRIC_CAR) {
            throw new RuleViolation("SPOT_RESERVED_FOR_EV",                // bonus rule
                    "Spot " + spotCode + " is an ELECTRIC spot reserved for electric cars");
        }
        TicketDao tickets = new TicketDao(em);
        if (tickets.hasOpenTicketForVehicle(vehicle.getId())) {
            throw new RuleViolation("VEHICLE_ALREADY_PARKED",
                    "Vehicle " + plate + " already has an OPEN ticket");
        }
        Ticket t = new Ticket();
        t.setSpot(spot);
        t.setVehicle(vehicle);
        t.setEntryTime(entry);
        t.setAmountPaid(BigDecimal.ZERO);
        t.setStatus(TicketStatus.OPEN);
        tickets.persist(t);
        spot.setStatus(SpotStatus.OCCUPIED);
        return new TicketInfo(t.getId(), plate, spotCode, entry.format(ISO), TicketStatus.OPEN.name());
    }

    // ------------------------------------------------------------------ calculateExitFee
    @Override
    public BillingSummary calculateExitFee(Long ticketId, String exitIsoDate) throws ParkingRuleFault {
        try {
            if (ticketId == null) throw new RuleViolation("INVALID_INPUT", "ticketId is required");
            LocalDateTime exit = parse(exitIsoDate, "exitIsoDate");
            return Jpa.tx(em -> doExit(em, ticketId, exit));
        } catch (RuleViolation v) {
            throw toFault(v);
        } catch (RuntimeException e) {
            throw internal(e);
        }
    }

    private BillingSummary doExit(EntityManager em, Long ticketId, LocalDateTime exit) {
        Ticket t = new TicketDao(em).findForUpdate(ticketId);
        if (t == null) {
            throw new RuleViolation("TICKET_NOT_FOUND", "Ticket " + ticketId + " does not exist");
        }
        if (t.getStatus() != TicketStatus.OPEN) {                         // rule 2a
            throw new RuleViolation("TICKET_NOT_OPEN",
                    "Ticket " + ticketId + " is " + t.getStatus() + ", it must be OPEN");
        }
        if (exit.isBefore(t.getEntryTime())) {                            // rule 2b
            throw new RuleViolation("INVALID_EXIT_TIME",
                    "exitTime " + exit.format(ISO) + " is before entryTime " + t.getEntryTime().format(ISO));
        }
        // Round UP to the next started hour (minimum 1 hour)
        long seconds = Duration.between(t.getEntryTime(), exit).getSeconds();
        int hours = (int) Math.max(1, (seconds + 3599) / 3600);

        BigDecimal rate = t.getSpot().getHourlyRate();
        BigDecimal gross = rate.multiply(BigDecimal.valueOf(hours)).setScale(2, RoundingMode.HALF_UP);
        BigDecimal discountRate = t.getVehicle().isHasSubscription()
                ? SUBSCRIBER_DISCOUNT : BigDecimal.ZERO.setScale(2);
        BigDecimal discount = gross.multiply(discountRate).setScale(2, RoundingMode.HALF_UP);
        BigDecimal total = gross.subtract(discount);

        t.setExitTime(exit);
        t.setAmountPaid(total);
        t.setStatus(TicketStatus.CLOSED);
        if (t.getSpot().getStatus() == SpotStatus.OCCUPIED) {
            t.getSpot().setStatus(SpotStatus.AVAILABLE);
        }
        return new BillingSummary(t.getId(), t.getVehicle().getLicensePlate(), t.getSpot().getCode(),
                t.getEntryTime().format(ISO), exit.format(ISO), hours, rate, gross, discountRate,
                discount, total, "TND");
    }

    // ------------------------------------------------------------------ helpers
    private static void require(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new RuleViolation("INVALID_INPUT", name + " is required");
        }
    }

    private static LocalDateTime parse(String iso, String name) {
        require(iso, name);
        try {
            return LocalDateTime.parse(iso.trim());
        } catch (DateTimeParseException e) {
            throw new RuleViolation("INVALID_DATE",
                    name + " must be an ISO local date-time like 2026-12-04T08:00:00 (got '" + iso + "')");
        }
    }

    private static ParkingRuleFault toFault(RuleViolation v) {
        return new ParkingRuleFault(v.getMessage(), new ParkingFaultInfo(v.code, v.getMessage()));
    }

    private static ParkingRuleFault internal(RuntimeException e) {
        Throwable root = e;
        while (root.getCause() != null) root = root.getCause();
        String msg = "Internal error: " + root.getMessage();
        return new ParkingRuleFault(msg, new ParkingFaultInfo("INTERNAL_ERROR", msg), e);
    }
}
