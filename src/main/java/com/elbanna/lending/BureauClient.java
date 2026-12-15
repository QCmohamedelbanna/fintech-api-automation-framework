package com.elbanna.lending;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;

/** HTTP client for the external credit bureau. Any failure is reported as UNAVAILABLE, never thrown. */
public final class BureauClient {

    public enum Status { FOUND, NOT_FOUND, UNAVAILABLE }

    public record Instrument(String type, String status, BigDecimal monthlyInstallment) {
        public Instrument {
            monthlyInstallment = monthlyInstallment == null ? BigDecimal.ZERO : monthlyInstallment;
        }
    }

    public record BureauReport(String nationalId, int score, List<Instrument> instruments) {
        public BureauReport {
            instruments = instruments == null ? List.of() : List.copyOf(instruments);
        }
    }

    public record Result(Status status, BureauReport report) { }

    private final HttpClient http;
    private final ObjectMapper mapper;
    private final String baseUrl;
    private final Duration timeout;

    public BureauClient(String baseUrl, ObjectMapper mapper, Duration timeout) {
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.mapper = mapper;
        this.timeout = timeout;
        this.http = HttpClient.newBuilder()
                .connectTimeout(timeout)
                .proxy(HttpClient.Builder.NO_PROXY)
                .build();
    }

    public Result fetchReport(String nationalId) {
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + "/bureau/v1/reports/" + nationalId))
                .timeout(timeout)
                .header("Accept", "application/json")
                .GET()
                .build();
        try {
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 404) {
                return new Result(Status.NOT_FOUND, null);
            }
            if (response.statusCode() != 200) {
                return new Result(Status.UNAVAILABLE, null);
            }
            return new Result(Status.FOUND, mapper.readValue(response.body(), BureauReport.class));
        } catch (IOException e) {
            // includes HttpTimeoutException and malformed bureau payloads
            return new Result(Status.UNAVAILABLE, null);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Result(Status.UNAVAILABLE, null);
        }
    }
}
