package com.tenant.ecommerce.order.limit;

import com.tenant.ecommerce.common.exception.RateLimitExceededException;
import com.tenant.ecommerce.common.tenant.TenantKeyHelper;
import com.tenant.ecommerce.order.config.RateLimitConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RRateLimiter;
import org.redisson.api.RateIntervalUnit;
import org.redisson.api.RateType;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class OrderRateLimiter {

    private final RedissonClient redissonClient;
    private final RateLimitConfig rateLimitConfig;

    /**
     * Check per-user rate limit. Default max 5 orders per second per user.
     */
    public void checkUserRate(String userId) {
        String rateLimiterKey = TenantKeyHelper.buildLockKey("ratelimit:user:" + userId);
        RRateLimiter userLimiter = redissonClient.getRateLimiter(rateLimiterKey);

        // Try to set rate (only succeeds first time; subsequent calls are no-op if already configured)
        userLimiter.trySetRate(RateType.OVERALL, rateLimitConfig.getUserMaxPerSecond(), 1, RateIntervalUnit.SECONDS);

        if (!userLimiter.tryAcquire()) {
            log.warn("User rate limit exceeded for user: {}", userId);
            throw new RateLimitExceededException("Too many orders, please slow down");
        }
    }

    /**
     * Check global rate limit. Default max 100 orders per second.
     */
    public void checkGlobalRate() {
        String rateLimiterKey = TenantKeyHelper.buildLockKey("ratelimit:global");
        RRateLimiter globalLimiter = redissonClient.getRateLimiter(rateLimiterKey);

        globalLimiter.trySetRate(RateType.OVERALL, rateLimitConfig.getGlobalMaxPerSecond(), 1, RateIntervalUnit.SECONDS);

        if (!globalLimiter.tryAcquire()) {
            log.warn("Global rate limit exceeded");
            throw new RateLimitExceededException("System is busy, please try again later");
        }
    }

    /**
     * Check per-product purchase rate limit for a specific user.
     * Prevents a single user from rapidly buying the same product.
     * Default max 1 purchase attempt per second per (user + product) combination.
     */
    public void checkProductRate(String userId, Long productId) {
        String rateLimiterKey = TenantKeyHelper.buildLockKey("ratelimit:product:" + userId + ":" + productId);
        RRateLimiter productLimiter = redissonClient.getRateLimiter(rateLimiterKey);

        productLimiter.trySetRate(RateType.OVERALL, 1, 1, RateIntervalUnit.SECONDS);

        if (!productLimiter.tryAcquire()) {
            log.warn("Product rate limit exceeded for user: {}, product: {}", userId, productId);
            throw new RateLimitExceededException("Purchase too frequent for this item, please slow down");
        }
    }
}
