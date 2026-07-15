package com.tenant.ecommerce.product.service;

import com.tenant.ecommerce.common.api.PageResponse;
import com.tenant.ecommerce.product.dto.*;

import java.util.List;

public interface ProductService {

    ProductVO createProduct(ProductCreateRequest request);

    ProductVO updateProduct(Long id, ProductUpdateRequest request);

    ProductVO enableProduct(Long id);

    ProductVO disableProduct(Long id);

    void deleteProduct(Long id);

    ProductVO getProductById(Long id);

    PageResponse<ProductVO> listProducts(ProductPageRequest request);

    List<ProductVO> searchProducts(String keyword, Long categoryId,
                                   java.math.BigDecimal priceMin, java.math.BigDecimal priceMax);
}
