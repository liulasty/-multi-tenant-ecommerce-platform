package com.tenant.dynamic.ds.auto.config;

import com.tenant.dynamic.ds.auto.condition.ConditionalOnTenantDatasource;
import com.tenant.dynamic.ds.auto.properties.DatasourcePoolProperties;
import com.tenant.dynamic.ds.auto.properties.SyncProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import com.tenant.dynamic.ds.cache.RedisDatasourceCache;
import com.tenant.dynamic.ds.cache.redis.RedisCacheManager;
import com.tenant.dynamic.ds.pool.HikariDataSourceFactory;
import com.tenant.dynamic.ds.spi.DatasourceCache;
import com.tenant.dynamic.ds.spi.DialectAdapter;
import com.tenant.dynamic.ds.spi.RoutingStrategy;
import com.tenant.dynamic.ds.spi.DefaultDialectAdapter;
import com.tenant.dynamic.ds.spi.DefaultTenantRoutingStrategy;
import com.tenant.dynamic.ds.spi.DataSourceFactory;
import com.tenant.dynamic.ds.spi.SyncProvider;
import com.tenant.dynamic.ds.sync.rabbit.RabbitMqSyncProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@ConditionalOnTenantDatasource
@EnableConfigurationProperties({DatasourcePoolProperties.class, SyncProperties.class})
public class SpiAutoConfiguration {

    private static final Logger log = LoggerFactory.getLogger(SpiAutoConfiguration.class);

    @Bean
    @ConditionalOnMissingBean
    public RoutingStrategy routingStrategy() {
        DefaultTenantRoutingStrategy bean = new DefaultTenantRoutingStrategy();
        log.info("Creating bean 'routingStrategy' -> DefaultTenantRoutingStrategy");
        return bean;
    }

    @Bean
    @ConditionalOnMissingBean
    public DialectAdapter dialectAdapter() {
        DefaultDialectAdapter bean = new DefaultDialectAdapter();
        log.info("Creating bean 'dialectAdapter' -> DefaultDialectAdapter");
        return bean;
    }

    @Bean
    @ConditionalOnMissingBean
    public DataSourceFactory dataSourceFactory(
            DatasourcePoolProperties poolProperties, DialectAdapter dialectAdapter) {
        HikariDataSourceFactory bean = new HikariDataSourceFactory(poolProperties, dialectAdapter);
        log.info("Creating bean 'dataSourceFactory' -> HikariDataSourceFactory");
        return bean;
    }

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnBean(RedisTemplate.class)
    public DatasourceCache datasourceCache(RedisCacheManager redisCacheManager) {
        RedisDatasourceCache bean = new RedisDatasourceCache(redisCacheManager);
        log.info("Creating bean 'datasourceCache' -> RedisDatasourceCache");
        return bean;
    }

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnClass(name = "org.springframework.amqp.rabbit.core.RabbitTemplate")
    @ConditionalOnProperty(value = "tenant.datasource.sync.mq-enable", havingValue = "true", matchIfMissing = true)
    public SyncProvider syncProvider(RabbitTemplate rabbitTemplate, SyncProperties syncProperties) {
        RabbitMqSyncProvider bean = new RabbitMqSyncProvider(
                rabbitTemplate,
                syncProperties.getExchangeName(),
                syncProperties.getRoutingKey());
        log.info("Creating bean 'syncProvider' -> RabbitMqSyncProvider");
        return bean;
    }

    /**
     * Phase 1 向后兼容：为旧 {@code core.pool.DataSourceFactory} 提供 bean，供 TenantServiceImpl 注入。
     * Phase 2 移除 TenantServiceImpl 中未使用的字段后，此方法可删除。
     */
    @Bean
    @ConditionalOnMissingBean
    public com.tenant.dynamic.ds.core.pool.DataSourceFactory legacyDataSourceFactory(
            DatasourcePoolProperties poolProperties) {
        com.tenant.dynamic.ds.core.pool.DataSourceFactory bean =
                new com.tenant.dynamic.ds.core.pool.DataSourceFactory(poolProperties);
        log.info("Creating bean 'legacyDataSourceFactory' -> DataSourceFactory (core.pool, deprecated)");
        return bean;
    }

    /**
     * Phase 1 向后兼容：为旧 {@code DataSourceSyncProducer} 提供 bean，供 TenantServiceImpl 注入。
     * Phase 2 移除 TenantServiceImpl 中未使用的字段后，此方法可删除。
     */
    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnClass(name = "org.springframework.amqp.rabbit.core.RabbitTemplate")
    public com.tenant.dynamic.ds.sync.rabbit.DataSourceSyncProducer dataSourceSyncProducer(
            RabbitTemplate rabbitTemplate, SyncProperties syncProperties) {
        com.tenant.dynamic.ds.sync.rabbit.DataSourceSyncProducer bean =
                new com.tenant.dynamic.ds.sync.rabbit.DataSourceSyncProducer(
                    rabbitTemplate, syncProperties.getExchangeName(), syncProperties.getRoutingKey());
        log.info("Creating bean 'dataSourceSyncProducer' -> DataSourceSyncProducer (deprecated)");
        return bean;
    }
}
