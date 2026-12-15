package com.elbanna.lending;

import com.fasterxml.jackson.core.StreamWriteFeature;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Lightweight consumer-lending API used as the system under test.
 * <pre>
 *   POST /api/v1/loan-applications        -> 201 decision | 400 validation error
 *   GET  /api/v1/loan-applications/{id}   -> 200 decision | 404
 *   GET  /health                          -> 200
 * </pre>
 * It depends on an external credit bureau (stubbed with WireMock in the test suite).
 */
public final class LendingApiServer implements AutoCloseable {

    static final String APPLICATIONS = "/api/v1/loan-applications";

    private final HttpServer server;
    private final ExecutorService executor = Executors.newFixedThreadPool(16);
    private final ObjectMapper mapper = newMapper();
    private final DecisionEngine engine;
    private final Map<String, Map<String, Object>> decisions = new ConcurrentHashMap<>();

    public LendingApiServer(int port, String bureauBaseUrl) throws IOException {
        this.engine = new DecisionEngine(new BureauClient(bureauBaseUrl, mapper, Duration.ofSeconds(2)));
        this.server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        server.createContext(APPLICATIONS, this::handleApplications);
        server.createContext("/health", exchange -> send(exchange, 200, Map.of("status", "UP")));
        server.setExecutor(executor);
    }

    public LendingApiServer start() {
        server.start();
        return this;
    }

    public String baseUrl() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @Override
    public void close() {
        server.stop(0);
        executor.shutdownNow();
    }

    static ObjectMapper newMapper() {
        return JsonMapper.builder()
                .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .enable(StreamWriteFeature.WRITE_BIGDECIMAL_AS_PLAIN)
                .build();
    }

    private void handleApplications(HttpExchange exchange) throws IOException {
        try {
            String path = exchange.getRequestURI().getPath();
            String method = exchange.getRequestMethod();
            if (path.equals(APPLICATIONS) || path.equals(APPLICATIONS + "/")) {
                if (!"POST".equals(method)) {
                    send(exchange, 405, error(405, "METHOD_NOT_ALLOWED", List.of()));
                    return;
                }
                createApplication(exchange);
            } else {
                if (!"GET".equals(method)) {
                    send(exchange, 405, error(405, "METHOD_NOT_ALLOWED", List.of()));
                    return;
                }
                Map<String, Object> decision = decisions.get(path.substring(APPLICATIONS.length() + 1));
                if (decision == null) {
                    send(exchange, 404, error(404, "NOT_FOUND", List.of()));
                } else {
                    send(exchange, 200, decision);
                }
            }
        } catch (RuntimeException e) {
            send(exchange, 500, error(500, "INTERNAL_ERROR", List.of()));
        } finally {
            exchange.close();
        }
    }

    private void createApplication(HttpExchange exchange) throws IOException {
        JsonNode body;
        try {
            body = mapper.readTree(exchange.getRequestBody());
        } catch (IOException e) {
            send(exchange, 400, error(400, "MALFORMED_JSON", List.of()));
            return;
        }
        if (body == null || !body.isObject()) {
            send(exchange, 400, error(400, "MALFORMED_JSON", List.of()));
            return;
        }

        List<RequestValidator.Violation> violations = RequestValidator.validate(body);
        if (!violations.isEmpty()) {
            send(exchange, 400, error(400, "VALIDATION_FAILED", violations));
            return;
        }

        DecisionEngine.LoanApplication application = new DecisionEngine.LoanApplication(
                body.get("nationalId").asText(),
                body.get("age").intValue(),
                body.get("monthlyIncome").decimalValue(),
                body.get("employmentType").asText(),
                body.get("requestedAmount").decimalValue(),
                body.get("tenorMonths").intValue());
        DecisionEngine.Decision decision = engine.decide(application);

        String id = UUID.randomUUID().toString();
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("applicationId", id);
        response.put("nationalId", application.nationalId());
        response.put("decision", decision.outcome().name());
        response.put("reasons", decision.reasons());
        response.put("approvedAmount", decision.approvedAmount());
        response.put("monthlyInstallment", decision.monthlyInstallment());
        response.put("dbr", decision.dbr());
        response.put("maxDbr", decision.maxDbr());
        response.put("existingObligations", decision.existingObligations());
        response.put("bureauScore", decision.bureauScore());
        response.put("decidedAt", Instant.now().truncatedTo(ChronoUnit.SECONDS).toString());
        decisions.put(id, response);

        exchange.getResponseHeaders().add("Location", APPLICATIONS + "/" + id);
        send(exchange, 201, response);
    }

    private static Map<String, Object> error(int status, String error, List<RequestValidator.Violation> violations) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", status);
        body.put("error", error);
        body.put("violations", violations.stream()
                .map(v -> Map.of("field", v.field(), "code", v.code()))
                .toList());
        return body;
    }

    private void send(HttpExchange exchange, int status, Object body) throws IOException {
        byte[] bytes = mapper.writeValueAsBytes(body);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    /** Run standalone: PORT=8080 BUREAU_BASE_URL=http://localhost:9090 java ... LendingApiServer */
    public static void main(String[] args) throws IOException {
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"));
        String bureau = System.getenv().getOrDefault("BUREAU_BASE_URL", "http://127.0.0.1:9090");
        LendingApiServer api = new LendingApiServer(port, bureau).start();
        System.out.println("Lending API listening on " + api.baseUrl() + " (bureau: " + bureau + ")");
    }
}
