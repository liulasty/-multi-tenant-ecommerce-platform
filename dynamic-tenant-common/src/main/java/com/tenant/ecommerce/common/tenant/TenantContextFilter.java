package com.tenant.ecommerce.common.tenant;

import com.tenant.dynamic.ds.core.context.TenantContext;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Slf4j
@Component
@Order(1)
public class TenantContextFilter implements Filter {

    private static final String TENANT_HEADER = "X-Tenant-Id";

    private static final String[] EXCLUDED_PREFIXES = {
        "/actuator",
        "/swagger-ui",
        "/v3/api-docs",
        "/public"
    };

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest httpRequest = (HttpServletRequest) request;
        String requestUri = httpRequest.getRequestURI();

        if (isExcludedPath(requestUri)) {
            chain.doFilter(request, response);
            return;
        }

        String tenantId = httpRequest.getHeader(TENANT_HEADER);
        if (tenantId != null && !tenantId.isBlank()) {
            TenantContext.setTenantId(tenantId.trim());
            log.debug("TenantContext set to '{}' for request: {}", tenantId.trim(), requestUri);
        } else {
            log.trace("No X-Tenant-Id header present for request: {}", requestUri);
        }

        try {
            chain.doFilter(request, response);
        } finally {
            TenantContext.clearAll();
            log.trace("TenantContext cleared for request: {}", requestUri);
        }
    }

    private boolean isExcludedPath(String requestUri) {
        for (String prefix : EXCLUDED_PREFIXES) {
            if (requestUri.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }
}
