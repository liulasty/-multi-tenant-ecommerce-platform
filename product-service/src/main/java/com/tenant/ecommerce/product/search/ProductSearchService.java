package com.tenant.ecommerce.product.search;

import com.tenant.ecommerce.product.dto.ProductVO;

import java.util.List;

public interface ProductSearchService {

    void indexProduct(ProductDocument document);

    List<ProductVO> searchProducts(String keyword, Long categoryId,
                                     Double priceMin, Double priceMax,
                                     int page, int size);

    void deleteProductDoc(Long id);
}
