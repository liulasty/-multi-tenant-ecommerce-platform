package com.tenant.ecommerce.user.dto;

import com.tenant.ecommerce.common.api.PageRequest;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class UserPageRequest extends PageRequest {
    private String username;
    private String phone;
    private Integer status;  // 1=ENABLED, 0=DISABLED
}
