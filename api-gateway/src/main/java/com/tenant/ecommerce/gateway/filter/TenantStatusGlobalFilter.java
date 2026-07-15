package com.tenant.ecommerce.gateway.filter;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Global filter that checks whether the requesting tenant is enabled.
 * <p>
 * Reads the {@code X-Tenant-Id} request header, looks up the tenant status
 * in Redis (key: {@code tenant:status:{tenantId}}), and rejects requests
 * from disabled tenants with HTTP 403 Forbidden.
 * <p>
 * Whitelist paths (actuator, Swagger, admin endpoints) bypass this check.
 * <p>
 * The tenant status Redis key is updated synchronously by
 * {@code TenantServiceImpl.enableTenant()} and {@code TenantServiceImpl.disableTenant()}.
 */
@Slf4j
@Order(1)
@Component
public class TenantStatusGlobalFilter implements GlobalFilter {

    private static final String TENANT_HEADER = "X-Tenant-Id";
    private static final String TENANT_STATUS_PREFIX = "tenant:status:";
    private static final String STATUS_DISABLED = "0";

    private static final List<String> WHITELIST_PATHS = List.of(
            "/actuator/",
            "/swagger-ui/",
            "/v3/api-docs/",
            "/api/admin/"
    );

    private final ReactiveStringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public TenantStatusGlobalFilter(ReactiveStringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = new ObjectMapper();
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getURI().getPath();

        // Skip whitelist paths
        if (isWhitelistPath(path)) {
            return chain.filter(exchange);
        }

        String tenantId = exchange.getRequest().getHeaders().getFirst(TENANT_HEADER);
        if (tenantId == null || tenantId.isBlank()) {
            // No tenant ID — let JwtAuthGlobalFilter handle this
            return chain.filter(exchange);
        }

        // Look up tenant status in Redis
        String redisKey = TENANT_STATUS_PREFIX + tenantId;
        return redisTemplate.opsForValue().get(redisKey)
                .defaultIfEmpty("1") // If no cached status, allow (cache will be populated)
                .flatMap(status -> {
                    if (STATUS_DISABLED.equals(status)) {
                        log.warn("Blocked request from disabled tenant: tenantId={}, path={}", tenantId, path);
                        return writeForbiddenResponse(exchange.getResponse(),
                                "Tenant disabled, access denied");
                    }
                    return chain.filter(exchange);
                });
    }

    private boolean isWhitelistPath(String path) {
        for (String prefix : WHITELIST_PATHS) {
            if (path.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    private Mono<Void> writeForbiddenResponse(ServerHttpResponse response, String message) {
        response.setStatusCode(HttpStatus.FORBIDDEN);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);

        Map<String, Object> body = new HashMap<>();
        body.put("code", 403);
        body.put("message", message);
        body.put("timestamp", Instant.now().toEpochMilli());

        byte[] bytes;
        try {
            bytes = objectMapper.writeValueAsBytes(body);
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize error response", e);
            bytes = ("{\"code\":403,\"message\":\"" + message + "\","
                    + "\"timestamp\":" + Instant.now().toEpochMilli() + "}").getBytes();
        }

        DataBuffer buffer = response.bufferFactory().wrap(bytes);
        return response.writeWith(Mono.just(buffer));
    }
}
