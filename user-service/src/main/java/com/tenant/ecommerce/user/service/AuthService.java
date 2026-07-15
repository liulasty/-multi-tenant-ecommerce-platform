package com.tenant.ecommerce.user.service;

import com.tenant.ecommerce.common.api.Result;
import com.tenant.ecommerce.user.dto.LoginRequest;
import com.tenant.ecommerce.user.dto.LoginResponse;
import com.tenant.ecommerce.user.dto.PasswordChangeRequest;
import io.jsonwebtoken.Claims;

public interface AuthService {

    LoginResponse login(LoginRequest request, String clientIp);

    Claims validateToken(String token);

    void logout(String token);

    LoginResponse refreshToken(String token);

    Result<Void> changePassword(Long userId, PasswordChangeRequest request);
}
