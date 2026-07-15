package com.tenant.ecommerce.gateway.config;

import com.tenant.ecommerce.gateway.filter.TenantIdFilterFactory;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Programmatic route configuration.
 * Routes are primarily defined in application.yml.
 * This config provides the TenantId filter factory reference for custom route building if needed.
 */
@Configuration
public class RouteConfig {

    private final TenantIdFilterFactory tenantIdFilterFactory;

    public RouteConfig(TenantIdFilterFactory tenantIdFilterFactory) {
        this.tenantIdFilterFactory = tenantIdFilterFactory;
    }

    /**
     * Optional programmatic route definitions.
     * Primary route configuration is in application.yml.
     * This bean demonstrates how to build routes programmatically if needed.
     */
    @Bean
    public RouteLocator customRouteLocator(RouteLocatorBuilder builder) {
        return builder.routes()
                // Health check route - no tenant ID required
                .route("health-check", r -> r
                        .path("/actuator/health")
                        .filters(f -> f.setPath("/actuator/health"))
                        .uri("http://localhost:8080"))
                .build();
    }
}
