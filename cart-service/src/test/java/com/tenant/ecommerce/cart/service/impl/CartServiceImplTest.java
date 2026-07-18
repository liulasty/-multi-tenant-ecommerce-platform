package com.tenant.ecommerce.cart.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tenant.dynamic.ds.core.context.TenantContext;
import com.tenant.ecommerce.cart.dto.CartAddRequest;
import com.tenant.ecommerce.cart.dto.CartItemVO;
import com.tenant.ecommerce.cart.dto.CartSummaryVO;
import com.tenant.ecommerce.cart.dto.CartUpdateRequest;
import com.tenant.ecommerce.cart.entity.ProductEntity;
import com.tenant.ecommerce.cart.mapper.ProductMapper;
import com.tenant.ecommerce.common.api.ResultCode;
import com.tenant.ecommerce.common.exception.BusinessException;
import com.tenant.ecommerce.common.tenant.UserContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.redis.core.BoundHashOperations;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.SetOperations;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CartServiceImplTest {

    @Mock private RedisTemplate<String, Object> redisTemplate;
    @Mock private HashOperations<String, Object, Object> hashOps;
    @Mock private SetOperations<String, Object> setOps;
    @Mock private BoundHashOperations<String, Object, Object> boundHashOps;
    @Mock private ProductMapper productMapper;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private CartServiceImpl cartService;
    private MockedStatic<UserContext> userContextMock;

    private ProductEntity createProduct(Long id, String name, BigDecimal price) {
        ProductEntity p = new ProductEntity();
        p.setId(id);
        p.setProductName(name);
        p.setPrice(price);
        p.setImageUrl("https://example.com/img.png");
        p.setStatus(1);
        return p;
    }

    @BeforeEach
    void setUp() {
        TenantContext.setTenantId("T001");
        userContextMock = mockStatic(UserContext.class);
        userContextMock.when(UserContext::getCurrentUserId).thenReturn(1L);

        when(redisTemplate.opsForHash()).thenReturn(hashOps);
        when(redisTemplate.opsForSet()).thenReturn(setOps);
        when(redisTemplate.boundHashOps(anyString())).thenReturn(boundHashOps);

        cartService = new CartServiceImpl(redisTemplate, objectMapper, productMapper);
    }

    @AfterEach
    void tearDown() {
        userContextMock.close();
        TenantContext.clearAll();
    }

    // ==================== addToCart ====================

    @Test
    void addToCart_NewItem() {
        CartAddRequest request = new CartAddRequest();
        request.setProductId(1001L);
        request.setProductName("Fake Name");
        request.setProductPrice(BigDecimal.valueOf(0.01));
        request.setQuantity(2);

        ProductEntity product = createProduct(1001L, "Real Product", BigDecimal.valueOf(29.99));
        when(productMapper.selectById(1001L)).thenReturn(product);
        when(hashOps.get(anyString(), eq("1001"))).thenReturn(null);

        CartItemVO result = cartService.addToCart(request);

        // Verify authoritative product data is used, not client-provided values
        assertEquals(1001L, result.getProductId());
        assertEquals("Real Product", result.getProductName());
        assertEquals(0, BigDecimal.valueOf(29.99).compareTo(result.getProductPrice()));
        assertEquals(2, result.getQuantity());
        assertTrue(result.getSelected());

        verify(hashOps).put(anyString(), eq("1001"), anyString());
        verify(redisTemplate, times(2)).expire(anyString(), eq(30L), eq(TimeUnit.DAYS));
    }

    @Test
    void addToCart_ExistingItem_IncrementsQuantity() {
        CartAddRequest request = new CartAddRequest();
        request.setProductId(1001L);
        request.setQuantity(3);

        ProductEntity product = createProduct(1001L, "Real Product", BigDecimal.valueOf(29.99));
        when(productMapper.selectById(1001L)).thenReturn(product);

        CartItemVO existing = CartItemVO.builder()
                .productId(1001L).productName("Real Product")
                .productPrice(BigDecimal.valueOf(29.99))
                .quantity(2).selected(true).build();
        String existingJson = serialize(existing);
        when(hashOps.get(anyString(), eq("1001"))).thenReturn(existingJson);

        CartItemVO result = cartService.addToCart(request);

        assertEquals(5, result.getQuantity()); // 2 + 3
    }

    @Test
    void addToCart_ProductNotFound_ThrowsException() {
        CartAddRequest request = new CartAddRequest();
        request.setProductId(9999L);
        request.setQuantity(1);

        when(productMapper.selectById(9999L)).thenReturn(null);

        assertThrows(BusinessException.class, () -> cartService.addToCart(request));
    }

    @Test
    void addToCart_ProductDisabled_ThrowsException() {
        CartAddRequest request = new CartAddRequest();
        request.setProductId(1001L);
        request.setQuantity(1);

        ProductEntity product = createProduct(1001L, "Disabled", BigDecimal.TEN);
        product.setStatus(2); // DISABLED
        when(productMapper.selectById(1001L)).thenReturn(product);

        assertThrows(BusinessException.class, () -> cartService.addToCart(request));
    }

    // ==================== removeFromCart ====================

    @Test
    void removeFromCart_Success() {
        cartService.removeFromCart(1001L); // should not throw
        verify(boundHashOps).delete(eq("1001"));
    }

    @Test
    void removeFromCart_NonExistentProduct() {
        cartService.removeFromCart(9999L); // should not throw
        verify(boundHashOps).delete(eq("9999"));
    }

    // ==================== updateQuantity ====================

    @Test
    void updateQuantity_ZeroRemovesItem() {
        CartItemVO existing = CartItemVO.builder()
                .productId(1001L).quantity(5).selected(true).build();
        when(hashOps.get(anyString(), eq("1001"))).thenReturn(serialize(existing));

        CartUpdateRequest req = new CartUpdateRequest();
        req.setQuantity(0);

        CartItemVO result = cartService.updateQuantity(1001L, req);

        assertEquals(5, result.getQuantity()); // returns old value before removal
        verify(boundHashOps).delete(eq("1001"));
    }

    @Test
    void updateQuantity_NotFound_ThrowsException() {
        when(hashOps.get(anyString(), eq("999"))).thenReturn(null);

        CartUpdateRequest req = new CartUpdateRequest();
        req.setQuantity(3);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> cartService.updateQuantity(999L, req));
        assertEquals(ResultCode.NOT_FOUND.getCode(), ex.getErrorCode());
    }

    @Test
    void updateQuantity_NormalUpdate() {
        CartItemVO existing = CartItemVO.builder()
                .productId(1001L).quantity(2).selected(true).build();
        when(hashOps.get(anyString(), eq("1001"))).thenReturn(serialize(existing));

        CartUpdateRequest req = new CartUpdateRequest();
        req.setQuantity(10);

        CartItemVO result = cartService.updateQuantity(1001L, req);

        assertEquals(10, result.getQuantity());
        verify(hashOps).put(anyString(), eq("1001"), anyString());
        verify(redisTemplate).expire(anyString(), eq(30L), eq(TimeUnit.DAYS));
    }

    // ==================== getCartItems ====================

    @Test
    void getCartItems_ReturnsAllItems() {
        CartItemVO item1 = CartItemVO.builder().productId(1L).quantity(2).selected(true).build();
        CartItemVO item2 = CartItemVO.builder().productId(2L).quantity(1).selected(false).build();

        when(hashOps.entries(anyString())).thenReturn(Map.of(
                "1", serialize(item1),
                "2", serialize(item2)
        ));

        List<CartItemVO> items = cartService.getCartItems();

        assertEquals(2, items.size());
    }

    @Test
    void getCartItems_EmptyCart_ReturnsEmptyList() {
        when(hashOps.entries(anyString())).thenReturn(Map.of());

        List<CartItemVO> items = cartService.getCartItems();

        assertTrue(items.isEmpty());
    }

    // ==================== getCartSummary ====================

    @Test
    void getCartSummary_CalculatesCorrectly() {
        CartItemVO item1 = CartItemVO.builder()
                .productId(1L).productPrice(BigDecimal.valueOf(100))
                .quantity(2).selected(true).build();
        CartItemVO item2 = CartItemVO.builder()
                .productId(2L).productPrice(BigDecimal.valueOf(50))
                .quantity(1).selected(false).build();

        when(hashOps.entries(anyString())).thenReturn(Map.of(
                "1", serialize(item1),
                "2", serialize(item2)
        ));

        CartSummaryVO summary = cartService.getCartSummary();

        assertEquals(3, summary.getTotalCount()); // 2 + 1
        assertEquals(0, BigDecimal.valueOf(250).compareTo(summary.getTotalPrice())); // 200 + 50
        assertEquals(2, summary.getSelectedCount()); // only item1
        assertEquals(0, BigDecimal.valueOf(200).compareTo(summary.getSelectedTotalPrice()));
    }

    // ==================== clearCart ====================

    @Test
    void clearCart_DeletesKey() {
        cartService.clearCart();
        verify(redisTemplate).delete(anyString());
    }

    // ==================== selectAll / toggleSelect ====================

    @Test
    void selectAll_SetsAllItemsSelected() {
        CartItemVO item1 = CartItemVO.builder().productId(1L).quantity(1).selected(false).build();
        CartItemVO item2 = CartItemVO.builder().productId(2L).quantity(1).selected(false).build();

        when(hashOps.entries(anyString())).thenReturn(Map.of(
                "1", serialize(item1),
                "2", serialize(item2)
        ));

        cartService.selectAll(true);

        verify(hashOps, times(2)).put(anyString(), any(), anyString());
        verify(redisTemplate).expire(anyString(), eq(30L), eq(TimeUnit.DAYS));
    }

    @Test
    void getSelectedItems_FiltersCorrectly() {
        CartItemVO selected = CartItemVO.builder().productId(1L).quantity(1).selected(true).build();
        CartItemVO notSelected = CartItemVO.builder().productId(2L).quantity(1).selected(false).build();

        when(hashOps.entries(anyString())).thenReturn(Map.of(
                "1", serialize(selected),
                "2", serialize(notSelected)
        ));

        List<CartItemVO> result = cartService.getSelectedItems();

        assertEquals(1, result.size());
        assertEquals(1L, result.get(0).getProductId());
    }

    // ==================== helper ====================

    private String serialize(CartItemVO item) {
        try {
            return objectMapper.writeValueAsString(item);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
