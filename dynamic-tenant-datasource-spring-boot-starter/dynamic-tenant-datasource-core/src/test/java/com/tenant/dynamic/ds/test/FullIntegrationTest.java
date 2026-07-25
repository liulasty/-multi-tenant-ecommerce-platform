package com.tenant.dynamic.ds.test;

import com.tenant.dynamic.ds.auto.properties.DatasourcePoolProperties;
import com.tenant.dynamic.ds.core.context.TenantContext;
import com.tenant.dynamic.ds.core.router.DynamicDataSource;
import com.tenant.dynamic.ds.pool.HikariDataSourceFactory;
import com.tenant.dynamic.ds.spi.DefaultDialectAdapter;
import com.tenant.dynamic.ds.spi.DefaultTenantRoutingStrategy;
import com.tenant.dynamic.ds.spi.DialectAdapter;
import com.tenant.dynamic.ds.spi.RoutingStrategy;
import com.tenant.dynamic.ds.util.DatasourceConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import static org.junit.jupiter.api.Assertions.*;

class FullIntegrationTest {

    private DynamicDataSource dynamicDataSource;

    @BeforeEach
    void setUp() {
        DatasourcePoolProperties poolProps = new DatasourcePoolProperties();
        poolProps.setMaxPoolSize(5);
        poolProps.setLeakDetectionThresholdMs(30000);
        DialectAdapter dialectAdapter = new DefaultDialectAdapter();
        HikariDataSourceFactory factory = new HikariDataSourceFactory(poolProps, dialectAdapter);
        RoutingStrategy routingStrategy = new DefaultTenantRoutingStrategy();

        DriverManagerDataSource defaultDs = new DriverManagerDataSource();
        defaultDs.setUrl("jdbc:h2:mem:intdefault;DB_CLOSE_DELAY=-1");
        defaultDs.setUsername("sa");
        defaultDs.setPassword("");

        dynamicDataSource = new DynamicDataSource(defaultDs, factory, routingStrategy);
    }

    @AfterEach
    void tearDown() {
        TenantContext.clearAll();
    }

    @Test
    void fullLifecycleTest() throws Exception {
        DatasourceConfig config = new DatasourceConfig("e2e-tenant",
            "jdbc:h2:mem:e2edb;DB_CLOSE_DELAY=-1", "sa", "");
        config.setMaxPoolSize(3);

        dynamicDataSource.addDataSource("e2e-tenant", config);
        assertTrue(dynamicDataSource.containsDataSource("e2e-tenant"));

        TenantContext.setTenantId("e2e-tenant");
        DataSource ds = dynamicDataSource.determineTargetDataSource();
        try (Connection conn = ds.getConnection(); Statement stmt = conn.createStatement()) {
            stmt.execute("CREATE TABLE IF NOT EXISTS e2e_test (id INT PRIMARY KEY, name VARCHAR(50))");
            stmt.execute("INSERT INTO e2e_test VALUES (1, 'tenant-data')");
            ResultSet rs = stmt.executeQuery("SELECT name FROM e2e_test WHERE id = 1");
            assertTrue(rs.next());
            assertEquals("tenant-data", rs.getString(1));
        }

        TenantContext.clear();
        dynamicDataSource.removeDataSource("e2e-tenant");
        assertFalse(dynamicDataSource.containsDataSource("e2e-tenant"));
    }

    @Test
    void concurrentTenantAccessTest() throws Exception {
        int threadCount = 5;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        try {
            for (int i = 0; i < threadCount; i++) {
                String tenantId = "concurrent-" + i;
                DatasourceConfig config = new DatasourceConfig(tenantId,
                    "jdbc:h2:mem:concurrent" + i + ";DB_CLOSE_DELAY=-1", "sa", "");
                dynamicDataSource.addDataSource(tenantId, config);
            }

            CompletableFuture<?>[] futures = new CompletableFuture[threadCount];
            for (int i = 0; i < threadCount; i++) {
                final int idx = i;
                futures[i] = CompletableFuture.runAsync(() -> {
                    String tenantId = "concurrent-" + idx;
                    TenantContext.runWithTenant(tenantId, () -> {
                        try {
                            assertEquals(tenantId, TenantContext.getTenantId());
                            DataSource ds = dynamicDataSource.determineTargetDataSource();
                            try (Connection c = ds.getConnection(); Statement s = c.createStatement()) {
                                s.execute("CREATE TABLE IF NOT EXISTS concurrent_data (val INT)");
                                s.execute("INSERT INTO concurrent_data VALUES (" + idx + ")");
                                ResultSet rs = s.executeQuery("SELECT val FROM concurrent_data");
                                assertTrue(rs.next());
                                assertEquals(idx, rs.getInt(1));
                            }
                        } catch (Exception e) {
                            throw new RuntimeException(e);
                        }
                    });
                }, executor);
            }
            CompletableFuture.allOf(futures).join();
        } finally {
            executor.shutdown();
        }
    }

    @Test
    void defaultDatasourceFallbackTest() throws Exception {
        DataSource ds = dynamicDataSource.determineTargetDataSource();
        assertNotNull(ds);
        try (Connection conn = ds.getConnection(); Statement stmt = conn.createStatement()) {
            stmt.execute("CREATE TABLE IF NOT EXISTS default_test (id INT)");
            stmt.execute("INSERT INTO default_test VALUES (999)");
            ResultSet rs = stmt.executeQuery("SELECT id FROM default_test");
            assertTrue(rs.next());
            assertEquals(999, rs.getInt(1));
        }
    }
}
