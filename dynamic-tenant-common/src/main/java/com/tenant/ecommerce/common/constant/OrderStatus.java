package com.tenant.ecommerce.common.constant;

import lombok.Getter;

@Getter
public enum OrderStatus {

    PENDING_PAYMENT(0),
    PAID(1),
    SHIPPED(2),
    COMPLETED(3),
    CANCELLED(4),
    REFUNDING(5),
    REFUNDED(6);

    private final int code;

    OrderStatus(int code) {
        this.code = code;
    }

    public static OrderStatus fromCode(int code) {
        for (OrderStatus status : values()) {
            if (status.code == code) {
                return status;
            }
        }
        throw new IllegalArgumentException("Unknown order status code: " + code);
    }
}
