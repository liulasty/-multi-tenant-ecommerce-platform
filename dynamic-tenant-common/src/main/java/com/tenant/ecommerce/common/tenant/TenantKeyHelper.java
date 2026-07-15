package com.tenant.ecommerce.common.tenant;

import com.tenant.dynamic.ds.core.context.TenantContext;
import lombok.experimental.UtilityClass;

@UtilityClass
public class TenantKeyHelper {

    /**
     * Build a Redis key scoped to the current tenant.
     * Format: {tenantId}:{prefix}:{suffix}
     */
    public static String buildRedisKey(String prefix, String suffix) {
        String tenantId = resolveTenantId();
        return tenantId + ":" + prefix + ":" + suffix;
    }

    /**
     * Build a distributed lock key scoped to the current tenant.
     * Format: {tenantId}:lock:{key}
     */
    public static String buildLockKey(String key) {
        String tenantId = resolveTenantId();
        return tenantId + ":lock:" + key;
    }

    private static String resolveTenantId() {
        String tenantId = TenantContext.getTenantId();
        if (tenantId == null || tenantId.isBlank()) {
            throw new IllegalStateException("Tenant ID is not set in current context");
        }
        return tenantId;
    }
}
