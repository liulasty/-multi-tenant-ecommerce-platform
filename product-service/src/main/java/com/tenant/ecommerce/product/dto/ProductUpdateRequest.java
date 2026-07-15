package com.tenant.ecommerce.product.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class ProductUpdateRequest {

    private String productName;

    private String description;

    private Long categoryId;

    private BigDecimal price;

    private String imageUrl;

    private String tags;
}
