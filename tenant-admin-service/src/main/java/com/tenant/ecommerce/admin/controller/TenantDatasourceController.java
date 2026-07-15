package com.tenant.ecommerce.admin.controller;

import com.tenant.ecommerce.admin.dto.TenantDatasourceConfigRequest;
import com.tenant.ecommerce.admin.entity.TenantDatasourceConfig;
import com.tenant.ecommerce.admin.service.TenantDatasourceService;
import com.tenant.ecommerce.common.api.Result;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/admin/datasource")
@RequiredArgsConstructor
public class TenantDatasourceController {

    private final TenantDatasourceService tenantDatasourceService;

    @PutMapping("/{tenantId}")
    public Result<TenantDatasourceConfig> configureDatasource(
            @PathVariable String tenantId,
            @Valid @RequestBody TenantDatasourceConfigRequest request) {
        request.setTenantId(tenantId);
        log.info("REST request to configure datasource for tenant: {}", tenantId);
        TenantDatasourceConfig config = tenantDatasourceService.configureDatasource(request);
        return Result.success(config);
    }

    @GetMapping("/{tenantId}")
    public Result<TenantDatasourceConfig> getDatasourceConfig(@PathVariable String tenantId) {
        log.info("REST request to get datasource config for tenant: {}", tenantId);
        TenantDatasourceConfig config = tenantDatasourceService.getDatasourceConfig(tenantId);
        return Result.success(config);
    }

    @PostMapping("/{tenantId}/validate")
    public Result<Map<String, Object>> validateConnection(@PathVariable String tenantId) {
        log.info("REST request to validate connection for tenant: {}", tenantId);
        boolean valid = tenantDatasourceService.validateConnection(tenantId);
        return Result.success(Map.of("tenantId", tenantId, "valid", valid));
    }

    @DeleteMapping("/{tenantId}")
    public Result<Void> removeDatasource(@PathVariable String tenantId) {
        log.info("REST request to remove datasource for tenant: {}", tenantId);
        tenantDatasourceService.removeDatasource(tenantId);
        return Result.success();
    }
}
