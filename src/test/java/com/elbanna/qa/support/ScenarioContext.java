package com.elbanna.qa.support;

import io.restassured.response.Response;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicLong;

/** Per-scenario state shared between step classes (injected by PicoContainer). */
public class ScenarioContext {

    private static final AtomicLong SEQUENCE =
            new AtomicLong(100_000_000L + ThreadLocalRandom.current().nextLong(800_000_000L));

    private final String nationalId = "1" + SEQUENCE.incrementAndGet();
    private final Map<String, Object> application = new LinkedHashMap<>();
    private Response response;
    private Response submittedResponse;

    public String nationalId() {
        return nationalId;
    }

    public Map<String, Object> application() {
        return application;
    }

    public Response response() {
        if (response == null) {
            throw new IllegalStateException("No API call has been made in this scenario yet");
        }
        return response;
    }

    public void response(Response response) {
        this.response = response;
    }

    public Response submittedResponse() {
        return submittedResponse;
    }

    public void submittedResponse(Response submittedResponse) {
        this.submittedResponse = submittedResponse;
    }
}
