package com.tenant.ecommerce.product.controller;

import com.tenant.ecommerce.common.api.PageResponse;
import com.tenant.ecommerce.common.api.Result;
import com.tenant.ecommerce.product.dto.*;
import com.tenant.ecommerce.product.service.ProductService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;

    @PostMapping
    public Result<ProductVO> createProduct(@Valid @RequestBody ProductCreateRequest request) {
        ProductVO vo = productService.createProduct(request);
        return Result.success(vo);
    }

    @PutMapping("/{id}")
    public Result<ProductVO> updateProduct(@PathVariable Long id,
                                           @Valid @RequestBody ProductUpdateRequest request) {
        ProductVO vo = productService.updateProduct(id, request);
        return Result.success(vo);
    }

    @PutMapping("/{id}/enable")
    public Result<ProductVO> enableProduct(@PathVariable Long id) {
        ProductVO vo = productService.enableProduct(id);
        return Result.success(vo);
    }

    @PutMapping("/{id}/disable")
    public Result<ProductVO> disableProduct(@PathVariable Long id) {
        ProductVO vo = productService.disableProduct(id);
        return Result.success(vo);
    }

    @DeleteMapping("/{id}")
    public Result<Void> deleteProduct(@PathVariable Long id) {
        productService.deleteProduct(id);
        return Result.success();
    }

    @GetMapping("/{id}")
    public Result<ProductVO> getProductById(@PathVariable Long id) {
        ProductVO vo = productService.getProductById(id);
        return Result.success(vo);
    }

    @GetMapping("/page")
    public Result<PageResponse<ProductVO>> listProducts(ProductPageRequest request) {
        PageResponse<ProductVO> pageResponse = productService.listProducts(request);
        return Result.success(pageResponse);
    }

    @GetMapping("/search")
    public Result<List<ProductVO>> searchProducts(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) BigDecimal priceMin,
            @RequestParam(required = false) BigDecimal priceMax) {
        List<ProductVO> results = productService.searchProducts(keyword, categoryId, priceMin, priceMax);
        return Result.success(results);
    }
}
