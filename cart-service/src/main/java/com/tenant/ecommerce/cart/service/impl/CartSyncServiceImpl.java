package com.tenant.ecommerce.cart.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tenant.ecommerce.cart.dto.CartItemVO;
import com.tenant.ecommerce.cart.entity.CartItem;
import com.tenant.ecommerce.cart.mapper.CartItemMapper;
import com.tenant.ecommerce.cart.service.CartSyncService;
import com.tenant.ecommerce.common.tenant.TenantKeyHelper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class CartSyncServiceImpl implements CartSyncService {

    private static final String CART_PREFIX = "cart";
    private static final String ACTIVE_USERS_KEY = "cart:active-users";

    private final RedisTemplate<String, Object> redisTemplate;
    private final CartItemMapper cartItemMapper;
    private final ObjectMapper objectMapper;

    @Value("${cart.expiry-days:30}")
    private int expiryDays;

    @Override
    @Scheduled(cron = "${cart.sync.cron:0 */5 * * * *}")
    @Transactional(rollbackFor = Exception.class)
    public void syncCartToDb() {
        log.info("Starting periodic cart sync to database...");

        // Get all active user IDs
        Set<Object> activeUsers = redisTemplate.opsForSet().members(ACTIVE_USERS_KEY);
        if (activeUsers == null || activeUsers.isEmpty()) {
            log.debug("No active users found for cart sync");
            return;
        }

        int syncedCount = 0;
        for (Object userIdObj : activeUsers) {
            String userIdStr = userIdObj.toString();
            try {
                Long userId = Long.parseLong(userIdStr);
                syncUserCartToDb(userId);
                syncedCount++;
            } catch (NumberFormatException e) {
                log.warn("Skipping invalid user ID in active users set: {}", userIdStr);
            }
        }

        // Cleanup expired carts
        cleanupExpiredCarts();

        log.info("Cart sync completed. Processed {} active users.", syncedCount);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void syncUserCartToDb(Long userId) {
        String cartKey = TenantKeyHelper.buildRedisKey(CART_PREFIX, userId.toString());

        Map<Object, Object> entries = redisTemplate.opsForHash().entries(cartKey);
        if (entries == null || entries.isEmpty()) {
            // Cart is empty in Redis, check if we need to clear DB
            List<CartItem> dbItems = cartItemMapper.selectList(
                    new LambdaQueryWrapper<CartItem>().eq(CartItem::getUserId, userId));
            if (!dbItems.isEmpty()) {
                cartItemMapper.delete(new LambdaQueryWrapper<CartItem>().eq(CartItem::getUserId, userId));
                log.debug("Cleared DB cart entries for user {} (Redis cart is empty)", userId);
            }
            return;
        }

        // Convert Redis entries to CartItem entities
        for (Map.Entry<Object, Object> entry : entries.entrySet()) {
            try {
                String productIdStr = entry.getKey().toString();
                Long productId = Long.parseLong(productIdStr);

                CartItemVO vo = deserializeCartItem(entry.getValue());

                // Check if cart item exists in DB
                CartItem existingItem = cartItemMapper.selectOne(
                        new LambdaQueryWrapper<CartItem>()
                                .eq(CartItem::getUserId, userId)
                                .eq(CartItem::getProductId, productId));

                if (existingItem != null) {
                    // Update existing record
                    existingItem.setQuantity(vo.getQuantity());
                    existingItem.setSelected(vo.getSelected());
                    existingItem.setProductName(vo.getProductName());
                    existingItem.setProductImage(vo.getProductImage());
                    existingItem.setProductPrice(vo.getProductPrice());
                    existingItem.setUpdateTime(LocalDateTime.now());
                    cartItemMapper.updateById(existingItem);
                } else {
                    // Insert new record
                    CartItem newItem = new CartItem();
                    newItem.setUserId(userId);
                    newItem.setProductId(productId);
                    newItem.setProductName(vo.getProductName());
                    newItem.setProductImage(vo.getProductImage());
                    newItem.setProductPrice(vo.getProductPrice());
                    newItem.setQuantity(vo.getQuantity());
                    newItem.setSelected(vo.getSelected());
                    newItem.setCreateTime(LocalDateTime.now());
                    newItem.setUpdateTime(LocalDateTime.now());
                    cartItemMapper.insert(newItem);
                }
            } catch (Exception e) {
                log.error("Failed to sync cart item for user {}: {}", userId, entry.getKey(), e);
            }
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cleanupExpiredCarts() {
        log.debug("Checking for expired carts ({} days)...", expiryDays);

        LocalDateTime expiryThreshold = LocalDateTime.now().minusDays(expiryDays);

        // Delete DB entries that haven't been updated in expiryDays
        int deletedCount = cartItemMapper.delete(
                new LambdaQueryWrapper<CartItem>()
                        .lt(CartItem::getUpdateTime, expiryThreshold));

        if (deletedCount > 0) {
            log.info("Cleaned up {} expired cart items from database", deletedCount);
        }

        // Redis entries expire automatically via TTL
        // Clean up stale user references from active users set
        Set<Object> activeUsers = redisTemplate.opsForSet().members(ACTIVE_USERS_KEY);
        if (activeUsers != null) {
            for (Object userIdObj : activeUsers) {
                String cartKey = TenantKeyHelper.buildRedisKey(CART_PREFIX, userIdObj.toString());
                Long ttl = redisTemplate.getExpire(cartKey);
                // If key doesn't exist or TTL is negative (no expiry set), skip
                if (ttl != null && ttl < 0) {
                    // Key might be expired, remove from active set
                    redisTemplate.opsForSet().remove(ACTIVE_USERS_KEY, userIdObj.toString());
                }
            }
        }
    }

    private CartItemVO deserializeCartItem(Object value) {
        try {
            if (value instanceof String json) {
                return objectMapper.readValue(json, CartItemVO.class);
            }
            return objectMapper.convertValue(value, CartItemVO.class);
        } catch (Exception e) {
            log.error("Failed to deserialize cart item from value: {}", value, e);
            // Return a default item to avoid breaking the sync
            return CartItemVO.builder()
                    .quantity(0)
                    .selected(false)
                    .build();
        }
    }
}
