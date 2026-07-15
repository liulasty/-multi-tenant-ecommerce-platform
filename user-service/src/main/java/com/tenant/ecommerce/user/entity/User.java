package com.tenant.ecommerce.user.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("user")
public class User {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String username;

    private String passwordHash;

    private String phone;

    private String email;

    private String nickName;

    private String avatar;

    /**
     * 1 = ENABLED, 0 = DISABLED (same pattern as TenantStatus)
     */
    private Integer status;

    /** 是否需要修改密码 (1=需要, 0=不需要) */
    private Boolean needChangePwd;

    private LocalDateTime lastLoginTime;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
