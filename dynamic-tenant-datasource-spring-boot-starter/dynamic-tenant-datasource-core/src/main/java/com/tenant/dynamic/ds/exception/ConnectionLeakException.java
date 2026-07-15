package com.tenant.dynamic.ds.exception;

public class ConnectionLeakException extends TenantException {
    public ConnectionLeakException(String message) {
        super(TenantExceptionCode.CONNECTION_LEAK, message);
    }
}
