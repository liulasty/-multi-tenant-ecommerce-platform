package com.tenant.ecommerce.admin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TenantUpdateRequest {

    private String tenantName;

    private String contactName;

    private String contactPhone;

    private String contactEmail;

    private LocalDateTime expireTime;

    private Integer maxUserCount;

    private String remark;
}
