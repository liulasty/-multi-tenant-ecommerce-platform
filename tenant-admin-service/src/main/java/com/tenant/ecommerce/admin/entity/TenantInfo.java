package com.tenant.ecommerce.admin.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@TableName("tenant_info")
public class TenantInfo {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String tenantId;

    private String tenantName;

    private String contactName;

    private String contactPhone;

    private String contactEmail;

    private Integer status;

    private LocalDateTime expireTime;

    private Integer maxUserCount;

    private String remark;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
