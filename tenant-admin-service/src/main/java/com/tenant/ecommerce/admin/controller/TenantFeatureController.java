package com.tenant.ecommerce.admin.controller;

import com.tenant.ecommerce.admin.dto.TenantFeatureFlagRequest;
import com.tenant.ecommerce.admin.entity.TenantFeatureFlag;
import com.tenant.ecommerce.admin.service.TenantFeatureService;
import com.tenant.ecommerce.common.api.Result;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/admin/features")
@RequiredArgsConstructor
public class TenantFeatureController {

    private final TenantFeatureService tenantFeatureService;

    @PutMapping("/{tenantId}")
    public Result<TenantFeatureFlag> setFeatureFlag(
            @PathVariable String tenantId,
            @Valid @RequestBody TenantFeatureFlagRequest request) {
        request.setTenantId(tenantId);
        log.info("REST request to set feature flag for tenant '{}': {}={}",
                tenantId, request.getFeatureKey(), request.getEnabled());
        TenantFeatureFlag featureFlag = tenantFeatureService.setFeatureFlag(request);
        return Result.success(featureFlag);
    }

    @GetMapping("/{tenantId}")
    public Result<List<TenantFeatureFlag>> getFeatureFlags(@PathVariable String tenantId) {
        log.info("REST request to get feature flags for tenant: {}", tenantId);
        List<TenantFeatureFlag> flags = tenantFeatureService.getFeatureFlags(tenantId);
        return Result.success(flags);
    }

    @GetMapping("/{tenantId}/{featureKey}/enabled")
    public Result<Map<String, Object>> isFeatureEnabled(@PathVariable String tenantId,
                                                         @PathVariable String featureKey) {
        log.info("REST request to check feature '{}' enabled for tenant: {}", featureKey, tenantId);
        boolean enabled = tenantFeatureService.isFeatureEnabled(tenantId, featureKey);
        return Result.success(Map.of("tenantId", tenantId, "featureKey", featureKey, "enabled", enabled));
    }
}
