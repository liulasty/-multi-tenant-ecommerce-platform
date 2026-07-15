package com.tenant.dynamic.ds.core.pool;

import com.tenant.dynamic.ds.auto.properties.DatasourcePoolProperties;
import com.tenant.dynamic.ds.util.DatasourceConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DataSourceFactoryTest {

    private DataSourceFactory factory;

    @BeforeEach
    void setUp() {
        DatasourcePoolProperties poolProps = new DatasourcePoolProperties();
        poolProps.setMaxPoolSize(5);
        poolProps.setLeakDetectionThresholdMs(30000);
        factory = new DataSourceFactory(poolProps);
    }

    @Test
    void shouldCreateHikariDataSource() {
        DatasourceConfig config = new DatasourceConfig("test-tenant",
            "jdbc:h2:mem:testdb;DB_CLOSE_DELAY=-1", "sa", "");
        HikariDataSource ds = factory.createDataSource(config);
        assertNotNull(ds);
        assertEquals("Tenant-test-tenant", ds.getPoolName());
        assertEquals(5, ds.getMaximumPoolSize());
        assertTrue(ds.isRunning());
        ds.close();
    }

    @Test
    void shouldValidateConnection() {
        DatasourceConfig config = new DatasourceConfig("test-tenant",
            "jdbc:h2:mem:testdb;DB_CLOSE_DELAY=-1", "sa", "");
        assertTrue(factory.validateDataSource(config));
    }

    @Test
    void shouldCreateWithPerConfigPoolSize() {
        DatasourceConfig config = new DatasourceConfig("custom-pool",
            "jdbc:h2:mem:custompool;DB_CLOSE_DELAY=-1", "sa", "");
        config.setMaxPoolSize(3);
        HikariDataSource ds = factory.createDataSource(config);
        assertEquals(3, ds.getMaximumPoolSize());
        ds.close();
    }

    @Test
    void shouldThrowOnInvalidConfig() {
        DatasourceConfig config = new DatasourceConfig("bad-url",
            "jdbc:mysql://localhost:9999/nonexistent", "bad", "bad");
        assertFalse(factory.validateDataSource(config));
    }
}
