package com.tenant.ecommerce.admin.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.tenant.dynamic.ds.core.pool.DataSourceFactory;
import com.tenant.dynamic.ds.core.router.DynamicDataSource;
import com.tenant.dynamic.ds.util.DatasourceConfig;
import com.tenant.ecommerce.admin.dto.TenantDatasourceConfigRequest;
import com.tenant.ecommerce.admin.entity.TenantDatasourceConfig;
import com.tenant.ecommerce.admin.mapper.TenantDatasourceConfigMapper;
import com.tenant.ecommerce.admin.service.TenantDatasourceService;
import com.tenant.ecommerce.common.api.ResultCode;
import com.tenant.ecommerce.common.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Slf4j
@Service
@RequiredArgsConstructor
public class TenantDatasourceServiceImpl implements TenantDatasourceService {

    private final TenantDatasourceConfigMapper tenantDatasourceConfigMapper;
    private final DynamicDataSource dynamicDataSource;
    private final DataSourceFactory dataSourceFactory;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TenantDatasourceConfig configureDatasource(TenantDatasourceConfigRequest request) {
        LambdaQueryWrapper<TenantDatasourceConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TenantDatasourceConfig::getTenantId, request.getTenantId());
        TenantDatasourceConfig existing = tenantDatasourceConfigMapper.selectOne(wrapper);

        if (existing != null) {
            // Update existing configuration
            existing.setDbUrl(request.getDbUrl());
            existing.setDbUsername(request.getDbUsername());
            existing.setDbPassword(request.getDbPassword());
            if (request.getDriverClassName() != null) {
                existing.setDriverClassName(request.getDriverClassName());
            }
            if (request.getMaxPoolSize() != null) {
                existing.setMaxPoolSize(request.getMaxPoolSize());
            }
            existing.setUpdateTime(LocalDateTime.now());
            tenantDatasourceConfigMapper.updateById(existing);

            // Update the datasource in DynamicDataSource
            DatasourceConfig dsConfig = new DatasourceConfig(
                    request.getTenantId(),
                    request.getDbUrl(),
                    request.getDbUsername(),
                    request.getDbPassword()
            );
            dsConfig.setDriverClassName(existing.getDriverClassName());
            dsConfig.setMaxPoolSize(existing.getMaxPoolSize());

            // Remove old and add new
            dynamicDataSource.removeDataSource(request.getTenantId());
            dynamicDataSource.addDataSource(request.getTenantId(), dsConfig);

            log.info("Updated datasource config for tenant '{}'", request.getTenantId());
            return existing;
        } else {
            // Create new configuration
            TenantDatasourceConfig config = TenantDatasourceConfig.builder()
                    .tenantId(request.getTenantId())
                    .dbUrl(request.getDbUrl())
                    .dbUsername(request.getDbUsername())
                    .dbPassword(request.getDbPassword())
                    .driverClassName(request.getDriverClassName() != null
                            ? request.getDriverClassName() : "com.mysql.cj.jdbc.Driver")
                    .maxPoolSize(request.getMaxPoolSize() != null
                            ? request.getMaxPoolSize() : 10)
                    .createTime(LocalDateTime.now())
                    .updateTime(LocalDateTime.now())
                    .build();
            tenantDatasourceConfigMapper.insert(config);

            // Register with DynamicDataSource
            DatasourceConfig dsConfig = new DatasourceConfig(
                    request.getTenantId(),
                    config.getDbUrl(),
                    config.getDbUsername(),
                    config.getDbPassword()
            );
            dsConfig.setDriverClassName(config.getDriverClassName());
            dsConfig.setMaxPoolSize(config.getMaxPoolSize());
            dynamicDataSource.addDataSource(request.getTenantId(), dsConfig);

            log.info("Created datasource config for tenant '{}'", request.getTenantId());
            return config;
        }
    }

    @Override
    public TenantDatasourceConfig getDatasourceConfig(String tenantId) {
        LambdaQueryWrapper<TenantDatasourceConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TenantDatasourceConfig::getTenantId, tenantId);
        TenantDatasourceConfig config = tenantDatasourceConfigMapper.selectOne(wrapper);
        if (config == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(),
                    "Datasource config not found for tenant: " + tenantId);
        }
        return config;
    }

    @Override
    public boolean validateConnection(String tenantId) {
        TenantDatasourceConfig config = getDatasourceConfig(tenantId);
        DatasourceConfig dsConfig = new DatasourceConfig(
                tenantId,
                config.getDbUrl(),
                config.getDbUsername(),
                config.getDbPassword()
        );
        dsConfig.setDriverClassName(config.getDriverClassName());
        dsConfig.setMaxPoolSize(config.getMaxPoolSize());

        boolean valid = dataSourceFactory.validateDataSource(dsConfig);
        log.info("Connection validation for tenant '{}': {}", tenantId, valid ? "SUCCESS" : "FAILED");
        return valid;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void removeDatasource(String tenantId) {
        // Remove from DynamicDataSource
        if (dynamicDataSource.containsDataSource(tenantId)) {
            dynamicDataSource.removeDataSource(tenantId);
        }

        // Delete from database
        LambdaQueryWrapper<TenantDatasourceConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TenantDatasourceConfig::getTenantId, tenantId);
        tenantDatasourceConfigMapper.delete(wrapper);

        log.info("Removed datasource for tenant '{}'", tenantId);
    }
}
