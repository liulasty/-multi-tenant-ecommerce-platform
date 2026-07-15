package com.tenant.ecommerce.product.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.tenant.dynamic.ds.core.context.TenantContext;
import com.tenant.ecommerce.common.api.PageResponse;
import com.tenant.ecommerce.common.api.ResultCode;
import com.tenant.ecommerce.common.exception.BusinessException;
import com.tenant.ecommerce.product.config.RedissonLockConfig.RedissonLockHelper;
import com.tenant.ecommerce.product.dto.InventoryPageRequest;
import com.tenant.ecommerce.product.dto.InventoryVO;
import com.tenant.ecommerce.product.entity.Inventory;
import com.tenant.ecommerce.product.entity.Product;
import com.tenant.ecommerce.product.mapper.InventoryMapper;
import com.tenant.ecommerce.product.mapper.ProductMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class InventoryServiceImplTest {

    @Mock private InventoryMapper inventoryMapper;
    @Mock private ProductMapper productMapper;
    @Mock private RedisTemplate<String, Object> redisTemplate;
    @Mock private ValueOperations<String, Object> valueOps;
    @Mock private RedissonClient redissonClient;
    @Mock private RLock rLock;

    private InventoryServiceImpl inventoryService;

    @BeforeEach
    void setUp() {
        TenantContext.setTenantId("T001");
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        inventoryService = new InventoryServiceImpl(inventoryMapper, productMapper,
                redisTemplate, new RedissonLockHelper(redissonClient));
    }

    @AfterEach
    void tearDown() {
        TenantContext.clearAll();
    }

    @Test
    void getInventoryPage_ReturnsPageWithProductNames() {
        Inventory inv = new Inventory();
        inv.setProductId(100L);
        inv.setTotalStock(50);
        inv.setLockedStock(10);
        inv.setAvailableStock(40);
        inv.setUpdateTime(LocalDateTime.of(2026, 7, 15, 10, 0));

        Page<Inventory> page = new Page<>(1, 10);
        page.setRecords(List.of(inv));
        page.setTotal(1);
        when(inventoryMapper.selectPage(any(), any())).thenReturn(page);

        Product product = new Product();
        product.setId(100L);
        product.setProductName("iPhone 15");
        when(productMapper.selectBatchIds(anyCollection())).thenReturn(List.of(product));

        InventoryPageRequest request = new InventoryPageRequest();
        request.setPageNum(1);
        request.setPageSize(10);

        PageResponse<InventoryVO> result = inventoryService.getInventoryPage(request);

        assertEquals(1, result.getTotal());
        assertEquals(1, result.getList().size());
        InventoryVO vo = result.getList().get(0);
        assertEquals(100L, vo.getProductId());
        assertEquals("iPhone 15", vo.getProductName());
        assertEquals(50, vo.getTotalStock());
        assertEquals(10, vo.getLockedStock());
        assertEquals(40, vo.getAvailableStock());
        assertEquals(LocalDateTime.of(2026, 7, 15, 10, 0), vo.getLastUpdateTime());
    }

    @Test
    void getInventoryPage_FilterByProductName_NoMatch_ReturnsEmpty() {
        when(productMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());

        InventoryPageRequest request = new InventoryPageRequest();
        request.setProductName("nonexistent");

        PageResponse<InventoryVO> result = inventoryService.getInventoryPage(request);

        assertEquals(0, result.getTotal());
        assertTrue(result.getList().isEmpty());
        verify(inventoryMapper, never()).selectPage(any(), any());
    }

    @Test
    void getInventoryPage_FilterByProductName_MatchesProducts() {
        Product product = new Product();
        product.setId(100L);
        product.setProductName("iPhone 15");
        when(productMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(product));

        Inventory inv = new Inventory();
        inv.setProductId(100L);
        inv.setTotalStock(50);
        inv.setLockedStock(0);
        inv.setAvailableStock(50);

        Page<Inventory> page = new Page<>(1, 10);
        page.setRecords(List.of(inv));
        page.setTotal(1);
        when(inventoryMapper.selectPage(any(), any())).thenReturn(page);
        when(productMapper.selectBatchIds(anyCollection())).thenReturn(List.of(product));

        InventoryPageRequest request = new InventoryPageRequest();
        request.setProductName("iPhone");

        PageResponse<InventoryVO> result = inventoryService.getInventoryPage(request);

        assertEquals(1, result.getTotal());
        assertEquals("iPhone 15", result.getList().get(0).getProductName());
    }

    // ==================== adjustStock ====================

    private void mockLockAcquired() throws InterruptedException {
        when(redissonClient.getLock(anyString())).thenReturn(rLock);
        when(rLock.tryLock(anyLong(), anyLong(), any(TimeUnit.class))).thenReturn(true);
        when(rLock.isHeldByCurrentThread()).thenReturn(false);
    }

    private Inventory existingInventory() {
        Inventory inv = new Inventory();
        inv.setId(1L);
        inv.setProductId(100L);
        inv.setTotalStock(50);
        inv.setLockedStock(10);
        inv.setAvailableStock(40);
        inv.setVersion(0);
        return inv;
    }

    @Test
    void adjustStock_PositiveQuantity_IncreasesTotalAndAvailable() throws InterruptedException {
        mockLockAcquired();
        when(inventoryMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(existingInventory());
        when(inventoryMapper.update(any(Inventory.class), any())).thenReturn(1);

        Inventory result = inventoryService.adjustStock(100L, 20);

        assertEquals(70, result.getTotalStock());
        assertEquals(60, result.getAvailableStock());
        assertEquals(10, result.getLockedStock());
        verify(valueOps).set(anyString(), any(Inventory.class), anyLong(), eq(TimeUnit.MINUTES));
    }

    @Test
    void adjustStock_NegativeQuantity_DecreasesTotalAndAvailable() throws InterruptedException {
        mockLockAcquired();
        when(inventoryMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(existingInventory());
        when(inventoryMapper.update(any(Inventory.class), any())).thenReturn(1);

        Inventory result = inventoryService.adjustStock(100L, -30);

        assertEquals(20, result.getTotalStock());
        assertEquals(10, result.getAvailableStock());
        assertEquals(10, result.getLockedStock());
    }

    @Test
    void adjustStock_DecreaseBeyondAvailable_Throws() throws InterruptedException {
        mockLockAcquired();
        when(inventoryMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(existingInventory());

        BusinessException ex = assertThrows(BusinessException.class,
                () -> inventoryService.adjustStock(100L, -41));

        assertEquals(ResultCode.BAD_REQUEST.getCode(), ex.getErrorCode());
        verify(inventoryMapper, never()).update(any(Inventory.class), any());
    }

    @Test
    void adjustStock_ZeroQuantity_Throws() throws InterruptedException {
        mockLockAcquired();

        BusinessException ex = assertThrows(BusinessException.class,
                () -> inventoryService.adjustStock(100L, 0));

        assertEquals(ResultCode.BAD_REQUEST.getCode(), ex.getErrorCode());
        verify(inventoryMapper, never()).update(any(Inventory.class), any());
    }

    @Test
    void adjustStock_InventoryNotFound_Throws() throws InterruptedException {
        mockLockAcquired();
        when(inventoryMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> inventoryService.adjustStock(999L, 10));

        assertEquals(ResultCode.NOT_FOUND.getCode(), ex.getErrorCode());
    }
}
