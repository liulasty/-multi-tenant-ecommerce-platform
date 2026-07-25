package com.tenant.dynamic.ds.cache;

import com.tenant.dynamic.ds.cache.redis.RedisCacheManager;
import com.tenant.dynamic.ds.spi.DatasourceCache;
import com.tenant.dynamic.ds.util.DatasourceConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class RedisDatasourceCache implements DatasourceCache {

    private static final Logger log = LoggerFactory.getLogger(RedisDatasourceCache.class);

    private final RedisCacheManager redisCache;

    public RedisDatasourceCache(RedisCacheManager redisCache) {
        this.redisCache = redisCache;
    }

    @Override
    public DatasourceConfig get(String tenantId) {
        return redisCache.get(tenantId);
    }

    @Override
    public void put(DatasourceConfig config) {
        redisCache.save(config);
    }

    @Override
    public void evict(String tenantId) {
        redisCache.delete(tenantId);
        log.info("Evicted Redis cache for tenant '{}'", tenantId);
    }
}
