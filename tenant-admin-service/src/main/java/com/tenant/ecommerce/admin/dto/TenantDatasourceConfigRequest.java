package com.tenant.ecommerce.admin.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TenantDatasourceConfigRequest {

    private String tenantId;

    @NotBlank(message = "数据库地址不能为空")
    private String dbUrl;

    @NotBlank(message = "数据库用户名不能为空")
    private String dbUsername;

    @NotBlank(message = "数据库密码不能为空")
    private String dbPassword;

    private String driverClassName;

    private Integer maxPoolSize;
}
