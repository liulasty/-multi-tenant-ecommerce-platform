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

    @NotBlank(message = "Database URL must not be blank")
    private String dbUrl;

    @NotBlank(message = "Database username must not be blank")
    private String dbUsername;

    @NotBlank(message = "Database password must not be blank")
    private String dbPassword;

    private String driverClassName;

    private Integer maxPoolSize;
}
