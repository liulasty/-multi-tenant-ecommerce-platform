package com.tenant.ecommerce.admin.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.tenant.ecommerce.admin.dto.TenantFeatureFlagRequest;
import com.tenant.ecommerce.admin.entity.TenantFeatureFlag;
import com.tenant.ecommerce.admin.mapper.TenantFeatureFlagMapper;
import com.tenant.ecommerce.admin.service.TenantFeatureService;
import com.tenant.ecommerce.common.api.ResultCode;
import com.tenant.ecommerce.common.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class TenantFeatureServiceImpl implements TenantFeatureService {

    private final TenantFeatureFlagMapper tenantFeatureFlagMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TenantFeatureFlag setFeatureFlag(TenantFeatureFlagRequest request) {
        TenantFeatureFlag existing = tenantFeatureFlagMapper
                .findByTenantIdAndFeatureKey(request.getTenantId(), request.getFeatureKey())
                .orElse(null);

        if (existing != null) {
            existing.setEnabled(request.getEnabled());
            existing.setUpdateTime(LocalDateTime.now());
            tenantFeatureFlagMapper.updateById(existing);
            log.info("Updated feature flag: tenantId={}, featureKey={}, enabled={}",
                    request.getTenantId(), request.getFeatureKey(), request.getEnabled());
            return existing;
        } else {
            TenantFeatureFlag featureFlag = TenantFeatureFlag.builder()
                    .tenantId(request.getTenantId())
                    .featureKey(request.getFeatureKey())
                    .enabled(request.getEnabled())
                    .createTime(LocalDateTime.now())
                    .updateTime(LocalDateTime.now())
                    .build();
            tenantFeatureFlagMapper.insert(featureFlag);
            log.info("Created feature flag: tenantId={}, featureKey={}, enabled={}",
                    request.getTenantId(), request.getFeatureKey(), request.getEnabled());
            return featureFlag;
        }
    }

    @Override
    public List<TenantFeatureFlag> getFeatureFlags(String tenantId) {
        LambdaQueryWrapper<TenantFeatureFlag> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TenantFeatureFlag::getTenantId, tenantId);
        return tenantFeatureFlagMapper.selectList(wrapper);
    }

    @Override
    public boolean isFeatureEnabled(String tenantId, String featureKey) {
        TenantFeatureFlag featureFlag = tenantFeatureFlagMapper
                .findByTenantIdAndFeatureKey(tenantId, featureKey)
                .orElse(null);
        if (featureFlag == null) {
            return false;
        }
        return Boolean.TRUE.equals(featureFlag.getEnabled());
    }
}
