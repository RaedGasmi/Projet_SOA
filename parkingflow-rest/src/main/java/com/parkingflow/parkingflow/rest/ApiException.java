package com.parkingflow.parkingflow.rest;

/** Error carrying the HTTP status to return (400, 404, 409...). */
public class ApiException extends RuntimeException {
    private final int status;

    public ApiException(int status, String message) {
        super(message, null, false, false);
        this.status = status;
    }

    public int getStatus() { return status; }

    public static ApiException badRequest(String m) { return new ApiException(400, m); }
    public static ApiException notFound(String m)   { return new ApiException(404, m); }
    public static ApiException conflict(String m)   { return new ApiException(409, m); }
}
