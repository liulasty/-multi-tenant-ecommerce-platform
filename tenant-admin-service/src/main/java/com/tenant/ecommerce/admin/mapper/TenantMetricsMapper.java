package com.tenant.ecommerce.admin.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.tenant.ecommerce.admin.entity.TenantMetrics;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface TenantMetricsMapper extends BaseMapper<TenantMetrics> {

    @Select("SELECT * FROM tenant_metrics WHERE tenant_id = #{tenantId} AND metrics_key = #{metricsKey} " +
            "AND record_time BETWEEN #{from} AND #{to} ORDER BY record_time ASC")
    List<TenantMetrics> findMetricsByTenantAndKeyBetween(
            @Param("tenantId") String tenantId,
            @Param("metricsKey") String metricsKey,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to);
}
