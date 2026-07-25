package com.tenant.dynamic.ds.core.pool;

import com.tenant.dynamic.ds.auto.properties.DatasourcePoolProperties;
import com.tenant.dynamic.ds.pool.HikariDataSourceFactory;
import com.tenant.dynamic.ds.spi.DefaultDialectAdapter;
import com.tenant.dynamic.ds.spi.DialectAdapter;
import com.tenant.dynamic.ds.util.DatasourceConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import javax.sql.DataSource;
import static org.junit.jupiter.api.Assertions.*;

class DataSourceFactoryTest {

    private HikariDataSourceFactory factory;

    @BeforeEach
    void setUp() {
        DatasourcePoolProperties poolProps = new DatasourcePoolProperties();
        poolProps.setMaxPoolSize(5);
        poolProps.setLeakDetectionThresholdMs(30000);
        DialectAdapter dialectAdapter = new DefaultDialectAdapter();
        factory = new HikariDataSourceFactory(poolProps, dialectAdapter);
    }

    @Test
    void shouldCreateHikariDataSource() {
        DatasourceConfig config = new DatasourceConfig("test-tenant",
            "jdbc:h2:mem:testdb;DB_CLOSE_DELAY=-1", "sa", "");
        DataSource ds = factory.create(config);
        assertNotNull(ds);
        assertInstanceOf(HikariDataSource.class, ds);
        HikariDataSource hikariDs = (HikariDataSource) ds;
        assertEquals("Tenant-test-tenant", hikariDs.getPoolName());
        assertEquals(5, hikariDs.getMaximumPoolSize());
        assertTrue(hikariDs.isRunning());
        hikariDs.close();
    }

    @Test
    void shouldValidateConnection() {
        DatasourceConfig config = new DatasourceConfig("test-tenant",
            "jdbc:h2:mem:testdb;DB_CLOSE_DELAY=-1", "sa", "");
        assertTrue(factory.validate(config));
    }

    @Test
    void shouldCreateWithPerConfigPoolSize() {
        DatasourceConfig config = new DatasourceConfig("custom-pool",
            "jdbc:h2:mem:custompool;DB_CLOSE_DELAY=-1", "sa", "");
        config.setMaxPoolSize(3);
        DataSource ds = factory.create(config);
        assertEquals(3, ((HikariDataSource) ds).getMaximumPoolSize());
        ((HikariDataSource) ds).close();
    }

    @Test
    void shouldThrowOnInvalidConfig() {
        DatasourceConfig config = new DatasourceConfig("bad-url",
            "jdbc:mysql://localhost:9999/nonexistent", "bad", "bad");
        assertFalse(factory.validate(config));
    }
}
