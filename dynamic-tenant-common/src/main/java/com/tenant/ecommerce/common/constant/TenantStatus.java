package com.tenant.ecommerce.common.constant;

import lombok.Getter;

@Getter
public enum TenantStatus {

    CREATION_FAILED(-1),
    DISABLED(0),
    ENABLED(1),
    CREATING(2);

    private final int code;

    TenantStatus(int code) {
        this.code = code;
    }

    public static TenantStatus fromCode(int code) {
        for (TenantStatus status : values()) {
            if (status.code == code) {
                return status;
            }
        }
        throw new IllegalArgumentException("Unknown tenant status code: " + code);
    }
}
