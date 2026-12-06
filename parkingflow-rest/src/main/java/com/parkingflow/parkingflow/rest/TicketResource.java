package com.parkingflow.parkingflow.rest;

import jakarta.persistence.EntityManager;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;
import com.parkingflow.parkingflow.core.Jpa;
import com.parkingflow.parkingflow.core.dao.SpotDao;
import com.parkingflow.parkingflow.core.dao.TicketDao;
import com.parkingflow.parkingflow.core.dao.VehicleDao;
import com.parkingflow.parkingflow.core.model.*;

import java.math.BigDecimal;
import java.net.URI;
import java.util.List;

/**
 * GET/POST /tickets, GET/PUT/DELETE /tickets/{id}, filters ?status=&spotCode=&licensePlate=
 * Keeps the spot status consistent: OPEN ticket => spot OCCUPIED; CLOSED/CANCELLED/deleted => AVAILABLE.
 * (The SOAP service remains the reference for entry/exit with fee calculation.)
 */
@Path("tickets")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class TicketResource {

    @Context UriInfo uriInfo;

    @GET
    public List<Ticket> list(@QueryParam("status") String status,
                             @QueryParam("spotCode") String spotCode,
                             @QueryParam("licensePlate") String plate) {
        TicketStatus st = Checks.enumParam(TicketStatus.class, "status", status);
        return Jpa.read(em -> new TicketDao(em).list(st, blankToNull(spotCode), blankToNull(plate)));
    }

    @GET @Path("{id}")
    public Ticket get(@PathParam("id") Long id) {
        Ticket t = Jpa.read(em -> new TicketDao(em).find(id));
        if (t == null) throw ApiException.notFound("Ticket " + id + " not found");
        return t;
    }

    @POST
    public Response create(TicketRequest body) {
        Checks.valid(body);
        TicketStatus status = body.status != null ? body.status : TicketStatus.OPEN;
        checkDates(body, status);
        Ticket created = Jpa.tx(em -> {
            Spot spot = new SpotDao(em).find(body.spotId);
            if (spot == null) throw ApiException.badRequest("spotId " + body.spotId + " does not exist");
            Vehicle vehicle = new VehicleDao(em).find(body.vehicleId);
            if (vehicle == null) throw ApiException.badRequest("vehicleId " + body.vehicleId + " does not exist");
            TicketDao dao = new TicketDao(em);
            if (status == TicketStatus.OPEN) {
                if (spot.getStatus() != SpotStatus.AVAILABLE) {
                    throw ApiException.conflict("Spot " + spot.getCode() + " is " + spot.getStatus());
                }
                if (dao.hasOpenTicketForVehicle(vehicle.getId())) {
                    throw ApiException.conflict("Vehicle " + vehicle.getLicensePlate() + " already has an OPEN ticket");
                }
                spot.setStatus(SpotStatus.OCCUPIED);
            }
            Ticket t = new Ticket();
            t.setSpot(spot);
            t.setVehicle(vehicle);
            t.setEntryTime(body.entryTime);
            t.setExitTime(body.exitTime);
            t.setAmountPaid(body.amountPaid != null ? body.amountPaid : BigDecimal.ZERO);
            t.setStatus(status);
            dao.persist(t);
            return t;
        });
        URI location = uriInfo.getAbsolutePathBuilder().path(String.valueOf(created.getId())).build();
        return Response.created(location).entity(created).build();
    }

    @PUT @Path("{id}")
    public Ticket update(@PathParam("id") Long id, TicketRequest body) {
        Checks.valid(body);
        return Jpa.tx(em -> {
            Ticket t = new TicketDao(em).find(id);
            if (t == null) throw ApiException.notFound("Ticket " + id + " not found");
            if (!t.getSpot().getId().equals(body.spotId) || !t.getVehicle().getId().equals(body.vehicleId)) {
                throw ApiException.badRequest("spotId and vehicleId of an existing ticket cannot be changed");
            }
            TicketStatus newStatus = body.status != null ? body.status : t.getStatus();
            checkDates(body, newStatus);
            if (t.getStatus() != TicketStatus.OPEN && newStatus == TicketStatus.OPEN) {
                throw ApiException.conflict("A " + t.getStatus() + " ticket cannot be re-opened");
            }
            if (t.getStatus() == TicketStatus.OPEN && newStatus != TicketStatus.OPEN) {
                release(t.getSpot());
            }
            t.setEntryTime(body.entryTime);
            t.setExitTime(body.exitTime);
            if (body.amountPaid != null) t.setAmountPaid(body.amountPaid);
            t.setStatus(newStatus);
            return t;
        });
    }

    @DELETE @Path("{id}")
    public Response delete(@PathParam("id") Long id) {
        Jpa.tx(em -> {
            TicketDao dao = new TicketDao(em);
            Ticket t = dao.find(id);
            if (t == null) throw ApiException.notFound("Ticket " + id + " not found");
            if (t.getStatus() == TicketStatus.OPEN) release(t.getSpot());
            dao.remove(t);
            return null;
        });
        return Response.noContent().build();
    }

    // ------------------------------------------------------------------ helpers
    private static void release(Spot spot) {
        if (spot.getStatus() == SpotStatus.OCCUPIED) spot.setStatus(SpotStatus.AVAILABLE);
    }

    private static void checkDates(TicketRequest b, TicketStatus status) {
        if (b.exitTime != null && b.exitTime.isBefore(b.entryTime)) {
            throw ApiException.badRequest("exitTime must be >= entryTime");
        }
        if (status == TicketStatus.OPEN && b.exitTime != null) {
            throw ApiException.badRequest("An OPEN ticket cannot have an exitTime");
        }
        if (status == TicketStatus.CLOSED && b.exitTime == null) {
            throw ApiException.badRequest("A CLOSED ticket requires an exitTime");
        }
    }

    private static String blankToNull(String s) { return (s == null || s.isBlank()) ? null : s.trim(); }
}
