package com.tenant.ecommerce.gateway.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.util.Map;

class CspReportControllerTest {

    private final CspReportController controller = new CspReportController();
    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void shouldReturn204ForValidCspReport() {
        Map<String, Object> report = Map.of("csp-report", Map.of(
                "document-uri", "http://localhost:5173/",
                "blocked-uri", "http://evil.com/script.js",
                "violated-directive", "script-src 'self'",
                "effective-directive", "script-src"
        ));
        JsonNode body = mapper.valueToTree(report);

        StepVerifier.create(controller.receiveCspReport(Mono.just(body)))
                .expectNextMatches(response ->
                        response.getStatusCode().is2xxSuccessful()
                                && response.getStatusCodeValue() == 204)
                .verifyComplete();
    }

    @Test
    void shouldHandleWithoutCspReportField() {
        Map<String, Object> report = Map.of("foo", "bar");
        JsonNode body = mapper.valueToTree(report);

        StepVerifier.create(controller.receiveCspReport(Mono.just(body)))
                .expectNextMatches(response ->
                        response.getStatusCodeValue() == 204)
                .verifyComplete();
    }

    @Test
    void shouldHandleMalformedJsonGracefully() {
        StepVerifier.create(controller.receiveCspReport(
                        Mono.error(new RuntimeException("Parse failure"))))
                .expectNextMatches(response ->
                        response.getStatusCodeValue() == 204)
                .verifyComplete();
    }
}
