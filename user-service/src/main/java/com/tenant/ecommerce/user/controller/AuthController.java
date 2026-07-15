package com.tenant.ecommerce.user.controller;

import com.tenant.ecommerce.common.api.Result;
import com.tenant.ecommerce.user.dto.LoginRequest;
import com.tenant.ecommerce.user.dto.LoginResponse;
import com.tenant.ecommerce.user.dto.PasswordChangeRequest;
import com.tenant.ecommerce.user.dto.RegisterRequest;
import com.tenant.ecommerce.user.entity.User;
import com.tenant.ecommerce.user.service.AuthService;
import com.tenant.ecommerce.user.service.UserService;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final UserService userService;

    @PostMapping("/register")
    public Result<Map<String, Object>> register(@Valid @RequestBody RegisterRequest request) {
        User user = userService.register(request);
        Map<String, Object> data = new HashMap<>();
        data.put("userId", user.getId());
        data.put("username", user.getUsername());
        return Result.success("Registration successful", data);
    }

    @PostMapping("/login")
    public Result<LoginResponse> login(@Valid @RequestBody LoginRequest request,
                                       HttpServletRequest httpRequest) {
        String clientIp = getClientIp(httpRequest);
        LoginResponse response = authService.login(request, clientIp);
        return Result.success(response);
    }

    @PostMapping("/logout")
    public Result<Void> logout(@RequestHeader("Authorization") String token) {
        // Strip "Bearer " prefix if present
        String jwt = stripBearerPrefix(token);
        authService.logout(jwt);
        return Result.success();
    }

    @PostMapping("/refresh")
    public Result<LoginResponse> refresh(@RequestHeader("Authorization") String token) {
        String jwt = stripBearerPrefix(token);
        LoginResponse response = authService.refreshToken(jwt);
        return Result.success(response);
    }

    @PostMapping("/change-password")
    public Result<Void> changePassword(
            @RequestHeader("X-User-Id") Long userId,
            @Valid @RequestBody PasswordChangeRequest request) {
        return authService.changePassword(userId, request);
    }

    @GetMapping("/validate")
    public Result<Map<String, Object>> validateToken(@RequestParam String token) {
        Claims claims = authService.validateToken(token);
        Map<String, Object> data = new HashMap<>();
        data.put("userId", Long.parseLong(claims.getSubject()));
        data.put("username", claims.get("username"));
        data.put("tenantId", claims.get("tenantId"));
        return Result.success(data);
    }

    private String stripBearerPrefix(String token) {
        if (token != null && token.startsWith("Bearer ")) {
            return token.substring(7);
        }
        return token;
    }

    private String getClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isBlank() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("Proxy-Client-IP");
        }
        if (ip == null || ip.isBlank() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("WL-Proxy-Client-IP");
        }
        if (ip == null || ip.isBlank() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        // In case of multiple IPs in X-Forwarded-For, take the first
        if (ip != null && ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        return ip;
    }
}
