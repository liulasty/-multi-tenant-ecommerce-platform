package com.tenant.demo.custom.spi;

import com.tenant.dynamic.ds.spi.DatasourceCache;
import com.tenant.dynamic.ds.spi.DataSourceFactory;
import com.tenant.dynamic.ds.spi.DialectAdapter;
import com.tenant.dynamic.ds.spi.RoutingStrategy;
import com.tenant.dynamic.ds.spi.SyncProvider;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@Slf4j
@SpringBootApplication
@RequiredArgsConstructor
public class DemoCustomSpiApplication {

    private final RoutingStrategy routingStrategy;
    private final DialectAdapter dialectAdapter;
    private final DataSourceFactory dataSourceFactory;
    private final DatasourceCache datasourceCache;
    private final SyncProvider syncProvider;

    public static void main(String[] args) {
        SpringApplication.run(DemoCustomSpiApplication.class, args);
    }

    @PostConstruct
    public void verify() {
        log.info("========== SPI 可插拔验证 ==========");
        log.info("RoutingStrategy  : {} -> {}", routingStrategy.getClass().getSimpleName(), routingStrategy);
        log.info("DialectAdapter   : {} -> {}", dialectAdapter.getClass().getSimpleName(), dialectAdapter);
        log.info("DataSourceFactory: {} -> {}", dataSourceFactory.getClass().getSimpleName(), dataSourceFactory);
        log.info("DatasourceCache  : {} -> {}", datasourceCache.getClass().getSimpleName(), datasourceCache);
        log.info("SyncProvider     : {} -> {}", syncProvider.getClass().getSimpleName(), syncProvider);
        log.info("====================================");

        // 验证自定义 RoutingStrategy
        assert routingStrategy.getClass().getSimpleName().equals("FixedTenantRoutingStrategy")
                : "Expected FixedTenantRoutingStrategy but got " + routingStrategy.getClass().getSimpleName();

        // 验证自定义 DialectAdapter
        assert dialectAdapter.getClass().getSimpleName().equals("PostgresDialectAdapter")
                : "Expected PostgresDialectAdapter but got " + dialectAdapter.getClass().getSimpleName();

        // 验证自定义 DataSourceFactory
        assert dataSourceFactory.getClass().getSimpleName().equals("H2DataSourceFactory")
                : "Expected H2DataSourceFactory but got " + dataSourceFactory.getClass().getSimpleName();

        // 验证自定义 DatasourceCache
        assert datasourceCache.getClass().getSimpleName().equals("InMemoryDatasourceCache")
                : "Expected InMemoryDatasourceCache but got " + datasourceCache.getClass().getSimpleName();

        // 验证自定义 SyncProvider
        assert syncProvider.getClass().getSimpleName().equals("NoopSyncProvider")
                : "Expected NoopSyncProvider but got " + syncProvider.getClass().getSimpleName();

        log.info("所有 5 个 SPI 自定义实现验证通过！");
    }
}
