package com.tenant.ecommerce.product.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class ProductVO {

    private Long id;

    private String productName;

    private String description;

    private Long categoryId;

    private String categoryName;

    private BigDecimal price;

    private String imageUrl;

    private Integer status;

    private String tags;

    private Integer totalStock;

    private Integer lockedStock;

    private Integer availableStock;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
