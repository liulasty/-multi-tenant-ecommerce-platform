package com.tenant.dynamic.ds.core.router;

import com.tenant.dynamic.ds.auto.properties.DatasourcePoolProperties;
import com.tenant.dynamic.ds.core.context.TenantContext;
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
import static org.junit.jupiter.api.Assertions.*;

class DynamicDataSourceTest {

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
        defaultDs.setUrl("jdbc:h2:mem:defaultdb;DB_CLOSE_DELAY=-1");
        defaultDs.setUsername("sa");
        defaultDs.setPassword("");

        dynamicDataSource = new DynamicDataSource(defaultDs, factory, routingStrategy);
    }

    @AfterEach
    void tearDown() {
        TenantContext.clearAll();
    }

    @Test
    void shouldReturnDefaultWhenNoTenant() throws Exception {
        DataSource ds = dynamicDataSource.determineTargetDataSource();
        try (Connection conn = ds.getConnection()) {
            assertNotNull(conn);
        }
    }

    @Test
    void shouldReturnDefaultWhenTenantNotFound() throws Exception {
        TenantContext.setTenantId("nonexistent");
        DataSource ds = dynamicDataSource.determineTargetDataSource();
        try (Connection conn = ds.getConnection()) {
            assertNotNull(conn);
        }
    }

    @Test
    void shouldSwitchToTenantDatasource() throws Exception {
        DatasourceConfig config = new DatasourceConfig("tenant-1",
            "jdbc:h2:mem:tenant1db;DB_CLOSE_DELAY=-1", "sa", "");
        dynamicDataSource.addDataSource("tenant-1", config);

        TenantContext.setTenantId("tenant-1");
        DataSource ds = dynamicDataSource.determineTargetDataSource();
        assertNotNull(ds);

        try (Connection conn = ds.getConnection(); Statement stmt = conn.createStatement()) {
            stmt.execute("CREATE TABLE IF NOT EXISTS tenant_test (id INT)");
            stmt.execute("INSERT INTO tenant_test VALUES (1)");
            ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM tenant_test");
            assertTrue(rs.next());
            assertEquals(1, rs.getInt(1));
        }
    }

    @Test
    void shouldSupportMultipleTenants() throws Exception {
        DatasourceConfig config1 = new DatasourceConfig("tenant-a",
            "jdbc:h2:mem:tenanta;DB_CLOSE_DELAY=-1", "sa", "");
        DatasourceConfig config2 = new DatasourceConfig("tenant-b",
            "jdbc:h2:mem:tenantb;DB_CLOSE_DELAY=-1", "sa", "");
        dynamicDataSource.addDataSource("tenant-a", config1);
        dynamicDataSource.addDataSource("tenant-b", config2);

        TenantContext.setTenantId("tenant-a");
        DataSource ds1 = dynamicDataSource.determineTargetDataSource();
        try (Connection c = ds1.getConnection(); Statement s = c.createStatement()) {
            s.execute("CREATE TABLE IF NOT EXISTS tbl (val VARCHAR(20))");
            s.execute("INSERT INTO tbl VALUES ('from-a')");
        }

        TenantContext.clear();
        TenantContext.setTenantId("tenant-b");
        DataSource ds2 = dynamicDataSource.determineTargetDataSource();
        try (Connection c = ds2.getConnection(); Statement s = c.createStatement()) {
            s.execute("CREATE TABLE IF NOT EXISTS tbl (val VARCHAR(20))");
            s.execute("INSERT INTO tbl VALUES ('from-b')");
            ResultSet rs = s.executeQuery("SELECT val FROM tbl");
            assertTrue(rs.next());
            assertEquals("from-b", rs.getString(1));
            assertFalse(rs.next());
        }
    }

    @Test
    void shouldRemoveTenantDatasource() {
        DatasourceConfig config = new DatasourceConfig("tenant-removable",
            "jdbc:h2:mem:removabledb;DB_CLOSE_DELAY=-1", "sa", "");
        dynamicDataSource.addDataSource("tenant-removable", config);
        assertTrue(dynamicDataSource.containsDataSource("tenant-removable"));
        dynamicDataSource.removeDataSource("tenant-removable");
        assertFalse(dynamicDataSource.containsDataSource("tenant-removable"));
    }
}
