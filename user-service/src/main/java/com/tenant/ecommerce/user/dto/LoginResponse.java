package com.tenant.ecommerce.user.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LoginResponse {

    private String token;
    private Long userId;
    private String username;
    private String nickName;
    private String avatar;

    /** 是否需要修改密码（默认管理员首次登录） */
    private Boolean needChangePwd;
}
