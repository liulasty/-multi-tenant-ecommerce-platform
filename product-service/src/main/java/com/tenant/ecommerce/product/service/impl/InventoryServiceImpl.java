package com.tenant.ecommerce.product.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.tenant.ecommerce.common.api.PageResponse;
import com.tenant.ecommerce.common.api.ResultCode;
import com.tenant.ecommerce.common.exception.BusinessException;
import com.tenant.ecommerce.common.tenant.TenantKeyHelper;
import com.tenant.ecommerce.product.config.RedissonLockConfig;
import com.tenant.ecommerce.product.dto.InventoryDeductRequest;
import com.tenant.ecommerce.product.dto.InventoryPageRequest;
import com.tenant.ecommerce.product.dto.InventoryVO;
import com.tenant.ecommerce.product.entity.Inventory;
import com.tenant.ecommerce.product.entity.Product;
import com.tenant.ecommerce.product.mapper.InventoryMapper;
import com.tenant.ecommerce.product.mapper.ProductMapper;
import com.tenant.ecommerce.product.service.InventoryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class InventoryServiceImpl implements InventoryService {

    private static final long INVENTORY_REDIS_TTL = 30;

    private final InventoryMapper inventoryMapper;
    private final ProductMapper productMapper;
    private final RedisTemplate<String, Object> redisTemplate;
    private final RedissonLockConfig.RedissonLockHelper lockHelper;

    @Override
    public Inventory getStock(Long productId) {
        String redisKey = TenantKeyHelper.buildRedisKey("inventory", productId.toString());

        // Try Redis first (pre-warmed stock)
        Object cached = redisTemplate.opsForValue().get(redisKey);
        if (cached instanceof Inventory inventory) {
            return inventory;
        }

        // DB query
        Inventory inventory = inventoryMapper.selectOne(
                new LambdaQueryWrapper<Inventory>().eq(Inventory::getProductId, productId));
        if (inventory == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "Inventory not found for product: " + productId);
        }

        return inventory;
    }

    @Override
    public PageResponse<InventoryVO> getInventoryPage(InventoryPageRequest request) {
        List<Long> filteredProductIds = null;
        if (StringUtils.hasText(request.getProductName())) {
            List<Product> matched = productMapper.selectList(new LambdaQueryWrapper<Product>()
                    .like(Product::getProductName, request.getProductName()));
            if (matched.isEmpty()) {
                return PageResponse.of(0, request.getPageNum(), request.getPageSize(), List.of());
            }
            filteredProductIds = matched.stream().map(Product::getId).toList();
        }

        LambdaQueryWrapper<Inventory> wrapper = new LambdaQueryWrapper<>();
        if (filteredProductIds != null) {
            wrapper.in(Inventory::getProductId, filteredProductIds);
        }
        wrapper.orderByDesc(Inventory::getUpdateTime);

        IPage<Inventory> page = inventoryMapper.selectPage(
                new Page<>(request.getPageNum(), request.getPageSize()), wrapper);

        List<Long> productIds = page.getRecords().stream()
                .map(Inventory::getProductId)
                .toList();
        Map<Long, String> productNames = productIds.isEmpty() ? Map.of()
                : productMapper.selectBatchIds(productIds).stream()
                        .collect(Collectors.toMap(Product::getId, Product::getProductName));

        List<InventoryVO> voList = page.getRecords().stream().map(inv -> {
            InventoryVO vo = new InventoryVO();
            vo.setProductId(inv.getProductId());
            vo.setProductName(productNames.get(inv.getProductId()));
            vo.setTotalStock(inv.getTotalStock());
            vo.setLockedStock(inv.getLockedStock());
            vo.setAvailableStock(inv.getAvailableStock());
            vo.setLastUpdateTime(inv.getUpdateTime());
            return vo;
        }).toList();

        return PageResponse.of(page.getTotal(), request.getPageNum(), request.getPageSize(), voList);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Inventory lockStock(InventoryDeductRequest request) {
        String lockKey = TenantKeyHelper.buildLockKey("inventory:deduct:" + request.getProductId());
        String redisKey = TenantKeyHelper.buildRedisKey("inventory", request.getProductId().toString());

        return lockHelper.executeWithLock(lockKey, () -> {
            // Check Redis first (pre-warmed stock)
            Object cached = redisTemplate.opsForValue().get(redisKey);
            if (cached instanceof Inventory cachedInv) {
                if (cachedInv.getAvailableStock() < request.getQuantity()) {
                    throw new BusinessException(ResultCode.BAD_REQUEST,
                            "Insufficient stock. Available: " + cachedInv.getAvailableStock()
                            + ", requested: " + request.getQuantity());
                }
                // Update cached stock
                cachedInv.setLockedStock(cachedInv.getLockedStock() + request.getQuantity());
                cachedInv.setAvailableStock(cachedInv.getAvailableStock() - request.getQuantity());
                redisTemplate.opsForValue().set(redisKey, cachedInv, INVENTORY_REDIS_TTL, TimeUnit.MINUTES);
            }

            // DB update with optimistic locking
            Inventory inventory = inventoryMapper.selectOne(
                    new LambdaQueryWrapper<Inventory>().eq(Inventory::getProductId, request.getProductId()));
            if (inventory == null) {
                throw new BusinessException(ResultCode.NOT_FOUND,
                        "Inventory not found for product: " + request.getProductId());
            }

            if (inventory.getAvailableStock() < request.getQuantity()) {
                throw new BusinessException(ResultCode.BAD_REQUEST,
                        "Insufficient stock. Available: " + inventory.getAvailableStock()
                        + ", requested: " + request.getQuantity());
            }

            inventory.setLockedStock(inventory.getLockedStock() + request.getQuantity());
            inventory.setAvailableStock(inventory.getAvailableStock() - request.getQuantity());
            inventory.setUpdateTime(LocalDateTime.now());

            int updatedRows = inventoryMapper.update(inventory,
                    new LambdaUpdateWrapper<Inventory>()
                            .eq(Inventory::getId, inventory.getId())
                            .eq(Inventory::getVersion, inventory.getVersion()));
            if (updatedRows == 0) {
                throw new BusinessException(ResultCode.INTERNAL_ERROR,
                        "Stock lock failed due to concurrent update for product: " + request.getProductId());
            }

            log.info("Locked {} units for product {}", request.getQuantity(), request.getProductId());
            return inventory;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Inventory releaseStock(Long productId, Integer quantity) {
        String redisKey = TenantKeyHelper.buildRedisKey("inventory", productId.toString());

        Inventory inventory = inventoryMapper.selectOne(
                new LambdaQueryWrapper<Inventory>().eq(Inventory::getProductId, productId));
        if (inventory == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "Inventory not found for product: " + productId);
        }

        inventory.setLockedStock(inventory.getLockedStock() - quantity);
        inventory.setAvailableStock(inventory.getAvailableStock() + quantity);
        inventory.setUpdateTime(LocalDateTime.now());
        inventoryMapper.updateById(inventory);

        // Update Redis cache
        redisTemplate.opsForValue().set(redisKey, inventory, INVENTORY_REDIS_TTL, TimeUnit.MINUTES);

        log.info("Released {} units for product {}", quantity, productId);
        return inventory;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Inventory deductConfirmedStock(Long productId, Integer quantity) {
        String redisKey = TenantKeyHelper.buildRedisKey("inventory", productId.toString());

        Inventory inventory = inventoryMapper.selectOne(
                new LambdaQueryWrapper<Inventory>().eq(Inventory::getProductId, productId));
        if (inventory == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "Inventory not found for product: " + productId);
        }

        inventory.setTotalStock(inventory.getTotalStock() - quantity);
        inventory.setLockedStock(inventory.getLockedStock() - quantity);
        inventory.setUpdateTime(LocalDateTime.now());

        int updatedRows = inventoryMapper.update(inventory,
                new LambdaUpdateWrapper<Inventory>()
                        .eq(Inventory::getId, inventory.getId())
                        .eq(Inventory::getVersion, inventory.getVersion()));
        if (updatedRows == 0) {
            throw new BusinessException(ResultCode.INTERNAL_ERROR,
                    "Stock deduct failed due to concurrent update for product: " + productId);
        }

        // Update Redis cache
        redisTemplate.opsForValue().set(redisKey, inventory, INVENTORY_REDIS_TTL, TimeUnit.MINUTES);

        log.info("Deducted {} confirmed units for product {}", quantity, productId);
        return inventory;
    }

    @Override
    public void preloadStockToRedis(Long productId) {
        String redisKey = TenantKeyHelper.buildRedisKey("inventory", productId.toString());

        Inventory inventory = inventoryMapper.selectOne(
                new LambdaQueryWrapper<Inventory>().eq(Inventory::getProductId, productId));
        if (inventory == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "Inventory not found for product: " + productId);
        }

        redisTemplate.opsForValue().set(redisKey, inventory, INVENTORY_REDIS_TTL, TimeUnit.MINUTES);
        log.info("Preloaded stock for product {} into Redis", productId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Inventory adjustStock(Long productId, Integer quantity) {
        if (quantity == null || quantity == 0) {
            throw new BusinessException(ResultCode.BAD_REQUEST,
                    "调整数量不能为0");
        }

        String lockKey = TenantKeyHelper.buildLockKey("inventory:adjust:" + productId);
        String redisKey = TenantKeyHelper.buildRedisKey("inventory", productId.toString());

        return lockHelper.executeWithLock(lockKey, () -> {
            Inventory inventory = inventoryMapper.selectOne(
                    new LambdaQueryWrapper<Inventory>().eq(Inventory::getProductId, productId));
            if (inventory == null) {
                throw new BusinessException(ResultCode.NOT_FOUND,
                        "Inventory not found for product: " + productId);
            }

            int newAvailable = inventory.getAvailableStock() + quantity;
            if (newAvailable < 0) {
                throw new BusinessException(ResultCode.BAD_REQUEST,
                        "调整后可用库存不能为负数: " + newAvailable);
            }

            inventory.setTotalStock(inventory.getTotalStock() + quantity);
            inventory.setAvailableStock(newAvailable);
            inventory.setUpdateTime(LocalDateTime.now());

            int updatedRows = inventoryMapper.update(inventory,
                    new LambdaUpdateWrapper<Inventory>()
                            .eq(Inventory::getId, inventory.getId())
                            .eq(Inventory::getVersion, inventory.getVersion()));
            if (updatedRows == 0) {
                throw new BusinessException(ResultCode.INTERNAL_ERROR,
                        "库存调整失败: 并发冲突 productId=" + productId);
            }

            redisTemplate.opsForValue().set(redisKey, inventory,
                    INVENTORY_REDIS_TTL, TimeUnit.MINUTES);

            log.info("Adjusted stock for product {}: {} -> {}", productId, quantity, inventory.getTotalStock());
            return inventory;
        });
    }

    @Override
    public Inventory getStockFromRedis(Long productId) {
        String redisKey = TenantKeyHelper.buildRedisKey("inventory", productId.toString());

        Object cached = redisTemplate.opsForValue().get(redisKey);
        if (cached instanceof Inventory inventory) {
            return inventory;
        }
        throw new BusinessException(ResultCode.NOT_FOUND,
                "Stock not found in Redis for product: " + productId);
    }
}
