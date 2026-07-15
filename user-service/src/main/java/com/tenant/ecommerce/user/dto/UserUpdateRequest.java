package com.tenant.ecommerce.user.dto;

import lombok.Data;

@Data
public class UserUpdateRequest {

    private String phone;

    private String email;

    private String nickName;

    private String avatar;
}
