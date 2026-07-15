package com.tenant.ecommerce.order.dto;

import com.tenant.ecommerce.common.api.PageRequest;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
public class OrderPageRequest extends PageRequest {

    private Long userId;

    private Integer status;

    private LocalDateTime startDate;

    private LocalDateTime endDate;
}
