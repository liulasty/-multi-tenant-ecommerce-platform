package com.tenant.ecommerce.admin.service;

import com.tenant.ecommerce.admin.dto.TenantMonitorVO;
import com.tenant.ecommerce.admin.entity.TenantMetrics;

import java.time.LocalDateTime;
import java.util.List;

public interface TenantMonitorService {

    TenantMonitorVO getConnectionPoolStatus(String tenantId);

    void recordMetrics(String tenantId, String key, String value);

    List<TenantMetrics> getMetrics(String tenantId, String key, LocalDateTime from, LocalDateTime to);
}
