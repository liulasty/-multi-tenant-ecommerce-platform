package com.tenant.dynamic.ds.core.context;

import java.util.ArrayDeque;
import java.util.Deque;

public final class TenantContext {

    private static final ThreadLocal<Deque<String>> TENANT_HOLDER = ThreadLocal.withInitial(ArrayDeque::new);

    private TenantContext() {}

    public static void setTenantId(String tenantId) {
        Deque<String> stack = TENANT_HOLDER.get();
        stack.push(tenantId);
    }

    public static String getTenantId() {
        Deque<String> stack = TENANT_HOLDER.get();
        return stack.isEmpty() ? null : stack.peek();
    }

    public static void clear() {
        Deque<String> stack = TENANT_HOLDER.get();
        if (!stack.isEmpty()) {
            stack.pop();
        }
        if (stack.isEmpty()) {
            TENANT_HOLDER.remove();
        }
    }

    public static void clearAll() {
        TENANT_HOLDER.remove();
    }

    public static boolean hasTenantId() {
        return !TENANT_HOLDER.get().isEmpty();
    }

    public static void runWithTenant(String tenantId, Runnable task) {
        try {
            setTenantId(tenantId);
            task.run();
        } finally {
            clear();
        }
    }

    public static <T> T callWithTenant(String tenantId, java.util.concurrent.Callable<T> task) throws Exception {
        try {
            setTenantId(tenantId);
            return task.call();
        } finally {
            clear();
        }
    }
}
