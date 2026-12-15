package com.elbanna.qa.clients;

import com.elbanna.qa.support.TestEnvironment;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder;

import java.io.UncheckedIOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;

/** WireMock-backed credit bureau. Stubs are keyed by national ID so parallel scenarios never interfere. */
public class CreditBureauStub {

    private static final String REPORTS = "/bureau/v1/reports/";
    private static final ObjectMapper MAPPER = new ObjectMapper();

    public void reportFor(String nationalId, int score, List<Map<String, Object>> instruments) {
        stub(nationalId, okJson(json(report(nationalId, score, instruments))));
    }

    public void slowReportFor(String nationalId, int score, int delayMillis) {
        stub(nationalId, okJson(json(report(nationalId, score, List.of()))).withFixedDelay(delayMillis));
    }

    public void noRecordFor(String nationalId) {
        stub(nationalId, aResponse().withStatus(404));
    }

    public void unavailableFor(String nationalId) {
        stub(nationalId, aResponse().withStatus(503).withBody("Service Unavailable"));
    }

    public int requestsFor(String nationalId) {
        return server().countRequestsMatching(getRequestedFor(urlEqualTo(REPORTS + nationalId)).build()).getCount();
    }

    private void stub(String nationalId, ResponseDefinitionBuilder response) {
        server().stubFor(get(urlEqualTo(REPORTS + nationalId)).willReturn(response));
    }

    private static Map<String, Object> report(String nationalId, int score, List<Map<String, Object>> instruments) {
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("nationalId", nationalId);
        report.put("score", score);
        report.put("instruments", instruments);
        return report;
    }

    private static String json(Object body) {
        try {
            return MAPPER.writeValueAsString(body);
        } catch (JsonProcessingException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static WireMockServer server() {
        return TestEnvironment.bureau();
    }
}
