package com.parkingflow.parkingflow.fx;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;

/** Minimal HTTP/JSON client for the ParkingFlow REST API (java.net.http + Jackson). */
public class RestClient {

    public record Reply(int status, String body) {
        public boolean ok() { return status >= 200 && status < 300; }
    }

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final ObjectMapper mapper = new ObjectMapper();
    private final String base;

    public RestClient(String base) {
        this.base = base.endsWith("/") ? base.substring(0, base.length() - 1) : base;
    }

    public ObjectMapper mapper() { return mapper; }

    public Reply send(String method, String path, String jsonBody) throws IOException, InterruptedException {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(base + path))
                .timeout(Duration.ofSeconds(10))
                .header("Accept", "application/json");
        if (jsonBody != null) {
            b.header("Content-Type", "application/json").method(method, BodyPublishers.ofString(jsonBody));
        } else {
            b.method(method, BodyPublishers.noBody());
        }
        HttpResponse<String> r = http.send(b.build(), BodyHandlers.ofString());
        return new Reply(r.statusCode(), r.body());
    }

    /** Extracts the "message" field of an ApiError body, or returns the raw body. */
    public String errorMessage(Reply r) {
        try {
            JsonNode n = mapper.readTree(r.body());
            if (n.hasNonNull("message")) return n.get("message").asText();
        } catch (Exception ignored) { }
        return r.body() == null || r.body().isBlank() ? "(empty body)" : r.body();
    }

    public String pretty(String body) {
        try {
            return mapper.writerWithDefaultPrettyPrinter().writeValueAsString(mapper.readTree(body));
        } catch (Exception e) {
            return body == null ? "" : body;
        }
    }
}
