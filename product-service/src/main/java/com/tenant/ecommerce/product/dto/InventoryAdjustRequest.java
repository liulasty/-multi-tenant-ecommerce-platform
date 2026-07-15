package com.tenant.ecommerce.product.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class InventoryAdjustRequest {

    @NotNull(message = "调整数量不能为空")
    private Integer quantity;
}
