package com.tenant.dynamic.ds.core.router;

import com.tenant.dynamic.ds.core.context.TenantContext;
import com.tenant.dynamic.ds.core.pool.DataSourceFactory;
import com.tenant.dynamic.ds.util.DatasourceConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.datasource.lookup.AbstractRoutingDataSource;
import javax.sql.DataSource;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantReadWriteLock;

public class DynamicDataSource extends AbstractRoutingDataSource {

    private static final Logger log = LoggerFactory.getLogger(DynamicDataSource.class);

    private final Map<String, DataSource> dataSourceMap = new ConcurrentHashMap<>();
    private final ReentrantReadWriteLock rwLock = new ReentrantReadWriteLock();
    private final DataSourceFactory dataSourceFactory;
    private final DataSource defaultDataSource;

    public DynamicDataSource(DataSource defaultDataSource, DataSourceFactory dataSourceFactory) {
        this.defaultDataSource = defaultDataSource;
        this.dataSourceFactory = dataSourceFactory;
        super.setDefaultTargetDataSource(defaultDataSource);
        super.setTargetDataSources(new ConcurrentHashMap<>());
    }

    @Override
    protected Object determineCurrentLookupKey() {
        return TenantContext.getTenantId();
    }

    @Override
    public DataSource determineTargetDataSource() {
        String tenantId = TenantContext.getTenantId();
        if (tenantId == null || tenantId.isBlank()) {
            return defaultDataSource;
        }
        DataSource ds = getDataSource(tenantId);
        if (ds == null) {
            log.warn("No datasource found for tenant '{}', falling back to default", tenantId);
            return defaultDataSource;
        }
        return ds;
    }

    private DataSource getDataSource(String tenantId) {
        DataSource ds = dataSourceMap.get(tenantId);
        if (ds != null) return ds;
        rwLock.readLock().lock();
        try {
            return dataSourceMap.get(tenantId);
        } finally {
            rwLock.readLock().unlock();
        }
    }

    public void addDataSource(String tenantId, DatasourceConfig config) {
        rwLock.writeLock().lock();
        try {
            DataSource newDs = dataSourceFactory.createDataSource(config);
            dataSourceMap.put(tenantId, newDs);
            super.setTargetDataSources(new ConcurrentHashMap<>(dataSourceMap));
            super.afterPropertiesSet();
            log.info("Added datasource for tenant '{}'", tenantId);
        } finally {
            rwLock.writeLock().unlock();
        }
    }

    public void removeDataSource(String tenantId) {
        rwLock.writeLock().lock();
        try {
            DataSource removed = dataSourceMap.remove(tenantId);
            if (removed != null) {
                super.setTargetDataSources(new ConcurrentHashMap<>(dataSourceMap));
                super.afterPropertiesSet();
                log.info("Removed datasource for tenant '{}'", tenantId);
            }
        } finally {
            rwLock.writeLock().unlock();
        }
    }

    public boolean containsDataSource(String tenantId) {
        return dataSourceMap.containsKey(tenantId);
    }

    public DataSource getDefaultDataSource() {
        return defaultDataSource;
    }

    public Map<String, DataSource> getCurrentDataSources() {
        rwLock.readLock().lock();
        try {
            return Map.copyOf(dataSourceMap);
        } finally {
            rwLock.readLock().unlock();
        }
    }
}
