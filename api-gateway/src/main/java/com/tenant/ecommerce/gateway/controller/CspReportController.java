package com.tenant.ecommerce.gateway.controller;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@Slf4j
@RestController
public class CspReportController {

    @PostMapping(value = "/csp-report",
            consumes = {MediaType.APPLICATION_JSON_VALUE, "application/csp-report"})
    public Mono<ResponseEntity<Void>> receiveCspReport(@RequestBody Mono<JsonNode> reportBody) {
        return reportBody
                .<ResponseEntity<Void>>map(body -> {
                    JsonNode report = body.get("csp-report");
                    if (report != null) {
                        log.warn("CSP Violation: document-uri={}, blocked-uri={}, violated-directive={}, effective-directive={}",
                                stringOrNull(report.get("document-uri")),
                                stringOrNull(report.get("blocked-uri")),
                                stringOrNull(report.get("violated-directive")),
                                stringOrNull(report.get("effective-directive")));
                    } else {
                        log.warn("CSP Violation (unstructured): {}", body);
                    }
                    return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
                })
                .onErrorResume(e -> {
                    log.error("Failed to parse CSP report: {}", e.getMessage());
                    return Mono.<ResponseEntity<Void>>just(ResponseEntity.status(HttpStatus.NO_CONTENT).build());
                });
    }

    private static String stringOrNull(JsonNode node) {
        return node != null ? node.asText() : "null";
    }
}
