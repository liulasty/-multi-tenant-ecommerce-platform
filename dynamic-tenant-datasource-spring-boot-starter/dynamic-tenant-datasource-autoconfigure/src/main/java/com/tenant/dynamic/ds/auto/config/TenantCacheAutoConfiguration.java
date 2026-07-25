package com.tenant.dynamic.ds.auto.config;

import com.tenant.dynamic.ds.auto.condition.ConditionalOnTenantDatasource;
import com.tenant.dynamic.ds.auto.properties.CacheProperties;
import com.tenant.dynamic.ds.cache.RedisDatasourceCache;
import com.tenant.dynamic.ds.cache.redis.RedisCacheManager;
import com.tenant.dynamic.ds.spi.DatasourceCache;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.RedisTemplate;

@Configuration(proxyBeanMethods = false)
@ConditionalOnTenantDatasource
public class TenantCacheAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnBean(RedisTemplate.class)
    public RedisCacheManager redisCacheManager(RedisTemplate<String, Object> redisTemplate,
                                                CacheProperties cacheProperties) {
        return new RedisCacheManager(redisTemplate, cacheProperties.getRedisExpireSeconds());
    }

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnBean(RedisTemplate.class)
    public DatasourceCache datasourceCache(RedisCacheManager redisCacheManager) {
        return new RedisDatasourceCache(redisCacheManager);
    }
}
