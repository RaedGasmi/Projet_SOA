package com.parkingflow.parkingflow.rest;

import com.fasterxml.jackson.core.JsonProcessingException;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

/** Central error handling: every failure becomes a clean JSON body with the right HTTP code. */
@Provider
public class ApiExceptionMapper implements ExceptionMapper<Throwable> {

    @Override
    public Response toResponse(Throwable ex) {
        if (ex instanceof ApiException a) {
            return build(a.getStatus(), a.getMessage());
        }
        if (ex instanceof WebApplicationException w) {               // e.g. 404 unknown URL, 405, 415
            int s = w.getResponse().getStatus();
            return build(s, w.getMessage());
        }
        for (Throwable t = ex; t != null; t = t.getCause()) {
            if (t instanceof JsonProcessingException) {
                return build(400, "Malformed JSON body: " + firstLine(t.getMessage()));
            }
            if (t instanceof org.hibernate.exception.ConstraintViolationException) {
                return build(409, "Database constraint violated (duplicate value or referenced record)");
            }
        }
        ex.printStackTrace();
        return build(500, "Internal server error");
    }

    private static String firstLine(String s) {
        if (s == null) return "";
        int i = s.indexOf('\n');
        return i > 0 ? s.substring(0, i) : s;
    }

    private static Response build(int status, String message) {
        Response.Status st = Response.Status.fromStatusCode(status);
        String reason = st != null ? st.getReasonPhrase() : "Error";
        return Response.status(status)
                .type(MediaType.APPLICATION_JSON)
                .entity(new ApiError(status, reason, message))
                .build();
    }
}
