package com.tenant.ecommerce.gateway.filter;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SecurityHeadersGlobalFilterTest {

    private Environment environment;
    private GatewayFilterChain chain;

    @BeforeEach
    void setUp() {
        environment = mock(Environment.class);
        when(environment.getActiveProfiles()).thenReturn(new String[]{"dev"});
        chain = mock(GatewayFilterChain.class);
        when(chain.filter(any(ServerWebExchange.class))).thenReturn(Mono.empty());
    }

    @Test
    void shouldSetAllSecurityHeadersInDevMode() {
        SecurityHeadersGlobalFilter filter = new SecurityHeadersGlobalFilter(environment);
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/test").build());
        HttpHeaders headers = exchange.getResponse().getHeaders();

        filter.filter(exchange, chain).block();

        assertEquals("nosniff", headers.getFirst("X-Content-Type-Options"));
        assertEquals("DENY", headers.getFirst("X-Frame-Options"));
        assertEquals("1; mode=block", headers.getFirst("X-XSS-Protection"));
        assertEquals("max-age=0", headers.getFirst("Strict-Transport-Security"));

        String csp = headers.getFirst("Content-Security-Policy");
        assertNotNull(csp);
        assertTrue(csp.contains("default-src 'self'"), "CSP should contain default-src");
        assertTrue(csp.contains("report-uri /csp-report"), "CSP should include report-uri");

        assertEquals("strict-origin-when-cross-origin", headers.getFirst("Referrer-Policy"));
        assertEquals("none", headers.getFirst("X-Permitted-Cross-Domain-Policies"));
        assertNull(headers.getFirst("Server"), "Server header should be removed");
        assertNull(headers.getFirst("X-Powered-By"), "X-Powered-By should be removed");
    }

    @Test
    void shouldUseProductionHstsInProdProfile() {
        when(environment.getActiveProfiles()).thenReturn(new String[]{"prod"});
        SecurityHeadersGlobalFilter prodFilter = new SecurityHeadersGlobalFilter(environment);

        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/test").build());
        HttpHeaders headers = exchange.getResponse().getHeaders();

        prodFilter.filter(exchange, chain).block();

        String hsts = headers.getFirst("Strict-Transport-Security");
        assertTrue(hsts.startsWith("max-age=31536000"),
                "Production HSTS should be 1 year, got: " + hsts);
        assertTrue(hsts.contains("includeSubDomains"),
                "Production HSTS should include subdomains");
    }
}
