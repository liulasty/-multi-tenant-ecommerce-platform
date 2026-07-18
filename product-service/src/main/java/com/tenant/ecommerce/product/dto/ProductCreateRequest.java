package com.tenant.ecommerce.product.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class ProductCreateRequest {

    @NotBlank(message = "商品名称不能为空")
    private String productName;

    private String description;

    @NotNull(message = "分类 ID 不能为空")
    private Long categoryId;

    @NotNull(message = "价格不能为空")
    @Positive(message = "价格必须为正数")
    private BigDecimal price;

    private String imageUrl;

    private String tags;
}
