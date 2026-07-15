package com.tenant.ecommerce.common.tenant;

import com.tenant.ecommerce.common.api.ResultCode;
import com.tenant.ecommerce.common.exception.BusinessException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

public final class UserContext {

    private static final String USER_ID_HEADER = "X-User-Id";

    private UserContext() {}

    /**
     * Get the current logged-in user ID from the X-User-Id request header.
     * The header is set by the API Gateway's JwtAuthGlobalFilter from the JWT subject claim.
     *
     * @return the user ID parsed as Long
     * @throws BusinessException if the header is missing, blank, or malformed
     */
    public static Long getCurrentUserId() {
        ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attrs == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "No request context available");
        }
        HttpServletRequest request = attrs.getRequest();
        String userId = request.getHeader(USER_ID_HEADER);
        if (userId == null || userId.isBlank()) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "Missing X-User-Id header");
        }
        try {
            return Long.parseLong(userId.trim());
        } catch (NumberFormatException e) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "Invalid X-User-Id format");
        }
    }
}
