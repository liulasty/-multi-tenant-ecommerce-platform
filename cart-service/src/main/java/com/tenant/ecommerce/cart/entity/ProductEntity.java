package com.tenant.ecommerce.cart.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("product")
public class ProductEntity {

    private Long id;
    private String productName;
    private String description;
    private Long categoryId;
    private BigDecimal price;
    private String imageUrl;
    private Integer status;
    private String tags;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
