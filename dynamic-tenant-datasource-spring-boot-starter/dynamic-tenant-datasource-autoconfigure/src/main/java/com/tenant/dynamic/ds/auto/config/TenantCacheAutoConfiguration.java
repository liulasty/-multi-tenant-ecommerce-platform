package com.tenant.dynamic.ds.auto.config;

import com.tenant.dynamic.ds.auto.condition.ConditionalOnTenantDatasource;
import com.tenant.dynamic.ds.auto.properties.CacheProperties;
import com.tenant.dynamic.ds.cache.DatasourceCacheManager;
import com.tenant.dynamic.ds.cache.caffeine.LocalCacheManager;
import com.tenant.dynamic.ds.cache.redis.RedisCacheManager;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.RedisTemplate;

@Configuration(proxyBeanMethods = false)
@ConditionalOnTenantDatasource
public class TenantCacheAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnProperty(value = "tenant.datasource.cache.local-enable", havingValue = "true", matchIfMissing = true)
    public LocalCacheManager localCacheManager(CacheProperties cacheProperties) {
        return new LocalCacheManager(
            cacheProperties.getLocalMaxSize(),
            cacheProperties.getLocalExpireMinutes()
        );
    }

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnBean(RedisTemplate.class)
    public RedisCacheManager redisCacheManager(RedisTemplate<String, Object> redisTemplate,
                                                CacheProperties cacheProperties) {
        return new RedisCacheManager(redisTemplate, cacheProperties.getRedisExpireSeconds());
    }

    @Bean
    @ConditionalOnMissingBean
    public DatasourceCacheManager datasourceCacheManager(
            LocalCacheManager localCacheManager,
            RedisCacheManager redisCacheManager,
            CacheProperties cacheProperties) {
        return new DatasourceCacheManager(
            localCacheManager,
            redisCacheManager,
            cacheProperties.isLocalEnable()
        );
    }
}
