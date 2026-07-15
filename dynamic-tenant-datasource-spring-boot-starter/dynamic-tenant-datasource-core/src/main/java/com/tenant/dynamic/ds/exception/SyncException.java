package com.tenant.dynamic.ds.exception;

public class SyncException extends TenantException {
    public SyncException(String detail, Throwable cause) {
        super(TenantExceptionCode.SYNC_FAIL, cause, detail);
    }
}
