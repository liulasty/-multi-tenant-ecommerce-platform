package com.tenant.dynamic.ds.util;

import java.util.regex.Pattern;

public final class TenantIdValidator {

    private static final Pattern TENANT_ID_PATTERN = Pattern.compile("^[a-zA-Z0-9_-]{1,64}$");

    private TenantIdValidator() {}

    public static boolean isValid(String tenantId) {
        return tenantId != null && TENANT_ID_PATTERN.matcher(tenantId).matches();
    }

    public static void validate(String tenantId) {
        if (!isValid(tenantId)) {
            throw new IllegalArgumentException(
                "Invalid tenant ID: '" + tenantId + "'. Must be 1-64 chars, alphanumeric, underscore, or hyphen.");
        }
    }
}
