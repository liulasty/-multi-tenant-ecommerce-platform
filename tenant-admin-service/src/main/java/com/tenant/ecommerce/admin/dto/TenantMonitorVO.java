package com.tenant.ecommerce.admin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TenantMonitorVO {

    private String tenantId;

    private Integer activeConnections;

    private Integer idleConnections;

    private Integer totalConnections;

    private Integer threadsAwaiting;

    private Double qps;

    private Double cacheHitRate;
}
