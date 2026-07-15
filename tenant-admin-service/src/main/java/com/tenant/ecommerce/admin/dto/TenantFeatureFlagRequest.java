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

    @NotBlank(message = "Feature key must not be blank")
    private String featureKey;

    @NotNull(message = "Enabled must not be null")
    private Boolean enabled;
}
