package com.tenant.ecommerce.gateway.filter;

import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.factory.AbstractGatewayFilterFactory;
import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.cloud.gateway.filter.ratelimit.RateLimiter;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.support.ServerWebExchangeUtils;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * Custom rate limit filter factory that applies per-tenant rate limiting
 * and provides detailed rate limit headers in the response.
 * <p>
 * This is a custom alternative to the built-in RequestRateLimiter filter
 * for routes needing more granular control over rate limit behavior.
 */
@Slf4j
@Component
public class RateLimitFilterFactory extends AbstractGatewayFilterFactory<RateLimitFilterFactory.Config> {

    private final RateLimiter<?> rateLimiter;
    private final KeyResolver keyResolver;

    public RateLimitFilterFactory(RateLimiter<?> rateLimiter, KeyResolver keyResolver) {
        super(Config.class);
        this.rateLimiter = rateLimiter;
        this.keyResolver = keyResolver;
    }

    @Override
    public GatewayFilter apply(Config config) {
        return (exchange, chain) -> {
            Route route = exchange.getAttribute(ServerWebExchangeUtils.GATEWAY_ROUTE_ATTR);

            return keyResolver.resolve(exchange).flatMap(key ->
                    rateLimiter.isAllowed(route != null ? route.getId() : "anonymous", key)
                            .flatMap(response -> {
                                // Add rate limit headers
                                exchange.getResponse().getHeaders()
                                        .add("X-RateLimit-Remaining",
                                                String.valueOf(response.getHeaders().getOrDefault(
                                                        "X-RateLimit-Remaining", "0")));

                                if (response.isAllowed()) {
                                    return chain.filter(exchange);
                                }

                                log.warn("Rate limit exceeded for key: {} on route: {}", key,
                                        route != null ? route.getId() : "anonymous");

                                exchange.getResponse().setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
                                return exchange.getResponse().setComplete();
                            })
            );
        };
    }

    @Data
    public static class Config {
        private int capacity = 100;
        private int refillTokens = 50;
        private int refillPeriodSeconds = 1;
    }
}
