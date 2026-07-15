package com.tenant.ecommerce.product.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.tenant.ecommerce.common.api.ResultCode;
import com.tenant.ecommerce.common.exception.BusinessException;
import com.tenant.ecommerce.common.tenant.TenantKeyHelper;
import com.tenant.ecommerce.product.dto.CategoryCreateRequest;
import com.tenant.ecommerce.product.entity.Category;
import com.tenant.ecommerce.product.mapper.CategoryMapper;
import com.tenant.ecommerce.product.mapper.ProductMapper;
import com.tenant.ecommerce.product.service.CategoryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CategoryServiceImpl implements CategoryService {

    private static final long CATEGORY_CACHE_TTL = 60;
    private static final long CATEGORY_ALL_CACHE_TTL = 60;

    private final CategoryMapper categoryMapper;
    private final ProductMapper productMapper;
    private final RedisTemplate<String, Object> redisTemplate;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Category createCategory(CategoryCreateRequest request) {
        Category category = new Category();
        BeanUtils.copyProperties(request, category);
        if (category.getParentId() == null) {
            category.setParentId(0L);
        }
        if (category.getSortOrder() == null) {
            category.setSortOrder(0);
        }
        category.setCreateTime(LocalDateTime.now());
        category.setUpdateTime(LocalDateTime.now());
        categoryMapper.insert(category);

        evictCategoryAllCache();

        return category;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Category updateCategory(Long id, CategoryCreateRequest request) {
        Category category = categoryMapper.selectById(id);
        if (category == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "Category not found: " + id);
        }

        if (request.getCategoryName() != null) {
            category.setCategoryName(request.getCategoryName());
        }
        if (request.getParentId() != null) {
            category.setParentId(request.getParentId());
        }
        if (request.getSortOrder() != null) {
            category.setSortOrder(request.getSortOrder());
        }
        category.setUpdateTime(LocalDateTime.now());
        categoryMapper.updateById(category);

        // Evict caches
        evictCategoryCache(id);
        evictCategoryAllCache();

        return category;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteCategory(Long id) {
        Category category = categoryMapper.selectById(id);
        if (category == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "Category not found: " + id);
        }

        // Check no products reference this category
        Long productCount = productMapper.selectCount(
                new LambdaQueryWrapper<com.tenant.ecommerce.product.entity.Product>()
                        .eq(com.tenant.ecommerce.product.entity.Product::getCategoryId, id));
        if (productCount > 0) {
            throw new BusinessException(ResultCode.BAD_REQUEST,
                    "Cannot delete category with " + productCount + " associated products");
        }

        // Check no child categories
        Long childCount = categoryMapper.selectCount(
                new LambdaQueryWrapper<Category>().eq(Category::getParentId, id));
        if (childCount > 0) {
            throw new BusinessException(ResultCode.BAD_REQUEST,
                    "Cannot delete category with " + childCount + " child categories");
        }

        categoryMapper.deleteById(id);

        evictCategoryCache(id);
        evictCategoryAllCache();
    }

    @Override
    public Category getCategoryById(Long id) {
        String cacheKey = TenantKeyHelper.buildRedisKey("category", id.toString());

        Object cached = redisTemplate.opsForValue().get(cacheKey);
        if (cached instanceof Category category) {
            return category;
        }

        Category category = categoryMapper.selectById(id);
        if (category == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "Category not found: " + id);
        }

        redisTemplate.opsForValue().set(cacheKey, category, CATEGORY_CACHE_TTL, TimeUnit.MINUTES);
        return category;
    }

    @Override
    public List<Category> listAllCategories() {
        return categoryMapper.selectList(
                new LambdaQueryWrapper<Category>().orderByAsc(Category::getSortOrder));
    }

    @Override
    public List<Map<String, Object>> listAllCategoriesAsTree() {
        String cacheKey = TenantKeyHelper.buildRedisKey("category", "all");

        Object cached = redisTemplate.opsForValue().get(cacheKey);
        if (cached instanceof List<?> list) {
            return (List<Map<String, Object>>) list;
        }

        List<Category> allCategories = categoryMapper.selectList(
                new LambdaQueryWrapper<Category>().orderByAsc(Category::getSortOrder));

        // Build tree structure
        List<Map<String, Object>> tree = buildCategoryTree(allCategories, 0L);
        redisTemplate.opsForValue().set(cacheKey, tree, CATEGORY_ALL_CACHE_TTL, TimeUnit.MINUTES);
        return tree;
    }

    private List<Map<String, Object>> buildCategoryTree(List<Category> allCategories, Long parentId) {
        return allCategories.stream()
                .filter(cat -> Objects.equals(cat.getParentId(), parentId))
                .map(cat -> {
                    Map<String, Object> node = new LinkedHashMap<>();
                    node.put("id", cat.getId());
                    node.put("categoryName", cat.getCategoryName());
                    node.put("parentId", cat.getParentId());
                    node.put("sortOrder", cat.getSortOrder());
                    node.put("children", buildCategoryTree(allCategories, cat.getId()));
                    return node;
                })
                .collect(Collectors.toList());
    }

    private void evictCategoryCache(Long categoryId) {
        String cacheKey = TenantKeyHelper.buildRedisKey("category", categoryId.toString());
        redisTemplate.delete(cacheKey);
    }

    private void evictCategoryAllCache() {
        String cacheKey = TenantKeyHelper.buildRedisKey("category", "all");
        redisTemplate.delete(cacheKey);
    }
}
