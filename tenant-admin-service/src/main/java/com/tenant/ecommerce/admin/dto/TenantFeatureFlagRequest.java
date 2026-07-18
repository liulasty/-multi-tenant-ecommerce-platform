package com.tenant.ecommerce.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TenantFeatureFlagRequest {

    private String tenantId;

    @NotBlank(message = "功能开关 key 不能为空")
    private String featureKey;

    @NotNull(message = "开关状态不能为空")
    private Boolean enabled;
}
