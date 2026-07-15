package com.tenant.ecommerce.product.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class CategoryCreateRequest {

    @NotBlank(message = "Category name is required")
    private String categoryName;

    private Long parentId;

    private Integer sortOrder;
}
