package com.tenant.ecommerce.product.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.tenant.dynamic.ds.core.context.TenantContext;
import com.tenant.ecommerce.common.api.PageResponse;
import com.tenant.ecommerce.common.api.ResultCode;
import com.tenant.ecommerce.common.constant.ProductStatus;
import com.tenant.ecommerce.common.exception.BusinessException;
import com.tenant.ecommerce.product.config.RedissonLockConfig.RedissonLockHelper;
import com.tenant.ecommerce.product.dto.*;
import com.tenant.ecommerce.product.entity.Category;
import com.tenant.ecommerce.product.entity.Inventory;
import com.tenant.ecommerce.product.entity.Product;
import com.tenant.ecommerce.product.mapper.CategoryMapper;
import com.tenant.ecommerce.product.mapper.InventoryMapper;
import com.tenant.ecommerce.product.mapper.ProductMapper;
import com.tenant.ecommerce.product.search.ProductSearchService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ProductServiceImplTest {

    @Mock private ProductMapper productMapper;
    @Mock private CategoryMapper categoryMapper;
    @Mock private InventoryMapper inventoryMapper;
    @Mock private RedisTemplate<String, Object> redisTemplate;
    @Mock private ValueOperations<String, Object> valueOps;
    @Mock private RedissonClient redissonClient;
    @Mock private RLock rLock;
    @Mock private ProductSearchService productSearchService;

    private RedissonLockHelper lockHelper;
    private ProductServiceImpl productService;

    @BeforeEach
    void setUp() {
        TenantContext.setTenantId("T001");
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        lockHelper = new RedissonLockHelper(redissonClient);
        productService = new ProductServiceImpl(productMapper, categoryMapper, inventoryMapper,
                redisTemplate, lockHelper, productSearchService);
    }

    @AfterEach
    void tearDown() {
        TenantContext.clearAll();
    }

    // ==================== createProduct ====================

    @Test
    void createProduct_Success() {
        Category cat = new Category();
        cat.setId(10L);
        cat.setCategoryName("Electronics");
        when(categoryMapper.selectById(10L)).thenReturn(cat);

        ProductCreateRequest req = new ProductCreateRequest();
        req.setProductName("Test Product");
        req.setCategoryId(10L);
        req.setPrice(BigDecimal.valueOf(99.99));
        req.setDescription("Test description");
        req.setTags("test,demo");

        when(productMapper.insert(any(Product.class))).thenAnswer(invocation -> {
            Product p = invocation.getArgument(0);
            p.setId(100L);
            return 1;
        });
        when(inventoryMapper.insert(any(Inventory.class))).thenReturn(1);

        ProductVO result = productService.createProduct(req);

        assertNotNull(result);
        assertEquals("Test Product", result.getProductName());
        assertEquals(ProductStatus.DRAFT.getCode(), result.getStatus());
        assertEquals("Electronics", result.getCategoryName());
        assertEquals(Integer.valueOf(0), result.getStatus()); // DRAFT

        ArgumentCaptor<Inventory> invCaptor = ArgumentCaptor.forClass(Inventory.class);
        verify(inventoryMapper).insert(invCaptor.capture());
        Inventory capturedInv = invCaptor.getValue();
        assertEquals(100L, capturedInv.getProductId());
        assertEquals(0, capturedInv.getTotalStock());
        assertEquals(0, capturedInv.getAvailableStock());
        assertEquals(0, capturedInv.getVersion());
    }

    @Test
    void createProduct_CategoryNotFound_ThrowsException() {
        when(categoryMapper.selectById(999L)).thenReturn(null);

        ProductCreateRequest req = new ProductCreateRequest();
        req.setProductName("NoCat");
        req.setCategoryId(999L);
        req.setPrice(BigDecimal.TEN);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> productService.createProduct(req));
        assertEquals(ResultCode.BAD_REQUEST.getCode(), ex.getErrorCode());
        verify(productMapper, never()).insert(Mockito.isA(Product.class));
    }

    // ==================== getProductById ====================

    @Test
    void getProductById_CacheHit() {
        ProductVO cachedVO = new ProductVO();
        cachedVO.setId(1L);
        cachedVO.setProductName("Cached Product");
        when(valueOps.get(anyString())).thenReturn(cachedVO);

        ProductVO result = productService.getProductById(1L);

        assertEquals("Cached Product", result.getProductName());
        verify(productMapper, never()).selectById(anyLong());
    }

    @Test
    void getProductById_CacheMiss_DbFallback() {
        when(valueOps.get(contains("product:" + 1L)))
                .thenReturn(null)  // cache miss
                .thenReturn(any()); // after DB, cache is populated

        Product product = new Product();
        product.setId(1L);
        product.setProductName("DB Product");
        product.setCategoryId(10L);
        product.setPrice(BigDecimal.valueOf(50));
        product.setStatus(ProductStatus.ENABLED.getCode());
        when(productMapper.selectById(1L)).thenReturn(product);

        Category cat = new Category();
        cat.setId(10L);
        cat.setCategoryName("Books");
        when(categoryMapper.selectById(10L)).thenReturn(cat);

        Inventory inv = new Inventory();
        inv.setAvailableStock(100);
        inv.setTotalStock(500);
        inv.setLockedStock(400);
        when(inventoryMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(inv);

        ProductVO result = productService.getProductById(1L);

        assertEquals("DB Product", result.getProductName());
        assertEquals("Books", result.getCategoryName());
        assertEquals(100, result.getAvailableStock());
        verify(valueOps).set(contains("product:" + 1L), any(), anyLong(), eq(TimeUnit.MINUTES));
    }

    @Test
    void getProductById_NullCachingPreventsPenetration() {
        // Simulate cached null value (cache penetration protection)
        when(valueOps.get(contains("product:" + 999L))).thenReturn(null);

        when(productMapper.selectById(999L)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> productService.getProductById(999L));
        assertEquals(ResultCode.NOT_FOUND.getCode(), ex.getErrorCode());

        verify(valueOps).set(contains("product:" + 999L), isNull(), eq(1L), eq(TimeUnit.MINUTES));
    }

    @Test
    void getProductById_DbNotFound_Throws() {
        when(valueOps.get(contains("product:" + 404L))).thenReturn(null);
        when(productMapper.selectById(404L)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> productService.getProductById(404L));
        assertEquals(ResultCode.NOT_FOUND.getCode(), ex.getErrorCode());
    }

    // ==================== searchProducts ====================

    @Test
    void searchProducts_EsFallbackToDb() {
        when(productSearchService.searchProducts(anyString(), any(), any(), any(), anyInt(), anyInt()))
                .thenThrow(new RuntimeException("ES unavailable"));

        when(productMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());

        List<ProductVO> results = productService.searchProducts("test", null, null, null);

        assertNotNull(results);
        assertTrue(results.isEmpty());
        verify(productMapper).selectList(any(LambdaQueryWrapper.class));
    }

    @Test
    void searchProducts_UsesEsWhenAvailable() {
        ProductVO esResult = new ProductVO();
        esResult.setProductName("ES Product");
        when(productSearchService.searchProducts("es item", null, null, null, 1, 20))
                .thenReturn(List.of(esResult));

        List<ProductVO> results = productService.searchProducts("es item", null, null, null);

        assertEquals(1, results.size());
        assertEquals("ES Product", results.get(0).getProductName());
        verify(productMapper, never()).selectList(any());
    }

    // ==================== enableProduct / disableProduct ====================

    @Test
    void enableProduct_Success() {
        Product product = new Product();
        product.setId(1L);
        product.setStatus(ProductStatus.DRAFT.getCode());
        when(productMapper.selectById(1L)).thenReturn(product);
        when(categoryMapper.selectById(any())).thenReturn(null);
        when(inventoryMapper.selectOne(any())).thenReturn(null);

        ProductVO result = productService.enableProduct(1L);

        assertEquals(ProductStatus.ENABLED.getCode(), result.getStatus());
        ArgumentCaptor<Product> updateCaptor = ArgumentCaptor.forClass(Product.class);
        verify(productMapper).updateById(updateCaptor.capture());
        assertEquals(ProductStatus.ENABLED.getCode(), updateCaptor.getValue().getStatus());
    }

    @Test
    void disableProduct_NotFound_ThrowsException() {
        when(productMapper.selectById(999L)).thenReturn(null);
        BusinessException ex = assertThrows(BusinessException.class,
                () -> productService.disableProduct(999L));
        assertEquals(ResultCode.NOT_FOUND.getCode(), ex.getErrorCode());
    }

    // ==================== deleteProduct ====================

    @Test
    void deleteProduct_SoftDeleteAndEvictCache() {
        Product product = new Product();
        product.setId(1L);
        product.setStatus(ProductStatus.ENABLED.getCode());
        when(productMapper.selectById(1L)).thenReturn(product);

        productService.deleteProduct(1L);

        ArgumentCaptor<Product> deleteCaptor = ArgumentCaptor.forClass(Product.class);
        verify(productMapper).updateById(deleteCaptor.capture());
        assertEquals(ProductStatus.DISABLED.getCode(), deleteCaptor.getValue().getStatus());
        verify(productSearchService).deleteProductDoc(1L);
    }
}
