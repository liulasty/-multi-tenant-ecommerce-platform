package com.tenant.dynamic.ds.exception;

public enum TenantExceptionCode {

    TENANT_NOT_FOUND("TENANT_001", "Tenant not found: %s"),
    DATASOURCE_CONNECT_FAIL("DS_001", "Failed to connect to datasource: %s"),
    DATASOURCE_GET_TIMEOUT("DS_002", "Datasource connection timed out: %s"),
    CONNECTION_LEAK("DS_003", "Connection leak detected: %s"),
    SYNC_FAIL("SYNC_001", "Cluster sync failed: %s"),
    CACHE_FAIL("CACHE_001", "Cache operation failed: %s"),
    VALIDATION_FAIL("VAL_001", "Validation failed: %s");

    private final String code;
    private final String message;

    TenantExceptionCode(String code, String message) {
        this.code = code;
        this.message = message;
    }

    public String getCode() { return code; }
    public String getMessage() { return message; }

    public String format(Object... args) {
        return String.format(message, args);
    }
}
