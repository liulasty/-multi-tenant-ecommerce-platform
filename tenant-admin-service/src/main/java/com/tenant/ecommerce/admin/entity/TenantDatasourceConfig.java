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
@TableName("tenant_datasource_config")
public class TenantDatasourceConfig {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String tenantId;

    private String dbUrl;

    private String dbUsername;

    private String dbPassword;

    private String driverClassName;

    private Integer maxPoolSize;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
