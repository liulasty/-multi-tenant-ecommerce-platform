package com.tenant.ecommerce.gateway.filter;

import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.time.Instant;

/**
 * Global logging filter that logs all incoming requests with:
 * - HTTP method, URI, tenant ID
 * - Response status code
 * - Request duration
 */
@Slf4j
@Component
public class RequestLoggingFilter implements GlobalFilter, Ordered {

    private static final String START_TIME_ATTRIBUTE = "requestStartTime";

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String method = request.getMethod() != null ? request.getMethod().name() : "UNKNOWN";
        String uri = request.getURI().toString();
        String tenantId = request.getHeaders().getFirst("X-Tenant-Id");

        // Record start time in exchange attributes
        exchange.getAttributes().put(START_TIME_ATTRIBUTE, Instant.now().toEpochMilli());

        log.info("Incoming request: {} {} | Tenant: {} | Headers: {}",
                method, uri, tenantId != null ? tenantId : "none",
                request.getHeaders().toSingleValueMap().keySet());

        return chain.filter(exchange).then(Mono.fromRunnable(() -> {
            Long startTime = exchange.getAttribute(START_TIME_ATTRIBUTE);
            long duration = startTime != null
                    ? Instant.now().toEpochMilli() - startTime
                    : 0;
            int statusCode = exchange.getResponse().getStatusCode() != null
                    ? exchange.getResponse().getStatusCode().value()
                    : 0;

            log.info("Response: {} {} | Status: {} | Tenant: {} | Duration: {}ms",
                    method, uri, statusCode,
                    tenantId != null ? tenantId : "none", duration);
        }));
    }

    @Override
    public int getOrder() {
        // Run before other filters (lowest precedence = highest priority)
        return Ordered.LOWEST_PRECEDENCE - 10;
    }
}
