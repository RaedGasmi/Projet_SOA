package com.parkingflow.parkingflow.rest;

import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;
import jakarta.ws.rs.core.Context;
import com.parkingflow.parkingflow.core.Jpa;
import com.parkingflow.parkingflow.core.dao.SpotDao;
import com.parkingflow.parkingflow.core.model.Spot;
import com.parkingflow.parkingflow.core.model.SpotStatus;
import com.parkingflow.parkingflow.core.model.SpotType;

import java.net.URI;
import java.util.List;

/** GET/POST /spots, GET/PUT/DELETE /spots/{id}, filters ?status=&type= */
@Path("spots")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class SpotResource {

    @Context UriInfo uriInfo;

    @GET
    public List<Spot> list(@QueryParam("status") String status, @QueryParam("type") String type) {
        SpotStatus st = Checks.enumParam(SpotStatus.class, "status", status);
        SpotType tp = Checks.enumParam(SpotType.class, "type", type);
        return Jpa.read(em -> new SpotDao(em).list(st, tp));
    }

    @GET @Path("{id}")
    public Spot get(@PathParam("id") Long id) {
        Spot s = Jpa.read(em -> new SpotDao(em).find(id));
        if (s == null) throw ApiException.notFound("Spot " + id + " not found");
        return s;
    }

    @POST
    public Response create(Spot body) {
        Checks.valid(body);
        Spot created = Jpa.tx(em -> {
            SpotDao dao = new SpotDao(em);
            if (dao.findByCode(body.getCode(), false) != null) {
                throw ApiException.conflict("Spot code '" + body.getCode() + "' already exists");
            }
            body.setId(null);
            dao.persist(body);
            return body;
        });
        URI location = uriInfo.getAbsolutePathBuilder().path(String.valueOf(created.getId())).build();
        return Response.created(location).entity(created).build();               // 201
    }

    @PUT @Path("{id}")
    public Spot update(@PathParam("id") Long id, Spot body) {
        Checks.valid(body);
        return Jpa.tx(em -> {
            SpotDao dao = new SpotDao(em);
            Spot s = dao.find(id);
            if (s == null) throw ApiException.notFound("Spot " + id + " not found");
            Spot other = dao.findByCode(body.getCode(), false);
            if (other != null && !other.getId().equals(id)) {
                throw ApiException.conflict("Spot code '" + body.getCode() + "' already exists");
            }
            s.setCode(body.getCode());
            s.setType(body.getType());
            s.setHourlyRate(body.getHourlyRate());
            s.setStatus(body.getStatus());
            return s;                                                              // 200
        });
    }

    @DELETE @Path("{id}")
    public Response delete(@PathParam("id") Long id) {
        Jpa.tx(em -> {
            SpotDao dao = new SpotDao(em);
            Spot s = dao.find(id);
            if (s == null) throw ApiException.notFound("Spot " + id + " not found");
            if (dao.hasTickets(id)) {
                throw ApiException.conflict("Spot " + id + " is referenced by tickets and cannot be deleted");
            }
            dao.remove(s);
            return null;
        });
        return Response.noContent().build();                                       // 204
    }
}
