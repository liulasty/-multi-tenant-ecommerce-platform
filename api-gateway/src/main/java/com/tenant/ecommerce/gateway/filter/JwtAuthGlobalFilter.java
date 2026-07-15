package com.tenant.ecommerce.gateway.filter;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.UnsupportedJwtException;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.SecurityException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Global JWT authentication filter for API Gateway.
 * <p>
 * Validates JWT tokens on all non-whitelist paths. Whitelist paths
 * ({@code /api/auth/register}, {@code /api/auth/login}, actuator, swagger)
 * bypass authentication. Admin endpoints ({@code /api/admin/**}) REQUIRE
 * a valid JWT.
 * <p>
 * Enforces tenant ID consistency: the {@code tenantId} claim inside the JWT
 * must match the {@code X-Tenant-Id} request header. If they differ, the
 * request is rejected with 403 Forbidden.
 * <p>
 * On successful authentication, the filter passes {@code X-User-Id} and
 * {@code X-Tenant-Id} headers to downstream microservices.
 */
@Slf4j
@Order(0)
@Component
public class JwtAuthGlobalFilter implements GlobalFilter {

    private static final String AUTHORIZATION_HEADER = "Authorization";
    private static final String BEARER_PREFIX = "Bearer ";
    private static final String TENANT_HEADER = "X-Tenant-Id";
    private static final String USER_ID_HEADER = "X-User-Id";

    private static final List<String> WHITELIST_PATHS = List.of(
            "/api/auth/register",
            "/api/auth/login",
            "/actuator/",
            "/swagger-ui/",
            "/v3/api-docs/"
    );

    private final SecretKey secretKey;
    private final ObjectMapper objectMapper;

    public JwtAuthGlobalFilter(@Value("${jwt.secret}") String secret) {
        this.secretKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.objectMapper = new ObjectMapper();
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getURI().getPath();

        // Skip whitelist paths
        if (isWhitelistPath(path)) {
            return chain.filter(exchange);
        }

        // Extract Authorization header
        String authHeader = exchange.getRequest().getHeaders()
                .getFirst(AUTHORIZATION_HEADER);
        if (authHeader == null || !authHeader.startsWith(BEARER_PREFIX)) {
            log.warn("Missing or invalid Authorization header for path: {}", path);
            return writeErrorResponse(exchange.getResponse(), HttpStatus.UNAUTHORIZED, 401,
                    "Missing or invalid Authorization header");
        }

        String token = authHeader.substring(BEARER_PREFIX.length()).trim();
        if (token.isBlank()) {
            return writeErrorResponse(exchange.getResponse(), HttpStatus.UNAUTHORIZED, 401,
                    "Token is empty");
        }

        // Parse and validate JWT
        Claims claims;
        try {
            claims = Jwts.parser()
                    .verifyWith(secretKey)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
        } catch (SecurityException e) {
            log.warn("Invalid JWT signature: {}", e.getMessage());
            return writeErrorResponse(exchange.getResponse(), HttpStatus.UNAUTHORIZED, 401,
                    "Invalid JWT signature");
        } catch (ExpiredJwtException e) {
            log.warn("Expired JWT token: {}", e.getMessage());
            return writeErrorResponse(exchange.getResponse(), HttpStatus.UNAUTHORIZED, 401,
                    "JWT token has expired");
        } catch (UnsupportedJwtException e) {
            log.warn("Unsupported JWT format: {}", e.getMessage());
            return writeErrorResponse(exchange.getResponse(), HttpStatus.UNAUTHORIZED, 401,
                    "Unsupported JWT format");
        } catch (MalformedJwtException e) {
            log.warn("Malformed JWT token: {}", e.getMessage());
            return writeErrorResponse(exchange.getResponse(), HttpStatus.UNAUTHORIZED, 401,
                    "Malformed JWT token");
        } catch (Exception e) {
            log.warn("JWT parsing failed: {}", e.getMessage());
            return writeErrorResponse(exchange.getResponse(), HttpStatus.UNAUTHORIZED, 401,
                    "Invalid JWT token");
        }

        // Extract tenantId from JWT claims and compare with X-Tenant-Id header
        String jwtTenantId = claims.get("tenantId", String.class);
        String headerTenantId = exchange.getRequest().getHeaders().getFirst(TENANT_HEADER);

        if (jwtTenantId == null) {
            return writeErrorResponse(exchange.getResponse(), HttpStatus.UNAUTHORIZED, 401,
                    "JWT token missing tenantId claim");
        }

        if (headerTenantId != null && !headerTenantId.isEmpty()
                && !jwtTenantId.equals(headerTenantId)) {
            log.warn("Tenant ID mismatch: JWT claim={}, header={}", jwtTenantId, headerTenantId);
            return writeErrorResponse(exchange.getResponse(), HttpStatus.FORBIDDEN, 403,
                    "Tenant ID mismatch between token and request header");
        }

        // Extract userId from JWT subject
        String userId = claims.getSubject();
        if (userId == null || userId.isBlank()) {
            return writeErrorResponse(exchange.getResponse(), HttpStatus.UNAUTHORIZED, 401,
                    "JWT token missing userId (subject)");
        }

        // Pass userId and tenantId to downstream services as request headers
        ServerHttpRequest modifiedRequest = exchange.getRequest().mutate()
                .header(USER_ID_HEADER, userId)
                .header(TENANT_HEADER, jwtTenantId)
                .build();

        log.debug("JWT auth succeeded: userId={}, tenantId={}, path={}", userId, jwtTenantId, path);
        return chain.filter(exchange.mutate().request(modifiedRequest).build());
    }

    private boolean isWhitelistPath(String path) {
        for (String prefix : WHITELIST_PATHS) {
            if (path.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    private Mono<Void> writeErrorResponse(ServerHttpResponse response, HttpStatus httpStatus,
                                           int code, String message) {
        response.setStatusCode(httpStatus);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);

        Map<String, Object> body = new HashMap<>();
        body.put("code", code);
        body.put("message", message);
        body.put("timestamp", Instant.now().toEpochMilli());

        byte[] bytes;
        try {
            bytes = objectMapper.writeValueAsBytes(body);
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize error response", e);
            bytes = ("{\"code\":" + code + ",\"message\":\"" + message + "\","
                    + "\"timestamp\":" + Instant.now().toEpochMilli() + "}").getBytes();
        }

        DataBuffer buffer = response.bufferFactory().wrap(bytes);
        return response.writeWith(Mono.just(buffer));
    }
}
