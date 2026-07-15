package com.tenant.ecommerce.product.controller;

import com.tenant.ecommerce.common.api.PageResponse;
import com.tenant.ecommerce.common.api.Result;
import com.tenant.ecommerce.product.dto.InventoryAdjustRequest;
import com.tenant.ecommerce.product.dto.InventoryDeductRequest;
import com.tenant.ecommerce.product.dto.InventoryPageRequest;
import com.tenant.ecommerce.product.dto.InventoryVO;
import com.tenant.ecommerce.product.entity.Inventory;
import com.tenant.ecommerce.product.service.InventoryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/inventory")
@RequiredArgsConstructor
public class InventoryController {

    private final InventoryService inventoryService;

    @GetMapping("/page")
    public Result<PageResponse<InventoryVO>> getInventoryPage(InventoryPageRequest request) {
        return Result.success(inventoryService.getInventoryPage(request));
    }

    @GetMapping("/{productId}")
    public Result<Inventory> getStock(@PathVariable Long productId) {
        Inventory inventory = inventoryService.getStock(productId);
        return Result.success(inventory);
    }

    @PostMapping("/lock")
    public Result<Inventory> lockStock(@Valid @RequestBody InventoryDeductRequest request) {
        Inventory inventory = inventoryService.lockStock(request);
        return Result.success(inventory);
    }

    @PostMapping("/release")
    public Result<Inventory> releaseStock(@RequestParam Long productId,
                                          @RequestParam Integer quantity) {
        Inventory inventory = inventoryService.releaseStock(productId, quantity);
        return Result.success(inventory);
    }

    @PostMapping("/deduct")
    public Result<Inventory> deductConfirmedStock(@Valid @RequestBody InventoryDeductRequest request) {
        Inventory inventory = inventoryService.deductConfirmedStock(request.getProductId(), request.getQuantity());
        return Result.success(inventory);
    }

    @PutMapping("/{productId}")
    public Result<Inventory> adjustStock(@PathVariable Long productId,
                                          @Valid @RequestBody InventoryAdjustRequest request) {
        Inventory inventory = inventoryService.adjustStock(productId, request.getQuantity());
        return Result.success(inventory);
    }

    @PostMapping("/{productId}/preload")
    public Result<Void> preloadStockToRedis(@PathVariable Long productId) {
        inventoryService.preloadStockToRedis(productId);
        return Result.success();
    }
}
