package com.tenant.dynamic.ds.core.context;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import static org.junit.jupiter.api.Assertions.*;

class TenantContextTest {

    @AfterEach
    void tearDown() {
        TenantContext.clearAll();
    }

    @Test
    void shouldSetAndGetTenantId() {
        TenantContext.setTenantId("tenant-1");
        assertEquals("tenant-1", TenantContext.getTenantId());
    }

    @Test
    void shouldReturnNullWhenNoTenantSet() {
        assertNull(TenantContext.getTenantId());
    }

    @Test
    void shouldClearTenantId() {
        TenantContext.setTenantId("tenant-1");
        TenantContext.clear();
        assertNull(TenantContext.getTenantId());
    }

    @Test
    void shouldSupportStackedTenantIds() {
        TenantContext.setTenantId("outer");
        TenantContext.setTenantId("inner");
        assertEquals("inner", TenantContext.getTenantId());
        TenantContext.clear();
        assertEquals("outer", TenantContext.getTenantId());
        TenantContext.clear();
        assertNull(TenantContext.getTenantId());
    }

    @Test
    void shouldNotLeakTenantAcrossThreads() throws Exception {
        TenantContext.setTenantId("main-tenant");
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            CompletableFuture<String> future1 = CompletableFuture.supplyAsync(() -> {
                TenantContext.setTenantId("worker-1");
                try { Thread.sleep(100); } catch (InterruptedException ignored) {}
                return TenantContext.getTenantId();
            }, executor);
            CompletableFuture<String> future2 = CompletableFuture.supplyAsync(() -> {
                TenantContext.setTenantId("worker-2");
                try { Thread.sleep(50); } catch (InterruptedException ignored) {}
                return TenantContext.getTenantId();
            }, executor);
            assertEquals("worker-1", future1.get());
            assertEquals("worker-2", future2.get());
            assertEquals("main-tenant", TenantContext.getTenantId());
        } finally {
            executor.shutdown();
        }
    }

    @Test
    void shouldRunWithTenantAndAutoClean() {
        TenantContext.runWithTenant("run-tenant", () -> {
            assertEquals("run-tenant", TenantContext.getTenantId());
        });
        assertNull(TenantContext.getTenantId());
    }

    @Test
    void shouldSupportNestedRunWithTenant() {
        TenantContext.runWithTenant("outer", () -> {
            assertEquals("outer", TenantContext.getTenantId());
            TenantContext.runWithTenant("inner", () -> {
                assertEquals("inner", TenantContext.getTenantId());
            });
            assertEquals("outer", TenantContext.getTenantId());
        });
        assertNull(TenantContext.getTenantId());
    }
}
