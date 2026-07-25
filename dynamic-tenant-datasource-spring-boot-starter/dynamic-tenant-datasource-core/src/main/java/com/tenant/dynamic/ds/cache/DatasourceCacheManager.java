package com.tenant.dynamic.ds.cache;

import com.tenant.dynamic.ds.cache.caffeine.LocalCacheManager;
import com.tenant.dynamic.ds.cache.redis.RedisCacheManager;
import com.tenant.dynamic.ds.util.DatasourceConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * @deprecated Phase1 SPI 重构过渡类，Phase2 完全移除，请使用 {@link com.tenant.dynamic.ds.spi.DatasourceCache} SPI 接口替代
 */
@Deprecated
public class DatasourceCacheManager {

    private static final Logger log = LoggerFactory.getLogger(DatasourceCacheManager.class);

    private final LocalCacheManager localCache;
    private final RedisCacheManager redisCache;
    private final boolean localCacheEnabled;

    public DatasourceCacheManager(LocalCacheManager localCache, RedisCacheManager redisCache, boolean localCacheEnabled) {
        this.localCache = localCache;
        this.redisCache = redisCache;
        this.localCacheEnabled = localCacheEnabled;
    }

    public DatasourceConfig get(String tenantId) {
        if (localCacheEnabled) {
            DatasourceConfig local = localCache.get(tenantId);
            if (local != null) return local;
        }
        DatasourceConfig redis = redisCache.get(tenantId);
        if (redis != null && localCacheEnabled) {
            localCache.put(tenantId, redis);
        }
        return redis;
    }

    public void put(DatasourceConfig config) {
        if (localCacheEnabled) {
            localCache.put(config.getTenantId(), config);
        }
        redisCache.save(config);
    }

    public void evict(String tenantId) {
        if (localCacheEnabled) {
            localCache.evict(tenantId);
        }
        redisCache.delete(tenantId);
        log.info("Evicted all cache entries for tenant '{}'", tenantId);
    }
}
