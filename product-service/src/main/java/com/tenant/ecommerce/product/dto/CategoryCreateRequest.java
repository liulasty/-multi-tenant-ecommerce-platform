package com.tenant.ecommerce.product.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class CategoryCreateRequest {

    @NotBlank(message = "分类名称不能为空")
    private String categoryName;

    private Long parentId;

    private Integer sortOrder;
}
