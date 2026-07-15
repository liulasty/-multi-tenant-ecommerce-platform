package com.tenant.dynamic.ds.util;

public final class ConfigCopier {

    private ConfigCopier() {}

    public static DatasourceConfig copyWithOverrides(DatasourceConfig source, DatasourceConfig overrides) {
        if (source == null) return null;
        DatasourceConfig copy = new DatasourceConfig();
        copy.setTenantId(overrides.getTenantId() != null ? overrides.getTenantId() : source.getTenantId());
        copy.setUrl(overrides.getUrl() != null ? overrides.getUrl() : source.getUrl());
        copy.setUsername(overrides.getUsername() != null ? overrides.getUsername() : source.getUsername());
        copy.setPassword(overrides.getPassword() != null ? overrides.getPassword() : source.getPassword());
        copy.setDriverClassName(overrides.getDriverClassName() != null ? overrides.getDriverClassName() : source.getDriverClassName());
        copy.setMaxPoolSize(overrides.getMaxPoolSize() != null ? overrides.getMaxPoolSize() : source.getMaxPoolSize());
        copy.setConnectionTimeoutMs(overrides.getConnectionTimeoutMs() != null ? overrides.getConnectionTimeoutMs() : source.getConnectionTimeoutMs());
        copy.setLeakDetectionThresholdMs(overrides.getLeakDetectionThresholdMs() != null ? overrides.getLeakDetectionThresholdMs() : source.getLeakDetectionThresholdMs());
        copy.setAutoCommit(overrides.getAutoCommit() != null ? overrides.getAutoCommit() : source.getAutoCommit());
        return copy;
    }
}
