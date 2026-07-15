package com.tenant.ecommerce.product.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class InventoryVO {

    private Long productId;

    private String productName;

    private Integer totalStock;

    private Integer lockedStock;

    private Integer availableStock;

    private LocalDateTime lastUpdateTime;
}
