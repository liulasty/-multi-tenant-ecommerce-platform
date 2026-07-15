package com.tenant.ecommerce.common.constant;

import lombok.Getter;

@Getter
public enum ProductStatus {

    DRAFT(0),
    ENABLED(1),
    DISABLED(2);

    private final int code;

    ProductStatus(int code) {
        this.code = code;
    }

    public static ProductStatus fromCode(int code) {
        for (ProductStatus status : values()) {
            if (status.code == code) {
                return status;
            }
        }
        throw new IllegalArgumentException("Unknown product status code: " + code);
    }
}
