package com.tenant.dynamic.ds.cache.caffeine;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.tenant.dynamic.ds.util.DatasourceConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.concurrent.TimeUnit;

/**
 * @deprecated Phase1 Caffeine 已移除，本地缓存不再维护。Phase2 删除本类。
 */
@Deprecated
public class LocalCacheManager {

    private static final Logger log = LoggerFactory.getLogger(LocalCacheManager.class);

    private final Cache<String, DatasourceConfig> localCache;

    public LocalCacheManager(int maxSize, int expireMinutes) {
        this.localCache = Caffeine.newBuilder()
            .maximumSize(maxSize)
            .expireAfterWrite(expireMinutes, TimeUnit.MINUTES)
            .recordStats()
            .build();
        log.info("Initialized local Caffeine cache: maxSize={}, expireMinutes={}", maxSize, expireMinutes);
    }

    public void put(String tenantId, DatasourceConfig config) {
        localCache.put(tenantId, config);
    }

    public DatasourceConfig get(String tenantId) {
        DatasourceConfig config = localCache.getIfPresent(tenantId);
        if (config != null) {
            log.debug("Local cache hit for tenant '{}'", tenantId);
        }
        return config;
    }

    public void evict(String tenantId) {
        localCache.invalidate(tenantId);
        log.debug("Evicted local cache for tenant '{}'", tenantId);
    }

    public void clear() {
        localCache.invalidateAll();
        log.info("Cleared all local cache entries");
    }

    public CacheStats getStats() {
        var stats = localCache.stats();
        return new CacheStats(stats.hitCount(), stats.missCount(), stats.hitRate());
    }

    public record CacheStats(long hitCount, long missCount, double hitRate) {}
}
