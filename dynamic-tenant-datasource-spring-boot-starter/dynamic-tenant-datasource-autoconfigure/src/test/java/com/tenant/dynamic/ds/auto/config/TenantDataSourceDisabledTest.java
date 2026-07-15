package com.tenant.dynamic.ds.auto.config;

import com.tenant.dynamic.ds.monitor.leak.ConnectionLeakDetector;
import com.tenant.dynamic.ds.monitor.metric.DatasourceMetricsCollector;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Verifies that when {@code tenant.datasource.enabled=false}, the tenant datasource
 * auto-configuration does NOT instantiate any tenant-related beans.
 * <p>
 * This test ensures the conditional switch works as intended for deployments
 * that want to disable multi-tenant data source routing.
 */
@SpringBootTest(
    properties = {
        "tenant.datasource.enabled=false",
        "spring.datasource.url=jdbc:h2:mem:disabledtest;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver"
    }
)
class TenantDataSourceDisabledTest {

    @Test
    void dynamicDataSourceShouldNotBeCreated(ApplicationContext context) {
        assertThrows(Exception.class, () ->
            context.getBean(com.tenant.dynamic.ds.core.router.DynamicDataSource.class),
            "DynamicDataSource should not be present when tenant.datasource.enabled=false"
        );
    }

    @Test
    void connectionLeakDetectorShouldNotBeCreated(ApplicationContext context) {
        assertThrows(Exception.class, () ->
            context.getBean(ConnectionLeakDetector.class),
            "ConnectionLeakDetector should not be present"
        );
    }

    @Test
    void datasourceMetricsCollectorShouldNotBeCreated(ApplicationContext context) {
        assertThrows(Exception.class, () ->
            context.getBean(DatasourceMetricsCollector.class),
            "DatasourceMetricsCollector should not be present"
        );
    }

    @Test
    void defaultDataSourceShouldStillPresent(ApplicationContext context) {
        // Even with tenant datasource disabled, the standard Spring DataSource should exist
        assertNotNull(context.getBean(javax.sql.DataSource.class));
    }
}
