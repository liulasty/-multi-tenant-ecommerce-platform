package com.tenant.dynamic.ds.core.router;

import com.tenant.dynamic.ds.core.context.TenantContext;
import com.tenant.dynamic.ds.spi.DatasourceCache;
import com.tenant.dynamic.ds.spi.DataSourceFactory;
import com.tenant.dynamic.ds.spi.RoutingStrategy;
import com.tenant.dynamic.ds.spi.SyncProvider;
import com.tenant.dynamic.ds.sync.model.DataSourceSyncMsg;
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
    private final RoutingStrategy routingStrategy;
    private final DataSource defaultDataSource;

    private SyncProvider syncProvider;
    private DatasourceCache datasourceCache;

    public DynamicDataSource(DataSource defaultDataSource,
                             DataSourceFactory dataSourceFactory,
                             RoutingStrategy routingStrategy) {
        this.defaultDataSource = defaultDataSource;
        this.dataSourceFactory = dataSourceFactory;
        this.routingStrategy = routingStrategy;
        super.setDefaultTargetDataSource(defaultDataSource);
        super.setTargetDataSources(new ConcurrentHashMap<>());
    }

    public void setSyncProvider(SyncProvider syncProvider) {
        this.syncProvider = syncProvider;
        if (syncProvider != null) {
            syncProvider.registerHandler(this::handleSyncMessage);
        }
    }

    public void setDatasourceCache(DatasourceCache datasourceCache) {
        this.datasourceCache = datasourceCache;
    }

    @Override
    protected Object determineCurrentLookupKey() {
        return routingStrategy.determineLookupKey(TenantContext.getTenantId(), dataSourceMap);
    }

    @Override
    public DataSource determineTargetDataSource() {
        String tenantId = TenantContext.getTenantId();

        // Resolve the lookup key via the configured routing strategy.
        String lookupKey = routingStrategy.determineLookupKey(tenantId, dataSourceMap);

        // If the tenant datasource is not registered yet, restore it from cache before
        // falling back to the default (platform) datasource. Without this, every request
        // for a registered-but-not-yet-loaded tenant silently hits the platform DB, so
        // list vs detail requests can land on different databases (intermittent 404s).
        if (lookupKey == null && tenantId != null && !tenantId.isBlank()) {
            try {
                DatasourceConfig cached = (datasourceCache != null) ? datasourceCache.get(tenantId) : null;
                if (cached != null) {
                    DataSource restored = addDataSourceFromCache(tenantId, cached);
                    if (restored != null) {
                        lookupKey = routingStrategy.determineLookupKey(tenantId, dataSourceMap);
                    }
                }
            } catch (Exception e) {
                log.warn("Failed to restore datasource for tenant '{}' from cache: {}", tenantId, e.getMessage());
            }
        }

        if (lookupKey == null) {
            log.warn("No datasource found for tenant '{}', falling back to default", tenantId);
            return defaultDataSource;
        }

        DataSource ds = dataSourceMap.get(lookupKey);
        if (ds == null) {
            log.debug("Routing tenant '{}' -> DEFAULT (lookupKey={})", tenantId, lookupKey);
            return defaultDataSource;
        }
        log.debug("Routing tenant '{}' -> lookupKey '{}'", tenantId, lookupKey);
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
            if (datasourceCache != null) {
                try {
                    datasourceCache.put(config);
                } catch (Exception e) {
                    log.warn("Failed to cache datasource config for tenant '{}': {}", tenantId, e.getMessage());
                }
            }
            DataSource newDs = dataSourceFactory.create(config);
            dataSourceMap.put(tenantId, newDs);
            super.setTargetDataSources(new ConcurrentHashMap<>(dataSourceMap));
            super.afterPropertiesSet();
            log.info("Added datasource for tenant '{}'", tenantId);

            if (syncProvider != null) {
                syncProvider.broadcast(new DataSourceSyncMsg(DataSourceSyncMsg.Operation.ADD, tenantId, config));
            }
        } finally {
            rwLock.writeLock().unlock();
        }
    }

    /**
     * Register a tenant datasource without broadcasting a sync message.
     * Used for eager startup loading, where broadcasting for every pre-existing
     * tenant would cause a message storm across all service instances.
     */
    public void registerDataSource(String tenantId, DatasourceConfig config) {
        rwLock.writeLock().lock();
        try {
            if (dataSourceMap.containsKey(tenantId)) {
                return;
            }
            DataSource newDs = dataSourceFactory.create(config);
            dataSourceMap.put(tenantId, newDs);
            super.setTargetDataSources(new ConcurrentHashMap<>(dataSourceMap));
            super.afterPropertiesSet();
            log.info("Registered datasource for tenant '{}'", tenantId);

            if (datasourceCache != null) {
                try {
                    datasourceCache.put(config);
                } catch (Exception e) {
                    log.warn("Failed to cache datasource config for tenant '{}': {}", tenantId, e.getMessage());
                }
            }
        } finally {
            rwLock.writeLock().unlock();
        }
    }

    public void removeDataSource(String tenantId) {
        rwLock.writeLock().lock();
        try {
            DataSource removed = dataSourceMap.remove(tenantId);
            if (removed != null) {
                dataSourceFactory.destroy(removed);
                super.setTargetDataSources(new ConcurrentHashMap<>(dataSourceMap));
                super.afterPropertiesSet();
                log.info("Removed datasource for tenant '{}'", tenantId);
            }
            if (datasourceCache != null) {
                try {
                    datasourceCache.evict(tenantId);
                } catch (Exception e) {
                    log.warn("Failed to evict cache for tenant '{}': {}", tenantId, e.getMessage());
                }
            }
            if (syncProvider != null) {
                try {
                    syncProvider.broadcast(new DataSourceSyncMsg(DataSourceSyncMsg.Operation.DELETE, tenantId, null));
                } catch (Exception e) {
                    log.warn("Failed to broadcast delete sync for tenant '{}': {}", tenantId, e.getMessage());
                }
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

    private DataSource addDataSourceFromCache(String tenantId, DatasourceConfig config) {
        rwLock.writeLock().lock();
        try {
            DataSource existing = dataSourceMap.get(tenantId);
            if (existing != null) return existing;
            DataSource newDs = dataSourceFactory.create(config);
            dataSourceMap.put(tenantId, newDs);
            super.setTargetDataSources(new ConcurrentHashMap<>(dataSourceMap));
            super.afterPropertiesSet();
            log.info("Restored datasource for tenant '{}' from cache", tenantId);
            return newDs;
        } finally {
            rwLock.writeLock().unlock();
        }
    }

    private void handleSyncMessage(DataSourceSyncMsg message) {
        switch (message.getOperation()) {
            case ADD, UPDATE -> {
                if (message.getDatasourceConfig() != null) {
                    rwLock.writeLock().lock();
                    try {
                        if (!dataSourceMap.containsKey(message.getTenantId())) {
                            DataSource newDs = dataSourceFactory.create(message.getDatasourceConfig());
                            dataSourceMap.put(message.getTenantId(), newDs);
                            super.setTargetDataSources(new ConcurrentHashMap<>(dataSourceMap));
                            super.afterPropertiesSet();
                            log.info("Synced added datasource for tenant '{}'", message.getTenantId());
                        } else {
                            log.info("Duplicate sync message ignored for tenant '{}'", message.getTenantId());
                        }
                        if (datasourceCache != null) {
                            datasourceCache.put(message.getDatasourceConfig());
                        }
                    } finally {
                        rwLock.writeLock().unlock();
                    }
                }
            }
            case DELETE -> {
                rwLock.writeLock().lock();
                try {
                    DataSource removed = dataSourceMap.remove(message.getTenantId());
                    if (removed != null) {
                        dataSourceFactory.destroy(removed);
                        super.setTargetDataSources(new ConcurrentHashMap<>(dataSourceMap));
                        super.afterPropertiesSet();
                        log.info("Synced removed datasource for tenant '{}'", message.getTenantId());
                    }
                    if (datasourceCache != null) {
                        datasourceCache.evict(message.getTenantId());
                    }
                } finally {
                    rwLock.writeLock().unlock();
                }
            }
        }
    }
}
