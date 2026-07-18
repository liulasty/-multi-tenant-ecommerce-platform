package com.tenant.ecommerce.cart.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class CartUpdateRequest {

    @NotNull(message = "数量不能为空")
    @Min(value = 0, message = "数量不能小于 0")
    private Integer quantity;
}
