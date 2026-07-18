package com.tenant.ecommerce.admin.service.impl;

import com.tenant.dynamic.ds.cache.caffeine.LocalCacheManager;
import com.tenant.dynamic.ds.core.router.DynamicDataSource;
import com.tenant.ecommerce.admin.dto.TenantMonitorVO;
import com.tenant.ecommerce.admin.entity.TenantMetrics;
import com.tenant.ecommerce.admin.mapper.TenantMetricsMapper;
import com.tenant.ecommerce.admin.monitor.QpsTracker;
import com.tenant.ecommerce.admin.service.TenantMonitorService;
import com.tenant.ecommerce.common.api.ResultCode;
import com.tenant.ecommerce.common.exception.BusinessException;
import com.zaxxer.hikari.HikariDataSource;
import com.zaxxer.hikari.HikariPoolMXBean;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class TenantMonitorServiceImpl implements TenantMonitorService {

    private final DynamicDataSource dynamicDataSource;
    private final TenantMetricsMapper tenantMetricsMapper;
    private final LocalCacheManager localCacheManager;
    private final QpsTracker qpsTracker;

    @Override
    public TenantMonitorVO getConnectionPoolStatus(String tenantId) {
        DataSource ds = dynamicDataSource.getCurrentDataSources().get(tenantId);
        if (ds == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(),
                    "No active datasource found for tenant: " + tenantId);
        }

        if (!(ds instanceof HikariDataSource hikariDs)) {
            throw new BusinessException(ResultCode.INTERNAL_ERROR.getCode(),
                    "Datasource for tenant '" + tenantId + "' is not a HikariCP pool");
        }

        HikariPoolMXBean poolMXBean = hikariDs.getHikariPoolMXBean();

        double cacheHitRate = 0.0;
        try {
            cacheHitRate = localCacheManager.getStats().hitRate();
        } catch (Exception e) {
            log.debug("Failed to get cache stats for tenant '{}'", tenantId, e);
        }

        return TenantMonitorVO.builder()
                .tenantId(tenantId)
                .activeConnections(poolMXBean.getActiveConnections())
                .idleConnections(poolMXBean.getIdleConnections())
                .totalConnections(poolMXBean.getTotalConnections())
                .threadsAwaiting(poolMXBean.getThreadsAwaitingConnection())
                .qps(qpsTracker.getQps(tenantId))
                .cacheHitRate(cacheHitRate)
                .build();
    }

    @Override
    public void recordMetrics(String tenantId, String key, String value) {
        TenantMetrics metrics = TenantMetrics.builder()
                .tenantId(tenantId)
                .metricsKey(key)
                .metricsValue(value)
                .recordTime(LocalDateTime.now())
                .build();
        tenantMetricsMapper.insert(metrics);
        log.debug("Recorded metric for tenant '{}': {} = {}", tenantId, key, value);
    }

    @Override
    public List<TenantMetrics> getMetrics(String tenantId, String key,
                                           LocalDateTime from, LocalDateTime to) {
        if (from == null) {
            from = LocalDateTime.now().minusHours(1);
        }
        if (to == null) {
            to = LocalDateTime.now();
        }
        return tenantMetricsMapper.findMetricsByTenantAndKeyBetween(tenantId, key, from, to);
    }
}
