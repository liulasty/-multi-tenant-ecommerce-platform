package com.tenant.ecommerce.product.service;

import com.tenant.ecommerce.product.dto.CategoryCreateRequest;
import com.tenant.ecommerce.product.entity.Category;

import java.util.List;
import java.util.Map;

public interface CategoryService {

    Category createCategory(CategoryCreateRequest request);

    Category updateCategory(Long id, CategoryCreateRequest request);

    void deleteCategory(Long id);

    Category getCategoryById(Long id);

    List<Category> listAllCategories();

    List<Map<String, Object>> listAllCategoriesAsTree();
}
