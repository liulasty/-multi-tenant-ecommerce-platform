package com.tenant.ecommerce.gateway.filter;

import lombok.Data;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.factory.AbstractGatewayFilterFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;

/**
 * Gateway filter factory that extracts the tenant ID from the "X-Tenant-Id" request header
 * and ensures it is passed through to downstream services.
 * <p>
 * When configured with {@code required: true}, the filter will reject requests
 * that do not include a tenant ID with a 401 Unauthorized response.
 */
@Component
public class TenantIdFilterFactory extends AbstractGatewayFilterFactory<TenantIdFilterFactory.Config> {

    private static final String TENANT_HEADER = "X-Tenant-Id";
    private static final String DEFAULT_TENANT = "default";

    public TenantIdFilterFactory() {
        super(Config.class);
    }

    @Override
    public GatewayFilter apply(Config config) {
        return (exchange, chain) -> {
            String tenantId = exchange.getRequest().getHeaders()
                    .getFirst(TENANT_HEADER);

            // If tenant ID is required and missing, return 401
            if (config.isRequired() && (tenantId == null || tenantId.isBlank())) {
                exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
                return exchange.getResponse().setComplete();
            }

            // Add tenant header to downstream request (preserve existing or use default)
            String resolvedTenantId = (tenantId != null && !tenantId.isBlank()) ? tenantId : DEFAULT_TENANT;
            ServerHttpRequest request = exchange.getRequest().mutate()
                    .header(TENANT_HEADER, resolvedTenantId)
                    .build();

            // Add tenant ID as a request attribute for logging/metrics
            exchange.getAttributes().put("tenantId", resolvedTenantId);

            return chain.filter(exchange.mutate().request(request).build());
        };
    }

    @Data
    public static class Config {
        /**
         * Whether the tenant ID header is required.
         * If true, requests without X-Tenant-Id will be rejected with 401.
         */
        private boolean required = false;
    }
}
