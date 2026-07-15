package com.tenant.ecommerce.order.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrderVO {

    private Long id;

    private String orderNo;

    private Long userId;

    private BigDecimal totalAmount;

    private Integer statusCode;

    private String statusDesc;

    private String receiverName;

    private String receiverPhone;

    private String receiverAddress;

    private String remark;

    private List<OrderItemVO> items;

    private LocalDateTime paymentTime;

    private LocalDateTime shipTime;

    private LocalDateTime completeTime;

    private LocalDateTime cancelTime;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class OrderItemVO {

        private Long id;

        private Long productId;

        private String productName;

        private String productImage;

        private BigDecimal price;

        private Integer quantity;

        private BigDecimal subtotal;
    }
}
