package com.tenant.ecommerce.gateway.config;

import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import reactor.core.publisher.Mono;

/**
 * Rate limiting configuration for the API Gateway.
 * Provides key resolvers that determine how rate limits are applied per tenant or per client IP.
 */
@Configuration
public class RateLimitConfig {

    /**
     * Rate limit by tenant ID (from X-Tenant-Id header) or fallback to client IP.
     */
    @Bean
    @Primary
    public KeyResolver tenantKeyResolver() {
        return exchange -> {
            String tenantId = exchange.getRequest().getHeaders()
                    .getFirst("X-Tenant-Id");
            if (tenantId != null && !tenantId.isBlank()) {
                return Mono.just(tenantId);
            }
            // Fallback to client IP
            String ip = exchange.getRequest().getRemoteAddress() != null
                    ? exchange.getRequest().getRemoteAddress().getAddress().getHostAddress()
                    : "unknown";
            return Mono.just(ip);
        };
    }

    /**
     * API-level rate limit key resolver, scoped by tenant + API path.
     */
    @Bean
    public KeyResolver apiKeyResolver() {
        return exchange -> {
            String path = exchange.getRequest().getURI().getPath();
            String tenantId = exchange.getRequest().getHeaders().getFirst("X-Tenant-Id");
            return Mono.just((tenantId != null ? tenantId : "default") + ":" + path);
        };
    }
}
