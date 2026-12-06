package com.parkingflow.parkingflow.rest;

/** JSON error body: {"status":404,"error":"Not Found","message":"..."} */
public record ApiError(int status, String error, String message) { }
