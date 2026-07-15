package com.tenant.ecommerce.user.service.impl;

import com.tenant.dynamic.ds.core.context.TenantContext;
import com.tenant.ecommerce.common.api.Result;
import com.tenant.ecommerce.common.api.ResultCode;
import com.tenant.ecommerce.common.exception.BusinessException;
import com.tenant.ecommerce.common.exception.RateLimitExceededException;
import com.tenant.ecommerce.user.config.JwtConfig;
import com.tenant.ecommerce.user.dto.LoginRequest;
import com.tenant.ecommerce.user.dto.LoginResponse;
import com.tenant.ecommerce.user.dto.PasswordChangeRequest;
import com.tenant.ecommerce.user.entity.User;
import com.tenant.ecommerce.user.mapper.UserMapper;
import com.tenant.ecommerce.user.service.AuthService;
import io.jsonwebtoken.Claims;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private static final String TOKEN_KEY_PREFIX = "token:";
    private static final String LOGIN_RATE_IP_PREFIX = "login:rate:ip:";
    private static final String LOGIN_RATE_USER_PREFIX = "login:rate:user:";

    private static final long TOKEN_TTL_HOURS = 24;
    private static final long IP_RATE_TTL_SECONDS = 60; // 1 minute window
    private static final long USER_RATE_TTL_MINUTES = 15; // 15 minute window
    private static final int IP_RATE_MAX_ATTEMPTS = 10;
    private static final int USER_RATE_MAX_ATTEMPTS = 5;

    private final UserMapper userMapper;
    private final RedisTemplate<String, Object> redisTemplate;
    private final JwtConfig jwtConfig;
    private final BCryptPasswordEncoder passwordEncoder;

    @Value("${user.rate-limit.login-max-per-minute:10}")
    private int loginMaxPerMinute;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public LoginResponse login(LoginRequest request, String clientIp) {
        // 1. Rate limit check by IP
        checkIpRateLimit(clientIp);

        // 2. Find user by username
        User user = userMapper.findByUsername(request.getUsername());
        if (user == null) {
            log.warn("Login failed: user not found - username={}, ip={}", request.getUsername(), clientIp);
            throw new BusinessException(ResultCode.UNAUTHORIZED, "Invalid username or password");
        }

        // Check if user is disabled
        if (user.getStatus() == null || user.getStatus() == 0) {
            log.warn("Login failed: user disabled - username={}, id={}", request.getUsername(), user.getId());
            throw new BusinessException(ResultCode.FORBIDDEN, "Account is disabled");
        }

        // 3. Rate limit check by username (failed attempts)
        checkUserRateLimit(request.getUsername());

        // 4. Verify password with BCrypt
        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            // Record failed attempt for username-based rate limiting
            recordFailedAttempt(request.getUsername());
            log.warn("Login failed: invalid password - username={}, ip={}", request.getUsername(), clientIp);
            throw new BusinessException(ResultCode.UNAUTHORIZED, "Invalid username or password");
        }

        // Clear failed attempts record on successful login
        clearFailedAttempts(request.getUsername());

        // 5. Generate JWT token (include userId, username, tenantId from TenantContext)
        String tenantId = TenantContext.getTenantId();
        String token = jwtConfig.generateToken(user.getId(), user.getUsername(), tenantId);

        // 6. Cache token in Redis
        String tokenKey = TOKEN_KEY_PREFIX + user.getId();
        redisTemplate.opsForValue().set(tokenKey, token, TOKEN_TTL_HOURS, TimeUnit.HOURS);

        // 7. Update lastLoginTime
        user.setLastLoginTime(LocalDateTime.now());
        userMapper.updateById(user);

        log.info("User logged in: username={}, id={}, tenantId={}", user.getUsername(), user.getId(), tenantId);

        // 8. Return LoginResponse
        return LoginResponse.builder()
                .token(token)
                .userId(user.getId())
                .username(user.getUsername())
                .nickName(user.getNickName())
                .avatar(user.getAvatar())
                .needChangePwd(user.getNeedChangePwd())
                .build();
    }

    @Override
    public Claims validateToken(String token) {
        if (token == null || token.isBlank()) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "Token is required");
        }

        // Parse JWT
        Claims claims = jwtConfig.parseToken(token);
        if (claims == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "Invalid or expired token");
        }

        // Verify token exists in Redis (not revoked)
        Long userId = Long.parseLong(claims.getSubject());
        String tokenKey = TOKEN_KEY_PREFIX + userId;
        Object cachedToken = redisTemplate.opsForValue().get(tokenKey);

        if (cachedToken == null || !cachedToken.toString().equals(token)) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "Token has been revoked or expired");
        }

        return claims;
    }

    @Override
    public void logout(String token) {
        if (token == null || token.isBlank()) {
            return;
        }

        Claims claims = jwtConfig.parseToken(token);
        if (claims != null) {
            Long userId = Long.parseLong(claims.getSubject());
            String tokenKey = TOKEN_KEY_PREFIX + userId;
            redisTemplate.delete(tokenKey);
            log.info("User logged out: userId={}", userId);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public LoginResponse refreshToken(String token) {
        // Validate current token
        Claims claims = validateToken(token);

        Long userId = Long.parseLong(claims.getSubject());
        String username = claims.get("username", String.class);
        String tenantId = claims.get("tenantId", String.class);

        // Remove old token
        String tokenKey = TOKEN_KEY_PREFIX + userId;
        redisTemplate.delete(tokenKey);

        // Generate new token
        String newToken = jwtConfig.generateToken(userId, username, tenantId);

        // Cache new token
        redisTemplate.opsForValue().set(tokenKey, newToken, TOKEN_TTL_HOURS, TimeUnit.HOURS);

        log.info("Token refreshed: userId={}", userId);

        // Return user info
        User user = userMapper.selectById(userId);
        return LoginResponse.builder()
                .token(newToken)
                .userId(user.getId())
                .username(user.getUsername())
                .nickName(user.getNickName())
                .avatar(user.getAvatar())
                .needChangePwd(user.getNeedChangePwd())
                .build();
    }

    @Override
    public Result<Void> changePassword(Long userId, PasswordChangeRequest request) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            return Result.failure(404, "用户不存在");
        }
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        if (!encoder.matches(request.getOldPassword(), user.getPasswordHash())) {
            return Result.failure(400, "旧密码不正确");
        }
        user.setPasswordHash(encoder.encode(request.getNewPassword()));
        user.setNeedChangePwd(false);  // 修改密码后清除标记
        userMapper.updateById(user);
        // 使该用户所有 Token 失效 (可选: 删除 Redis 中的 token)
        redisTemplate.delete(TOKEN_KEY_PREFIX + userId);
        return Result.success();
    }

    /**
     * Check IP-based rate limit for login attempts.
     * Max {@link #loginMaxPerMinute} attempts per minute per IP.
     */
    private void checkIpRateLimit(String clientIp) {
        if (clientIp == null || clientIp.isBlank()) {
            return;
        }

        String rateKey = "login:rate:ip:" + clientIp;
        Long attempts = redisTemplate.opsForValue().increment(rateKey);

        if (attempts != null && attempts == 1) {
            // First attempt - set TTL
            redisTemplate.expire(rateKey, IP_RATE_TTL_SECONDS, TimeUnit.SECONDS);
        }

        if (attempts != null && attempts > loginMaxPerMinute) {
            log.warn("IP rate limit exceeded: ip={}, attempts={}", clientIp, attempts);
            throw new RateLimitExceededException("Too many login attempts from this IP. Please try again later.");
        }
    }

    /**
     * Check username-based rate limit (failed attempts).
     * Account gets temporarily locked after {@link #USER_RATE_MAX_ATTEMPTS} failures.
     */
    private void checkUserRateLimit(String username) {
        String rateKey = LOGIN_RATE_USER_PREFIX + username;
        Object value = redisTemplate.opsForValue().get(rateKey);

        if (value != null) {
            int failedAttempts;
            try {
                failedAttempts = Integer.parseInt(value.toString());
            } catch (NumberFormatException e) {
                return;
            }

            if (failedAttempts >= USER_RATE_MAX_ATTEMPTS) {
                log.warn("User rate limit exceeded: username={}, failedAttempts={}", username, failedAttempts);
                throw new RateLimitExceededException(
                        "Account temporarily locked due to too many failed login attempts. Please try again in 15 minutes.");
            }
        }
    }

    /**
     * Record a failed login attempt for username-based rate limiting.
     */
    private void recordFailedAttempt(String username) {
        String rateKey = LOGIN_RATE_USER_PREFIX + username;
        Long attempts = redisTemplate.opsForValue().increment(rateKey);

        if (attempts != null && attempts == 1) {
            redisTemplate.expire(rateKey, USER_RATE_TTL_MINUTES, TimeUnit.MINUTES);
        }

        log.debug("Failed login attempt recorded: username={}, attempts={}", username, attempts);
    }

    /**
     * Clear failed attempts record on successful login.
     */
    private void clearFailedAttempts(String username) {
        String rateKey = LOGIN_RATE_USER_PREFIX + username;
        redisTemplate.delete(rateKey);
    }
}
