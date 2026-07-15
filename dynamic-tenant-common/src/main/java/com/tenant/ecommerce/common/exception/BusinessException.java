package com.tenant.ecommerce.common.exception;

import com.tenant.ecommerce.common.api.ResultCode;
import lombok.Getter;

@Getter
public class BusinessException extends RuntimeException {

    private final int errorCode;

    public BusinessException(String message) {
        super(message);
        this.errorCode = ResultCode.INTERNAL_ERROR.getCode();
    }

    public BusinessException(int errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public BusinessException(ResultCode resultCode) {
        super(resultCode.getMessage());
        this.errorCode = resultCode.getCode();
    }

    public BusinessException(ResultCode resultCode, String message) {
        super(message);
        this.errorCode = resultCode.getCode();
    }

    public BusinessException(String message, Throwable cause) {
        super(message, cause);
        this.errorCode = ResultCode.INTERNAL_ERROR.getCode();
    }
}
