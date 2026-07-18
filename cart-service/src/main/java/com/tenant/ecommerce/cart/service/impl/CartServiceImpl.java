package com.tenant.ecommerce.cart.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tenant.ecommerce.cart.dto.CartAddRequest;
import com.tenant.ecommerce.cart.dto.CartItemVO;
import com.tenant.ecommerce.cart.dto.CartSummaryVO;
import com.tenant.ecommerce.cart.dto.CartUpdateRequest;
import com.tenant.ecommerce.cart.entity.ProductEntity;
import com.tenant.ecommerce.cart.mapper.ProductMapper;
import com.tenant.ecommerce.cart.service.CartService;
import com.tenant.ecommerce.common.api.ResultCode;
import com.tenant.ecommerce.common.exception.BusinessException;
import com.tenant.ecommerce.common.tenant.TenantKeyHelper;
import com.tenant.ecommerce.common.tenant.UserContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CartServiceImpl implements CartService {

    private static final String CART_PREFIX = "cart";
    private static final String ACTIVE_USERS_KEY = "cart:active-users";
    private static final long CART_TTL_DAYS = 30;
    private static final long ACTIVE_USER_TTL_HOURS = 24;

    private final RedisTemplate<String, Object> redisTemplate;
    private final ObjectMapper objectMapper;
    private final ProductMapper productMapper;

    @Override
    public CartItemVO addToCart(CartAddRequest request) {
        // Validate product exists and fetch authoritative data from database
        ProductEntity product = productMapper.selectById(request.getProductId());
        if (product == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "Product not found: " + request.getProductId());
        }
        if (product.getStatus() != 1) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "Product is not available: " + request.getProductId());
        }

        Long userId = getCurrentUserId();
        String cartKey = buildCartKey(userId);
        String field = request.getProductId().toString();

        // Use authoritative product data, ignore client-provided price/name/image
        Object existingValue = redisTemplate.opsForHash().get(cartKey, field);
        CartItemVO cartItem;
        if (existingValue != null) {
            cartItem = deserializeCartItem(existingValue);
            cartItem.setQuantity(cartItem.getQuantity() + request.getQuantity());
        } else {
            cartItem = CartItemVO.builder()
                    .productId(product.getId())
                    .productName(product.getProductName())
                    .productImage(product.getImageUrl())
                    .productPrice(product.getPrice())
                    .quantity(request.getQuantity())
                    .selected(true)
                    .build();
        }

        // Validate stock availability
        if (cartItem.getQuantity() > 999) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "Quantity exceeds limit");
        }

        redisTemplate.opsForHash().put(cartKey, field, serializeCartItem(cartItem));
        redisTemplate.expire(cartKey, CART_TTL_DAYS, TimeUnit.DAYS);

        redisTemplate.opsForSet().add(ACTIVE_USERS_KEY, userId.toString());
        redisTemplate.expire(ACTIVE_USERS_KEY, CART_TTL_DAYS, TimeUnit.DAYS);

        log.debug("Added product {} (qty: {}) to cart for user {}", request.getProductId(), request.getQuantity(), userId);
        return cartItem;
    }

    @Override
    public void removeFromCart(Long productId) {
        Long userId = getCurrentUserId();
        String cartKey = buildCartKey(userId);
        String field = productId.toString();

        Long removed = redisTemplate.boundHashOps(cartKey).delete(field);
        if (removed == 0) {
            log.warn("Product {} not found in cart for user {}", productId, userId);
        } else {
            log.debug("Removed product {} from cart for user {}", productId, userId);
        }
    }

    @Override
    public CartItemVO updateQuantity(Long productId, CartUpdateRequest request) {
        Long userId = getCurrentUserId();
        String cartKey = buildCartKey(userId);
        String field = productId.toString();

        Object existingValue = redisTemplate.opsForHash().get(cartKey, field);
        if (existingValue == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "Product not found in cart: " + productId);
        }

        CartItemVO cartItem = deserializeCartItem(existingValue);

        if (request.getQuantity() <= 0) {
            // Remove item if quantity is 0
            redisTemplate.boundHashOps(cartKey).delete(field);
            log.debug("Removed product {} from cart (qty set to 0)", productId);
            return cartItem;
        }

        cartItem.setQuantity(request.getQuantity());
        redisTemplate.opsForHash().put(cartKey, field, serializeCartItem(cartItem));
        redisTemplate.expire(cartKey, CART_TTL_DAYS, TimeUnit.DAYS);

        log.debug("Updated product {} quantity to {} for user {}", productId, request.getQuantity(), userId);
        return cartItem;
    }

    @Override
    public List<CartItemVO> getCartItems() {
        Long userId = getCurrentUserId();
        String cartKey = buildCartKey(userId);

        Map<Object, Object> entries = redisTemplate.opsForHash().entries(cartKey);
        if (entries == null || entries.isEmpty()) {
            return new ArrayList<>();
        }

        return entries.values().stream()
                .map(this::deserializeCartItem)
                .collect(Collectors.toList());
    }

    @Override
    public CartSummaryVO getCartSummary() {
        List<CartItemVO> items = getCartItems();

        int totalCount = 0;
        BigDecimal totalPrice = BigDecimal.ZERO;
        int selectedCount = 0;
        BigDecimal selectedTotalPrice = BigDecimal.ZERO;

        for (CartItemVO item : items) {
            totalCount += item.getQuantity();
            BigDecimal itemTotal = item.getProductPrice()
                    .multiply(BigDecimal.valueOf(item.getQuantity()));
            totalPrice = totalPrice.add(itemTotal);

            if (Boolean.TRUE.equals(item.getSelected())) {
                selectedCount += item.getQuantity();
                selectedTotalPrice = selectedTotalPrice.add(itemTotal);
            }
        }

        return CartSummaryVO.builder()
                .totalCount(totalCount)
                .totalPrice(totalPrice)
                .selectedCount(selectedCount)
                .selectedTotalPrice(selectedTotalPrice)
                .build();
    }

    @Override
    public CartItemVO toggleSelect(Long productId, boolean selected) {
        Long userId = getCurrentUserId();
        String cartKey = buildCartKey(userId);
        String field = productId.toString();

        Object existingValue = redisTemplate.opsForHash().get(cartKey, field);
        if (existingValue == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "Product not found in cart: " + productId);
        }

        CartItemVO cartItem = deserializeCartItem(existingValue);
        cartItem.setSelected(selected);
        redisTemplate.opsForHash().put(cartKey, field, serializeCartItem(cartItem));
        redisTemplate.expire(cartKey, CART_TTL_DAYS, TimeUnit.DAYS);

        log.debug("Toggled select for product {} to {} for user {}", productId, selected, userId);
        return cartItem;
    }

    @Override
    public void selectAll(boolean selected) {
        Long userId = getCurrentUserId();
        String cartKey = buildCartKey(userId);

        Map<Object, Object> entries = redisTemplate.opsForHash().entries(cartKey);
        if (entries == null || entries.isEmpty()) {
            return;
        }

        for (Map.Entry<Object, Object> entry : entries.entrySet()) {
            CartItemVO cartItem = deserializeCartItem(entry.getValue());
            cartItem.setSelected(selected);
            redisTemplate.opsForHash().put(cartKey, entry.getKey(), serializeCartItem(cartItem));
        }

        redisTemplate.expire(cartKey, CART_TTL_DAYS, TimeUnit.DAYS);
        log.debug("Set all items selected={} for user {}", selected, userId);
    }

    @Override
    public List<CartItemVO> getSelectedItems() {
        return getCartItems().stream()
                .filter(item -> Boolean.TRUE.equals(item.getSelected()))
                .collect(Collectors.toList());
    }

    @Override
    public void clearCart() {
        Long userId = getCurrentUserId();
        String cartKey = buildCartKey(userId);

        redisTemplate.delete(cartKey);
        log.debug("Cleared cart for user {}", userId);
    }

    private String buildCartKey(Long userId) {
        return TenantKeyHelper.buildRedisKey(CART_PREFIX, userId.toString());
    }

    private Long getCurrentUserId() {
        return UserContext.getCurrentUserId();
    }

    private String serializeCartItem(CartItemVO item) {
        try {
            return objectMapper.writeValueAsString(item);
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize cart item", e);
            throw new RuntimeException("Failed to serialize cart item", e);
        }
    }

    private CartItemVO deserializeCartItem(Object value) {
        try {
            if (value instanceof String json) {
                return objectMapper.readValue(json, CartItemVO.class);
            }
            // Fallback: try using the object mapper directly
            return objectMapper.convertValue(value, CartItemVO.class);
        } catch (Exception e) {
            log.error("Failed to deserialize cart item from value: {}", value, e);
            throw new RuntimeException("Failed to deserialize cart item", e);
        }
    }
}
