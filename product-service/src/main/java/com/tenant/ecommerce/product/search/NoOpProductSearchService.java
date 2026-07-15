package com.tenant.ecommerce.product.search;

import com.tenant.ecommerce.product.dto.ProductVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;

@Slf4j
@Service
public class NoOpProductSearchService implements ProductSearchService {

    @Override
    public void indexProduct(ProductDocument document) {
        log.debug("ES not configured, skipping index for product: {}", document.getId());
    }

    @Override
    public List<ProductVO> searchProducts(String keyword, Long categoryId,
                                          Double priceMin, Double priceMax,
                                          int page, int size) {
        log.debug("ES not configured, returning empty search results");
        return Collections.emptyList();
    }

    @Override
    public void deleteProductDoc(Long id) {
        log.debug("ES not configured, skipping delete for product: {}", id);
    }
}
