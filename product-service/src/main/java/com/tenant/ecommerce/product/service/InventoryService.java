package com.tenant.ecommerce.product.service;

import com.tenant.ecommerce.common.api.PageResponse;
import com.tenant.ecommerce.product.dto.InventoryDeductRequest;
import com.tenant.ecommerce.product.dto.InventoryPageRequest;
import com.tenant.ecommerce.product.dto.InventoryVO;
import com.tenant.ecommerce.product.entity.Inventory;

public interface InventoryService {

    Inventory getStock(Long productId);

    PageResponse<InventoryVO> getInventoryPage(InventoryPageRequest request);

    Inventory lockStock(InventoryDeductRequest request);

    Inventory releaseStock(Long productId, Integer quantity);

    Inventory deductConfirmedStock(Long productId, Integer quantity);

    void preloadStockToRedis(Long productId);

    Inventory getStockFromRedis(Long productId);

    Inventory adjustStock(Long productId, Integer quantity);
}
