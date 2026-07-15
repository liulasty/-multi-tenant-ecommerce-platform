package com.tenant.dynamic.ds.exception;

public class TenantException extends RuntimeException {
    private final String code;

    public TenantException(TenantExceptionCode exceptionCode, Object... args) {
        super(exceptionCode.format(args));
        this.code = exceptionCode.getCode();
    }

    public TenantException(TenantExceptionCode exceptionCode, Throwable cause, Object... args) {
        super(exceptionCode.format(args), cause);
        this.code = exceptionCode.getCode();
    }

    public String getCode() { return code; }
}
