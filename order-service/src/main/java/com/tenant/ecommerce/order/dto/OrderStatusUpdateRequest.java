package com.tenant.ecommerce.order.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class OrderStatusUpdateRequest {

    @NotBlank(message = "Order number is required")
    private String orderNo;

    @NotNull(message = "New status is required")
    private Integer newStatus;

    private String remark;
}
