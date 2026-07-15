package com.tenant.ecommerce.admin.controller;

import com.tenant.ecommerce.admin.dto.TenantMonitorVO;
import com.tenant.ecommerce.admin.entity.TenantMetrics;
import com.tenant.ecommerce.admin.service.TenantMonitorService;
import com.tenant.ecommerce.common.api.Result;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/admin/monitor")
@RequiredArgsConstructor
public class TenantMonitorController {

    private final TenantMonitorService tenantMonitorService;

    @GetMapping("/{tenantId}/connection-pool")
    public Result<TenantMonitorVO> getConnectionPoolStatus(@PathVariable String tenantId) {
        log.info("REST request to get connection pool status for tenant: {}", tenantId);
        TenantMonitorVO status = tenantMonitorService.getConnectionPoolStatus(tenantId);
        return Result.success(status);
    }

    @PostMapping("/{tenantId}/metrics")
    public Result<Void> recordMetrics(
            @PathVariable String tenantId,
            @RequestParam String key,
            @RequestParam String value) {
        log.info("REST request to record metric for tenant '{}': {} = {}", tenantId, key, value);
        tenantMonitorService.recordMetrics(tenantId, key, value);
        return Result.success();
    }

    @GetMapping("/{tenantId}/metrics")
    public Result<List<TenantMetrics>> getMetrics(
            @PathVariable String tenantId,
            @RequestParam(required = false) String key,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to) {
        log.info("REST request to get metrics for tenant: {}, key={}, from={}, to={}",
                tenantId, key, from, to);
        List<TenantMetrics> metrics = tenantMonitorService.getMetrics(tenantId, key, from, to);
        return Result.success(metrics);
    }
}
