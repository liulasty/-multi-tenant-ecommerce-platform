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
public class TenantCreateRequest {

    @NotBlank(message = "Tenant name must not be blank")
    private String tenantName;

    @NotBlank(message = "Contact name must not be blank")
    private String contactName;

    @NotBlank(message = "Contact phone must not be blank")
    private String contactPhone;
}
