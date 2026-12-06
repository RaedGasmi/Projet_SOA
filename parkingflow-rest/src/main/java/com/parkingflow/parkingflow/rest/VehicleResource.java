package com.parkingflow.parkingflow.rest;

import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;
import com.parkingflow.parkingflow.core.Jpa;
import com.parkingflow.parkingflow.core.dao.VehicleDao;
import com.parkingflow.parkingflow.core.model.Vehicle;
import com.parkingflow.parkingflow.core.model.VehicleType;

import java.net.URI;
import java.util.List;

/** GET/POST /vehicles, GET/PUT/DELETE /vehicles/{id}, filters ?vehicleType=&hasSubscription= */
@Path("vehicles")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class VehicleResource {

    @Context UriInfo uriInfo;

    @GET
    public List<Vehicle> list(@QueryParam("vehicleType") String type,
                              @QueryParam("hasSubscription") String subscribed) {
        VehicleType tp = Checks.enumParam(VehicleType.class, "vehicleType", type);
        Boolean sub = null;
        if (subscribed != null && !subscribed.isBlank()) {
            if (!subscribed.equalsIgnoreCase("true") && !subscribed.equalsIgnoreCase("false")) {
                throw ApiException.badRequest("Invalid value '" + subscribed + "' for 'hasSubscription'");
            }
            sub = Boolean.parseBoolean(subscribed);
        }
        Boolean subFinal = sub;
        return Jpa.read(em -> new VehicleDao(em).list(tp, subFinal));
    }

    @GET @Path("{id}")
    public Vehicle get(@PathParam("id") Long id) {
        Vehicle v = Jpa.read(em -> new VehicleDao(em).find(id));
        if (v == null) throw ApiException.notFound("Vehicle " + id + " not found");
        return v;
    }

    @POST
    public Response create(Vehicle body) {
        Checks.valid(body);
        Vehicle created = Jpa.tx(em -> {
            VehicleDao dao = new VehicleDao(em);
            if (dao.findByPlate(body.getLicensePlate()) != null) {
                throw ApiException.conflict("License plate '" + body.getLicensePlate() + "' already exists");
            }
            body.setId(null);
            dao.persist(body);
            return body;
        });
        URI location = uriInfo.getAbsolutePathBuilder().path(String.valueOf(created.getId())).build();
        return Response.created(location).entity(created).build();
    }

    @PUT @Path("{id}")
    public Vehicle update(@PathParam("id") Long id, Vehicle body) {
        Checks.valid(body);
        return Jpa.tx(em -> {
            VehicleDao dao = new VehicleDao(em);
            Vehicle v = dao.find(id);
            if (v == null) throw ApiException.notFound("Vehicle " + id + " not found");
            Vehicle other = dao.findByPlate(body.getLicensePlate());
            if (other != null && !other.getId().equals(id)) {
                throw ApiException.conflict("License plate '" + body.getLicensePlate() + "' already exists");
            }
            v.setLicensePlate(body.getLicensePlate());
            v.setVehicleType(body.getVehicleType());
            v.setHasSubscription(body.isHasSubscription());
            return v;
        });
    }

    @DELETE @Path("{id}")
    public Response delete(@PathParam("id") Long id) {
        Jpa.tx(em -> {
            VehicleDao dao = new VehicleDao(em);
            Vehicle v = dao.find(id);
            if (v == null) throw ApiException.notFound("Vehicle " + id + " not found");
            if (dao.hasTickets(id)) {
                throw ApiException.conflict("Vehicle " + id + " is referenced by tickets and cannot be deleted");
            }
            dao.remove(v);
            return null;
        });
        return Response.noContent().build();
    }
}
