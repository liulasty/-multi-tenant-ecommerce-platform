package com.tenant.ecommerce.product.dto;

import com.tenant.ecommerce.common.api.PageRequest;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

@Data
@EqualsAndHashCode(callSuper = true)
public class ProductPageRequest extends PageRequest {

    private Long categoryId;

    private Integer status;

    private String keyword;

    private BigDecimal priceMin;

    private BigDecimal priceMax;
}
