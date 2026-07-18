package com.tenant.ecommerce.order.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class OrderStatusUpdateRequest {

    @NotBlank(message = "订单号不能为空")
    private String orderNo;

    @NotNull(message = "新状态不能为空")
    private Integer newStatus;

    private String remark;
}
