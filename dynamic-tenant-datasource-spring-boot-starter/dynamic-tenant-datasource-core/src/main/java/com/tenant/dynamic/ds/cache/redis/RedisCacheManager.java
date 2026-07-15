package com.tenant.dynamic.ds.cache.redis;

import com.tenant.dynamic.ds.util.DatasourceConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.RedisTemplate;
import java.util.concurrent.TimeUnit;

public class RedisCacheManager {

    private static final Logger log = LoggerFactory.getLogger(RedisCacheManager.class);
    private static final String KEY_PREFIX = "tenant:ds:config:";

    private final RedisTemplate<String, Object> redisTemplate;
    private final long expireSeconds;

    public RedisCacheManager(RedisTemplate<String, Object> redisTemplate, long expireSeconds) {
        this.redisTemplate = redisTemplate;
        this.expireSeconds = expireSeconds;
    }

    public void save(DatasourceConfig config) {
        String key = buildKey(config.getTenantId());
        redisTemplate.opsForValue().set(key, config, expireSeconds, TimeUnit.SECONDS);
        log.debug("Saved datasource config to Redis for tenant '{}'", config.getTenantId());
    }

    public DatasourceConfig get(String tenantId) {
        String key = buildKey(tenantId);
        Object val = redisTemplate.opsForValue().get(key);
        if (val instanceof DatasourceConfig config) {
            log.debug("Redis cache hit for tenant '{}'", tenantId);
            return config;
        }
        return null;
    }

    public void delete(String tenantId) {
        String key = buildKey(tenantId);
        redisTemplate.delete(key);
        log.debug("Deleted Redis cache entry for tenant '{}'", tenantId);
    }

    private static String buildKey(String tenantId) {
        return KEY_PREFIX + tenantId;
    }
}
