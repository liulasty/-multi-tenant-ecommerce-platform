package com.tenant.ecommerce.product.controller;

import com.tenant.ecommerce.common.api.Result;
import com.tenant.ecommerce.product.dto.CategoryCreateRequest;
import com.tenant.ecommerce.product.entity.Category;
import com.tenant.ecommerce.product.service.CategoryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/categories")
@RequiredArgsConstructor
public class CategoryController {

    private final CategoryService categoryService;

    @PostMapping
    public Result<Category> createCategory(@Valid @RequestBody CategoryCreateRequest request) {
        Category category = categoryService.createCategory(request);
        return Result.success(category);
    }

    @PutMapping("/{id}")
    public Result<Category> updateCategory(@PathVariable Long id,
                                           @Valid @RequestBody CategoryCreateRequest request) {
        Category category = categoryService.updateCategory(id, request);
        return Result.success(category);
    }

    @DeleteMapping("/{id}")
    public Result<Void> deleteCategory(@PathVariable Long id) {
        categoryService.deleteCategory(id);
        return Result.success();
    }

    @GetMapping("/{id}")
    public Result<Category> getCategoryById(@PathVariable Long id) {
        Category category = categoryService.getCategoryById(id);
        return Result.success(category);
    }

    @GetMapping
    public Result<List<Category>> listAllCategories() {
        List<Category> list = categoryService.listAllCategories();
        return Result.success(list);
    }

    @GetMapping("/tree")
    public Result<List<Map<String, Object>>> listAllCategoriesAsTree() {
        List<Map<String, Object>> tree = categoryService.listAllCategoriesAsTree();
        return Result.success(tree);
    }
}
