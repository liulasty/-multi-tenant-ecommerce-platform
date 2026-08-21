package com.tenant.dynamic.ds.auto.config;

import com.tenant.dynamic.ds.auto.condition.ConditionalOnTenantDatasource;
import com.tenant.dynamic.ds.auto.properties.CacheProperties;
import com.tenant.dynamic.ds.auto.properties.DatasourcePoolProperties;
import com.tenant.dynamic.ds.auto.properties.SyncProperties;
import com.tenant.dynamic.ds.auto.properties.TenantDatasourceProperties;
import com.tenant.dynamic.ds.core.router.DynamicDataSource;
import com.tenant.dynamic.ds.monitor.leak.ConnectionLeakDetector;
import com.tenant.dynamic.ds.monitor.metric.DatasourceMetricsCollector;
import com.tenant.dynamic.ds.spi.DatasourceCache;
import com.tenant.dynamic.ds.spi.DataSourceFactory;
import com.tenant.dynamic.ds.spi.RoutingStrategy;
import com.tenant.dynamic.ds.spi.SyncProvider;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.jdbc.DataSourceProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.scheduling.annotation.EnableScheduling;

import javax.sql.DataSource;

@Configuration(proxyBeanMethods = false)
@ConditionalOnTenantDatasource
@EnableConfigurationProperties({
    TenantDatasourceProperties.class,
    DatasourcePoolProperties.class,
    CacheProperties.class,
    SyncProperties.class
})
@EnableScheduling
@Import({TenantCacheAutoConfiguration.class, TenantRabbitAutoConfiguration.class})
public class TenantDataSourceAutoConfiguration {

    @Bean
    @Primary
    @ConditionalOnMissingBean
    public DynamicDataSource dynamicDataSource(DataSourceProperties dataSourceProperties,
                                                 DataSourceFactory dataSourceFactory,
                                                 RoutingStrategy routingStrategy,
                                                 @Autowired(required = false) SyncProvider syncProvider,
                                                 @Autowired(required = false) DatasourceCache datasourceCache) {
        DriverManagerDataSource defaultDs = new DriverManagerDataSource();
        defaultDs.setUrl(dataSourceProperties.getUrl());
        defaultDs.setUsername(dataSourceProperties.getUsername());
        defaultDs.setPassword(dataSourceProperties.getPassword());
        defaultDs.setDriverClassName(dataSourceProperties.getDriverClassName());
        DynamicDataSource ds = new DynamicDataSource(defaultDs, dataSourceFactory, routingStrategy);
        ds.setSyncProvider(syncProvider);
        ds.setDatasourceCache(datasourceCache);
        return ds;
    }

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnBean(DynamicDataSource.class)
    public ConnectionLeakDetector connectionLeakDetector(DynamicDataSource dynamicDataSource) {
        return new ConnectionLeakDetector(dynamicDataSource);
    }

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnBean(DynamicDataSource.class)
    public TenantDatasourceInitializer tenantDatasourceInitializer(DynamicDataSource dynamicDataSource) {
        return new TenantDatasourceInitializer(dynamicDataSource);
    }

    @Bean
    @ConditionalOnClass(name = "io.micrometer.core.instrument.MeterRegistry")
    @ConditionalOnBean(MeterRegistry.class)
    @ConditionalOnMissingBean
    public DatasourceMetricsCollector datasourceMetricsCollector(
            DynamicDataSource dynamicDataSource, MeterRegistry meterRegistry) {
        return new DatasourceMetricsCollector(dynamicDataSource, meterRegistry);
    }
}
