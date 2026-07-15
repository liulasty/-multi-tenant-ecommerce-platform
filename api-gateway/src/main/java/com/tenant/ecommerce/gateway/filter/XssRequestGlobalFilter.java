package com.tenant.ecommerce.gateway.filter;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.MultiValueMap;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;

@Slf4j
@Order(-2)
@Component
public class XssRequestGlobalFilter implements GlobalFilter {

    private static final Pattern[] XSS_PATTERNS = {
        Pattern.compile("<script[^>]*>", Pattern.CASE_INSENSITIVE),
        Pattern.compile("javascript\\s*:", Pattern.CASE_INSENSITIVE),
        Pattern.compile("vbscript\\s*:", Pattern.CASE_INSENSITIVE),
        Pattern.compile("on\\w+\\s*=", Pattern.CASE_INSENSITIVE),
        Pattern.compile("eval\\s*\\(", Pattern.CASE_INSENSITIVE),
    };

    private final ObjectMapper objectMapper;

    public XssRequestGlobalFilter() {
        this.objectMapper = new ObjectMapper();
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();

        // 1. Check query parameters
        MultiValueMap<String, String> queryParams = request.getQueryParams();
        for (Map.Entry<String, java.util.List<String>> entry : queryParams.entrySet()) {
            if (containsXss(entry.getKey())) {
                log.warn("XSS detected in query param name: {} for URI: {}", entry.getKey(), request.getURI());
                return writeXssRejectedResponse(exchange.getResponse());
            }
            for (String value : entry.getValue()) {
                if (containsXss(value)) {
                    log.warn("XSS detected in query param value: {}={} for URI: {}", entry.getKey(), value, request.getURI());
                    return writeXssRejectedResponse(exchange.getResponse());
                }
            }
        }

        // 2. Check headers
        for (Map.Entry<String, java.util.List<String>> entry : request.getHeaders().entrySet()) {
            for (String value : entry.getValue()) {
                if (containsXss(value)) {
                    log.warn("XSS detected in header {} for URI: {}", entry.getKey(), request.getURI());
                    return writeXssRejectedResponse(exchange.getResponse());
                }
            }
        }

        return chain.filter(exchange);
    }

    private boolean containsXss(String input) {
        if (input == null || input.isBlank()) {
            return false;
        }
        for (Pattern pattern : XSS_PATTERNS) {
            if (pattern.matcher(input).find()) {
                return true;
            }
        }
        return false;
    }

    private Mono<Void> writeXssRejectedResponse(ServerHttpResponse response) {
        response.setStatusCode(HttpStatus.BAD_REQUEST);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);

        Map<String, Object> body = new HashMap<>();
        body.put("code", 400);
        body.put("message", "Request rejected due to malicious content");
        body.put("timestamp", Instant.now().toEpochMilli());

        byte[] bytes;
        try {
            bytes = objectMapper.writeValueAsBytes(body);
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize XSS error response", e);
            bytes = ("{\"code\":400,\"message\":\"Request rejected due to malicious content\","
                    + "\"timestamp\":" + Instant.now().toEpochMilli() + "}").getBytes();
        }

        DataBuffer buffer = response.bufferFactory().wrap(bytes);
        return response.writeWith(Mono.just(buffer));
    }
}
