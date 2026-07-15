package com.tenant.ecommerce.common.exception;

import com.tenant.ecommerce.common.api.ResultCode;

public class LockAcquisitionException extends BusinessException {

    public LockAcquisitionException(String message) {
        super(ResultCode.TOO_MANY_REQUESTS.getCode(), message);
    }

    public LockAcquisitionException(String key, long timeoutMs) {
        super(ResultCode.TOO_MANY_REQUESTS.getCode(),
              "Failed to acquire lock for key: " + key + " within " + timeoutMs + "ms");
    }
}
