package com.tenant.dynamic.ds.exception;

public class TenantNotFoundException extends TenantException {
    public TenantNotFoundException(String tenantId) {
        super(TenantExceptionCode.TENANT_NOT_FOUND, tenantId);
    }
}
