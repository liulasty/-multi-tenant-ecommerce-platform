package com.tenant.dynamic.ds.auto.config;

import com.tenant.dynamic.ds.auto.condition.ConditionalOnTenantDatasource;
import com.tenant.dynamic.ds.auto.properties.SyncProperties;
import com.tenant.dynamic.ds.cache.DatasourceCacheManager;
import com.tenant.dynamic.ds.core.router.DynamicDataSource;
import com.tenant.dynamic.ds.sync.rabbit.DataSourceSyncConsumer;
import com.tenant.dynamic.ds.sync.rabbit.DataSourceSyncProducer;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@ConditionalOnTenantDatasource
@ConditionalOnClass(name = "org.springframework.amqp.rabbit.core.RabbitTemplate")
@ConditionalOnProperty(value = "tenant.datasource.sync.mq-enable", havingValue = "true", matchIfMissing = true)
public class TenantRabbitAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public MessageConverter jacksonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    public DirectExchange tenantSyncExchange(SyncProperties syncProperties) {
        return ExchangeBuilder.directExchange(syncProperties.getExchangeName()).durable(true).build();
    }

    @Bean
    public Queue tenantSyncQueue(SyncProperties syncProperties) {
        return QueueBuilder.durable(syncProperties.getQueueName()).build();
    }

    @Bean
    public Binding tenantSyncBinding(Queue tenantSyncQueue, DirectExchange tenantSyncExchange,
                                      SyncProperties syncProperties) {
        return BindingBuilder.bind(tenantSyncQueue)
            .to(tenantSyncExchange)
            .with(syncProperties.getRoutingKey());
    }

    @Bean
    @ConditionalOnMissingBean
    public DataSourceSyncProducer dataSourceSyncProducer(
            RabbitTemplate rabbitTemplate, SyncProperties syncProperties) {
        return new DataSourceSyncProducer(
            rabbitTemplate, syncProperties.getExchangeName(), syncProperties.getRoutingKey());
    }

    @Bean
    @ConditionalOnMissingBean
    public DataSourceSyncConsumer dataSourceSyncConsumer(
            DynamicDataSource dynamicDataSource, DatasourceCacheManager cacheManager) {
        return new DataSourceSyncConsumer(dynamicDataSource, cacheManager);
    }
}
