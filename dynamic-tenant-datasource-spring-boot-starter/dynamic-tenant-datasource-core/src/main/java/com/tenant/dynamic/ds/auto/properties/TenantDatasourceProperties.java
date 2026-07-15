package com.tenant.dynamic.ds.auto.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.NestedConfigurationProperty;

@ConfigurationProperties(prefix = "tenant.datasource")
public class TenantDatasourceProperties {
    private boolean enabled = true;
    @NestedConfigurationProperty
    private DatasourcePoolProperties pool = new DatasourcePoolProperties();
    @NestedConfigurationProperty
    private CacheProperties cache = new CacheProperties();
    @NestedConfigurationProperty
    private SyncProperties sync = new SyncProperties();

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public DatasourcePoolProperties getPool() { return pool; }
    public void setPool(DatasourcePoolProperties pool) { this.pool = pool; }
    public CacheProperties getCache() { return cache; }
    public void setCache(CacheProperties cache) { this.cache = cache; }
    public SyncProperties getSync() { return sync; }
    public void setSync(SyncProperties sync) { this.sync = sync; }
}
