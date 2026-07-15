package com.tenant.dynamic.ds.core.context;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests simulating the TenantContextTaskDecorator logic from AsyncConfig.
 * Verifies: context propagation, clearAll cleanup, null-safety, and no cross-thread leakage.
 */
class TenantContextAsyncPropagationTest {

    @AfterEach
    void tearDown() {
        TenantContext.clearAll();
    }

    // === 校验3：主线程存在TenantContext时，异步子线程可正常获取租户ID ===

    @Test
    void shouldPropagateTenantContextToAsyncThread() throws Exception {
        TenantContext.setTenantId("T001");
        assertEquals("T001", TenantContext.getTenantId());

        // Simulate TaskDecorator: capture before submit, restore in worker
        String capturedTenantId = TenantContext.getTenantId();
        ExecutorService executor = Executors.newSingleThreadExecutor();
        try {
            AtomicReference<String> workerTenantId = new AtomicReference<>();
            CompletableFuture<Void> future = CompletableFuture.runAsync(() -> {
                // Simulate decorator's before-execution logic
                if (capturedTenantId != null && !capturedTenantId.isBlank()) {
                    TenantContext.setTenantId(capturedTenantId);
                }
                workerTenantId.set(TenantContext.getTenantId());
                // Simulate decorator's finally cleanup
                TenantContext.clearAll();
            }, executor);

            future.get();
            assertEquals("T001", workerTenantId.get(), "Async thread should inherit tenantId from main thread");
        } finally {
            executor.shutdown();
        }
    }

    // === 校验4：异步任务执行结束后自动clearAll()，不存在上下文内存泄漏 ===

    @Test
    void shouldClearTenantContextAfterAsyncExecution() throws Exception {
        ExecutorService executor = Executors.newSingleThreadExecutor();
        try {
            CompletableFuture<Void> future = CompletableFuture.runAsync(() -> {
                TenantContext.setTenantId("T001");
                // Simulate decorator's finally block
                TenantContext.clearAll();
                assertNull(TenantContext.getTenantId(), "Context should be null after clearAll in finally");
            }, executor);
            future.get();
        } finally {
            executor.shutdown();
        }
    }

    @Test
    void shouldNotLeakContextAcrossPooledThreads() throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(1);
        try {
            // First task: set tenant, execute, then clearAll (simulating decorator)
            CompletableFuture<Void> first = CompletableFuture.runAsync(() -> {
                String captured = "T001";
                try {
                    TenantContext.setTenantId(captured);
                } finally {
                    TenantContext.clearAll();
                }
            }, executor);
            first.get();

            // Second task: should NOT see T001 (no leakage)
            AtomicReference<String> afterClear = new AtomicReference<>();
            CompletableFuture<Void> second = CompletableFuture.runAsync(() -> {
                afterClear.set(TenantContext.getTenantId());
            }, executor);
            second.get();

            assertNull(afterClear.get(), "After clearAll, next task on pooled thread should have no tenant context");
        } finally {
            executor.shutdown();
        }
    }

    // === 校验6：主线程无租户上下文时，异步线程同样保持空 ===

    @Test
    void shouldRemainNullWhenNoTenantContextOnMainThread() throws Exception {
        assertNull(TenantContext.getTenantId());

        // Simulate: no tenant context on main thread
        String capturedTenantId = TenantContext.getTenantId();
        ExecutorService executor = Executors.newSingleThreadExecutor();
        try {
            AtomicReference<String> workerTenantId = new AtomicReference<>();
            CompletableFuture<Void> future = CompletableFuture.runAsync(() -> {
                // Simulate decorator: only set if non-null and non-blank
                if (capturedTenantId != null && !capturedTenantId.isBlank()) {
                    TenantContext.setTenantId(capturedTenantId);
                }
                workerTenantId.set(TenantContext.getTenantId());
                // Decorator's finally cleanup (safe even when no context was set)
                TenantContext.clearAll();
            }, executor);

            future.get();
            assertNull(workerTenantId.get(), "When main thread has no tenant, async thread should also have none");
        } finally {
            executor.shutdown();
        }
    }

    @Test
    void shouldHandleBlankTenantIdGracefully() throws Exception {
        TenantContext.setTenantId("   ");
        String capturedTenantId = TenantContext.getTenantId();

        ExecutorService executor = Executors.newSingleThreadExecutor();
        try {
            AtomicReference<String> workerTenantId = new AtomicReference<>();
            CompletableFuture<Void> future = CompletableFuture.runAsync(() -> {
                // Simulate decorator: blank check prevents setting whitespace
                if (capturedTenantId != null && !capturedTenantId.isBlank()) {
                    TenantContext.setTenantId(capturedTenantId);
                }
                workerTenantId.set(TenantContext.getTenantId());
                TenantContext.clearAll();
            }, executor);

            future.get();
            assertNull(workerTenantId.get(), "Blank tenantId should not be propagated to async thread");
        } finally {
            executor.shutdown();
        }
    }
}
