package com.tenant.ecommerce.admin.service;

import com.tenant.ecommerce.admin.dto.TenantFeatureFlagRequest;
import com.tenant.ecommerce.admin.entity.TenantFeatureFlag;

import java.util.List;

public interface TenantFeatureService {

    TenantFeatureFlag setFeatureFlag(TenantFeatureFlagRequest request);

    List<TenantFeatureFlag> getFeatureFlags(String tenantId);

    boolean isFeatureEnabled(String tenantId, String featureKey);
}
