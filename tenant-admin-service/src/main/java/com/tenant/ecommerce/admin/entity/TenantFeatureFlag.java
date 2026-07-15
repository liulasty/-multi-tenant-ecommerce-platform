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
@TableName("tenant_feature_flag")
public class TenantFeatureFlag {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String tenantId;

    private String featureKey;

    private Boolean enabled;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
