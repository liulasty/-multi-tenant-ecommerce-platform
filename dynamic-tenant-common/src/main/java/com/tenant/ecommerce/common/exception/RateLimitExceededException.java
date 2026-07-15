package com.tenant.ecommerce.common.exception;

import com.tenant.ecommerce.common.api.ResultCode;

public class RateLimitExceededException extends BusinessException {

    public RateLimitExceededException(String message) {
        super(ResultCode.TOO_MANY_REQUESTS.getCode(), message);
    }

    public RateLimitExceededException() {
        super(ResultCode.TOO_MANY_REQUESTS.getCode(), "Rate limit exceeded. Please try again later.");
    }
}
