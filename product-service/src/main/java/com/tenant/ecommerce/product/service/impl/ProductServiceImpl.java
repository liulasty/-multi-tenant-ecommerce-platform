package com.tenant.ecommerce.product.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.tenant.ecommerce.common.api.PageResponse;
import com.tenant.ecommerce.common.api.ResultCode;
import com.tenant.ecommerce.common.constant.ProductStatus;
import com.tenant.ecommerce.common.exception.BusinessException;
import com.tenant.ecommerce.common.tenant.TenantKeyHelper;
import com.tenant.ecommerce.product.config.RedissonLockConfig;
import com.tenant.ecommerce.product.dto.*;
import com.tenant.ecommerce.product.entity.Category;
import com.tenant.ecommerce.product.entity.Inventory;
import com.tenant.ecommerce.product.entity.Product;
import com.tenant.ecommerce.product.mapper.CategoryMapper;
import com.tenant.ecommerce.product.mapper.InventoryMapper;
import com.tenant.ecommerce.product.mapper.ProductMapper;
import com.tenant.ecommerce.product.search.ProductSearchService;
import com.tenant.ecommerce.product.service.ProductService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProductServiceImpl implements ProductService {

    private static final long PRODUCT_CACHE_TTL = 30;
    private static final long PRODUCT_LIST_CACHE_TTL = 5;
    private static final long NULL_CACHE_TTL = 1;
    /** Sentinel stored when a product is absent, so a cache hit can be told apart from a real value. */
    private static final String NULL_PENETRATION_SENTINEL = "__NULL__";
    /** ObjectMapper mirroring RedisConfig's value serializer, for converting cached maps back to VOs. */
    private static final ObjectMapper PRODUCT_MAPPER = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    private final ProductMapper productMapper;
    private final CategoryMapper categoryMapper;
    private final InventoryMapper inventoryMapper;
    private final RedisTemplate<String, Object> redisTemplate;
    private final RedissonLockConfig.RedissonLockHelper lockHelper;
    private final ProductSearchService productSearchService;

    private final Random ttlRandom = new Random();

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProductVO createProduct(ProductCreateRequest request) {
        // Verify category exists
        Category category = categoryMapper.selectById(request.getCategoryId());
        if (category == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "Category not found: " + request.getCategoryId());
        }

        Product product = new Product();
        BeanUtils.copyProperties(request, product);
        product.setStatus(ProductStatus.DRAFT.getCode());
        product.setCreateTime(LocalDateTime.now());
        product.setUpdateTime(LocalDateTime.now());
        productMapper.insert(product);

        // Create inventory record with 0 stock
        Inventory inventory = new Inventory();
        inventory.setProductId(product.getId());
        inventory.setTotalStock(0);
        inventory.setLockedStock(0);
        inventory.setAvailableStock(0);
        inventory.setVersion(0);
        inventory.setCreateTime(LocalDateTime.now());
        inventory.setUpdateTime(LocalDateTime.now());
        inventoryMapper.insert(inventory);

        // Evict product list cache
        evictProductListCache();

        return convertToVO(product, category.getCategoryName(), inventory);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProductVO updateProduct(Long id, ProductUpdateRequest request) {
        String lockKey = TenantKeyHelper.buildLockKey("product:edit:" + id);
        return lockHelper.executeWithLock(lockKey, () -> {
            Product product = productMapper.selectById(id);
            if (product == null) {
                throw new BusinessException(ResultCode.NOT_FOUND, "Product not found: " + id);
            }

            if (StringUtils.hasText(request.getProductName())) {
                product.setProductName(request.getProductName());
            }
            if (request.getDescription() != null) {
                product.setDescription(request.getDescription());
            }
            if (request.getCategoryId() != null) {
                Category category = categoryMapper.selectById(request.getCategoryId());
                if (category == null) {
                    throw new BusinessException(ResultCode.BAD_REQUEST, "Category not found: " + request.getCategoryId());
                }
                product.setCategoryId(request.getCategoryId());
            }
            if (request.getPrice() != null) {
                product.setPrice(request.getPrice());
            }
            if (request.getImageUrl() != null) {
                product.setImageUrl(request.getImageUrl());
            }
            if (request.getTags() != null) {
                product.setTags(request.getTags());
            }
            product.setUpdateTime(LocalDateTime.now());
            productMapper.updateById(product);

            // Evict cache
            evictProductCache(id);
            evictProductListCache();

            Inventory inventory = inventoryMapper.selectOne(
                    new LambdaQueryWrapper<Inventory>().eq(Inventory::getProductId, id));
            Category category = categoryMapper.selectById(product.getCategoryId());
            return convertToVO(product, category != null ? category.getCategoryName() : null, inventory);
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProductVO enableProduct(Long id) {
        Product product = productMapper.selectById(id);
        if (product == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "Product not found: " + id);
        }
        product.setStatus(ProductStatus.ENABLED.getCode());
        product.setUpdateTime(LocalDateTime.now());
        productMapper.updateById(product);

        evictProductCache(id);
        evictProductListCache();

        Inventory inventory = inventoryMapper.selectOne(
                new LambdaQueryWrapper<Inventory>().eq(Inventory::getProductId, id));
        Category category = categoryMapper.selectById(product.getCategoryId());
        return convertToVO(product, category != null ? category.getCategoryName() : null, inventory);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProductVO disableProduct(Long id) {
        Product product = productMapper.selectById(id);
        if (product == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "Product not found: " + id);
        }
        product.setStatus(ProductStatus.DISABLED.getCode());
        product.setUpdateTime(LocalDateTime.now());
        productMapper.updateById(product);

        evictProductCache(id);
        evictProductListCache();

        Inventory inventory = inventoryMapper.selectOne(
                new LambdaQueryWrapper<Inventory>().eq(Inventory::getProductId, id));
        Category category = categoryMapper.selectById(product.getCategoryId());
        return convertToVO(product, category != null ? category.getCategoryName() : null, inventory);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteProduct(Long id) {
        Product product = productMapper.selectById(id);
        if (product == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "Product not found: " + id);
        }
        // Soft delete: set to DISABLED
        product.setStatus(ProductStatus.DISABLED.getCode());
        product.setUpdateTime(LocalDateTime.now());
        productMapper.updateById(product);

        evictProductCache(id);
        evictProductListCache();

        // Also delete from ES if available
        try {
            productSearchService.deleteProductDoc(id);
        } catch (Exception e) {
            log.warn("Failed to delete product doc from ES: {}", e.getMessage());
        }
    }

    @Override
    public ProductVO getProductById(Long id) {
        String cacheKey = TenantKeyHelper.buildRedisKey("product", id.toString());

        // Try cache first. The RedisTemplate value serializer (GenericJackson2JsonRedisSerializer
        // without default typing) reads values back as LinkedHashMap, so accept both a typed
        // ProductVO and a Map representation — otherwise a valid cache hit is misread as a miss.
        Object cached = redisTemplate.opsForValue().get(cacheKey);
        if (cached != null) {
            // Cache-penetration sentinel -> product known to be absent.
            if (NULL_PENETRATION_SENTINEL.equals(cached)) {
                throw new BusinessException(ResultCode.NOT_FOUND, "Product not found: " + id);
            }
            ProductVO vo = convertToProductVO(cached);
            if (vo != null) {
                return vo;
            }
            log.warn("Cached product '{}' value is not a ProductVO ({}); falling back to DB",
                    id, cached.getClass().getSimpleName());
        }

        // DB query
        Product product = productMapper.selectById(id);
        if (product == null) {
            // Cache an explicit sentinel (not null) to prevent cache penetration.
            redisTemplate.opsForValue().set(cacheKey, NULL_PENETRATION_SENTINEL, NULL_CACHE_TTL, TimeUnit.MINUTES);
            throw new BusinessException(ResultCode.NOT_FOUND, "Product not found: " + id);
        }

        Category category = categoryMapper.selectById(product.getCategoryId());
        Inventory inventory = inventoryMapper.selectOne(
                new LambdaQueryWrapper<Inventory>().eq(Inventory::getProductId, id));

        ProductVO vo = convertToVO(product, category != null ? category.getCategoryName() : null, inventory);

        // Set cache with random TTL offset to prevent cache avalanche
        long ttl = PRODUCT_CACHE_TTL + ttlRandom.nextInt(5);
        redisTemplate.opsForValue().set(cacheKey, vo, ttl, TimeUnit.MINUTES);

        return vo;
    }

    @Override
    public PageResponse<ProductVO> listProducts(ProductPageRequest request) {
        // Build cache key from all filter params
        String cacheKey = TenantKeyHelper.buildRedisKey("product:list",
                request.getPageNum() + ":" +
                request.getPageSize() + ":" +
                request.getCategoryId() + ":" +
                request.getStatus() + ":" +
                request.getKeyword() + ":" +
                request.getPriceMin() + ":" +
                request.getPriceMax());

        // Try cache
        Object cached = redisTemplate.opsForValue().get(cacheKey);
        if (cached instanceof PageResponse<?> pageResponse) {
            @SuppressWarnings("unchecked")
            PageResponse<ProductVO> result = (PageResponse<ProductVO>) pageResponse;
            return result;
        }

        // DB query
        Page<Product> page = new Page<>(request.getPageNum(), request.getPageSize());

        QueryWrapper<Product> wrapper = new QueryWrapper<>();
        if (request.getCategoryId() != null) {
            wrapper.eq("category_id", request.getCategoryId());
        }
        if (request.getStatus() != null) {
            wrapper.eq("status", request.getStatus());
        }
        if (StringUtils.hasText(request.getKeyword())) {
            wrapper.like("product_name", request.getKeyword());
        }
        if (request.getPriceMin() != null) {
            wrapper.ge("price", request.getPriceMin());
        }
        if (request.getPriceMax() != null) {
            wrapper.le("price", request.getPriceMax());
        }

        // Apply sorting
        if (StringUtils.hasText(request.getSortField())) {
            boolean asc = !"desc".equalsIgnoreCase(request.getSortOrder());
            wrapper.orderBy(true, asc, toSnakeCase(request.getSortField()));
        } else {
            wrapper.orderByDesc("update_time");
        }

        IPage<Product> productPage = productMapper.selectPage(page, wrapper);

        List<ProductVO> voList = productPage.getRecords().stream()
                .map(product -> {
                    Category category = categoryMapper.selectById(product.getCategoryId());
                    Inventory inventory = inventoryMapper.selectOne(
                            new LambdaQueryWrapper<Inventory>().eq(Inventory::getProductId, product.getId()));
                    return convertToVO(product,
                            category != null ? category.getCategoryName() : null,
                            inventory);
                })
                .collect(Collectors.toList());

        PageResponse<ProductVO> pageResponse = PageResponse.of(
                productPage.getTotal(),
                (int) productPage.getCurrent(),
                (int) productPage.getSize(),
                voList);

        // Cache with short TTL + random offset
        long ttl = PRODUCT_LIST_CACHE_TTL + ttlRandom.nextInt(2);
        redisTemplate.opsForValue().set(cacheKey, pageResponse, ttl, TimeUnit.MINUTES);

        return pageResponse;
    }

    @Override
    public List<ProductVO> searchProducts(String keyword, Long categoryId,
                                          BigDecimal priceMin, BigDecimal priceMax) {
        // Try ES first, fall back to DB LIKE
        try {
            List<ProductVO> esResults = productSearchService.searchProducts(
                    keyword, categoryId,
                    priceMin != null ? priceMin.doubleValue() : null,
                    priceMax != null ? priceMax.doubleValue() : null,
                    1, 20);
            if (esResults != null && !esResults.isEmpty()) {
                return esResults;
            }
        } catch (Exception e) {
            log.warn("ES search failed, falling back to DB: {}", e.getMessage());
        }

        // Fallback to DB LIKE query
        LambdaQueryWrapper<Product> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            wrapper.like(Product::getProductName, keyword)
                    .or().like(Product::getDescription, keyword)
                    .or().like(Product::getTags, keyword);
        }
        if (categoryId != null) {
            wrapper.eq(Product::getCategoryId, categoryId);
        }
        if (priceMin != null) {
            wrapper.ge(Product::getPrice, priceMin);
        }
        if (priceMax != null) {
            wrapper.le(Product::getPrice, priceMax);
        }
        wrapper.eq(Product::getStatus, ProductStatus.ENABLED.getCode());
        wrapper.orderByDesc(Product::getUpdateTime);

        List<Product> products = productMapper.selectList(wrapper);
        return products.stream()
                .map(product -> {
                    Category category = categoryMapper.selectById(product.getCategoryId());
                    Inventory inventory = inventoryMapper.selectOne(
                            new LambdaQueryWrapper<Inventory>().eq(Inventory::getProductId, product.getId()));
                    return convertToVO(product,
                            category != null ? category.getCategoryName() : null,
                            inventory);
                })
                .collect(Collectors.toList());
    }

    private void evictProductCache(Long productId) {
        String cacheKey = TenantKeyHelper.buildRedisKey("product", productId.toString());
        redisTemplate.delete(cacheKey);
        log.debug("Evicted product cache for key: {}", cacheKey);
    }

    private void evictProductListCache() {
        // Note: In production, consider using a pattern-based delete or cache versioning.
        // For simplicity, we evict all product:list:* keys.
        String pattern = TenantKeyHelper.buildRedisKey("product:list", "*");
        // RedisTemplate doesn't support scan natively, so we rely on TTL expiration.
        // Alternative: increment a version number used in the cache key.
        log.debug("Product list cache will expire via TTL");
    }

    private ProductVO convertToVO(Product product, String categoryName, Inventory inventory) {
        ProductVO vo = new ProductVO();
        BeanUtils.copyProperties(product, vo);
        vo.setCategoryName(categoryName);
        if (inventory != null) {
            vo.setTotalStock(inventory.getTotalStock());
            vo.setLockedStock(inventory.getLockedStock());
            vo.setAvailableStock(inventory.getAvailableStock());
        }
        return vo;
    }

    private ProductVO convertToProductVO(Object cached) {
        if (cached instanceof ProductVO vo) {
            return vo;
        }
        try {
            return PRODUCT_MAPPER.convertValue(cached, ProductVO.class);
        } catch (Exception e) {
            log.warn("Failed to deserialize cached product value: {}", e.getMessage());
            return null;
        }
    }

    /**
     * Convert camelCase field name to snake_case for MyBatis-Plus QueryWrapper.
     */
    private static String toSnakeCase(String camelCase) {
        if (camelCase == null || camelCase.isBlank()) return "update_time";
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < camelCase.length(); i++) {
            char c = camelCase.charAt(i);
            if (Character.isUpperCase(c)) {
                if (i > 0) result.append('_');
                result.append(Character.toLowerCase(c));
            } else {
                result.append(c);
            }
        }
        return result.toString();
    }
}
