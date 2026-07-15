package com.tenant.ecommerce.common.config;

import com.tenant.dynamic.ds.core.context.TenantContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.aop.interceptor.AsyncUncaughtExceptionHandler;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskDecorator;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

/**
 * Async configuration that propagates the tenant context to @Async-annotated methods.
 * <p>
 * Without this decorator, asynchronous threads lose the ThreadLocal-bound
 * {@link TenantContext}, which breaks DynamicDataSource routing, distributed
 * lock key building, and tenant-isolated cache lookups in async execution paths.
 * <p>
 * The {@link TenantContextTaskDecorator} captures the current tenant ID before
 * the async task is submitted and restores it in the worker thread, then
 * unconditionally clears the context in a {@code finally} block to prevent
 * context leakage across pooled threads.
 * <p>
 * All existing {@code @Async} methods across all services automatically use
 * this executor — no business code changes required.
 */
@Slf4j
@Configuration
@EnableAsync
public class AsyncConfig implements AsyncConfigurer {

    @Override
    public Executor getAsyncExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(Runtime.getRuntime().availableProcessors());
        executor.setMaxPoolSize(Runtime.getRuntime().availableProcessors() * 2);
        executor.setQueueCapacity(100);
        executor.setThreadNamePrefix("tenant-async-");
        executor.setTaskDecorator(new TenantContextTaskDecorator());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        return executor;
    }

    @Override
    public AsyncUncaughtExceptionHandler getAsyncUncaughtExceptionHandler() {
        return (ex, method, params) ->
                log.error("Uncaught exception in async method [{}#{}]: {}",
                        method.getDeclaringClass().getSimpleName(),
                        method.getName(),
                        ex.getMessage(),
                        ex);
    }

    /**
     * Captures the caller thread's tenant context and restores it in the
     * async worker thread, ensuring tenant isolation across asynchronous
     * execution boundaries.
     */
    static class TenantContextTaskDecorator implements TaskDecorator {

        @Override
        public Runnable decorate(Runnable task) {
            String tenantId = TenantContext.getTenantId();
            return () -> {
                try {
                    if (tenantId != null && !tenantId.isBlank()) {
                        TenantContext.setTenantId(tenantId);
                    }
                    task.run();
                } finally {
                    TenantContext.clearAll();
                }
            };
        }
    }
}
