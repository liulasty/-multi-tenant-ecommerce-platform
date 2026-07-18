package com.tenant.ecommerce.admin.monitor;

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
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Component
@Order(0)
public class QpsTracker implements Filter {

    private static final String TENANT_HEADER = "X-Tenant-Id";

    private final Map<String, Deque<Long>> requestTimestamps = new ConcurrentHashMap<>();

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest httpRequest = (HttpServletRequest) request;
        String tenantId = httpRequest.getHeader(TENANT_HEADER);

        if (tenantId != null && !tenantId.isBlank()) {
            long now = System.currentTimeMillis();
            requestTimestamps.computeIfAbsent(tenantId, k -> new ArrayDeque<>()).addLast(now);
        }

        chain.doFilter(request, response);
    }

    public double getQps(String tenantId) {
        Deque<Long> deque = requestTimestamps.get(tenantId);
        if (deque == null || deque.isEmpty()) {
            return 0.0;
        }

        long cutoff = System.currentTimeMillis() - 60_000;
        synchronized (deque) {
            while (!deque.isEmpty() && deque.peekFirst() < cutoff) {
                deque.pollFirst();
            }
            return deque.size() / 60.0;
        }
    }

    public void evict(String tenantId) {
        requestTimestamps.remove(tenantId);
    }
}
