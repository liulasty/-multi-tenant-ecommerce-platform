package com.tenant.dynamic.ds.auto.config;

import com.tenant.dynamic.ds.core.router.DynamicDataSource;
import com.tenant.dynamic.ds.util.DatasourceConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;

/**
 * Eagerly registers every configured tenant datasource at service startup.
 *
 * <p>Tenant datasources are otherwise registered only reactively (RabbitMQ sync message
 * or an admin API call), so a service that restarts boots with an empty datasource map and
 * would route every tenant request to the default (platform) datasource — making list and
 * detail requests hit different databases and causing intermittent 404s. Loading all configs
 * from the platform DB's {@code tenant_datasource_config} table at startup makes tenant
 * routing deterministic from the very first request.
 *
 * <p>Best-effort: a failure to load (e.g. platform DB table missing) is logged and skipped;
 * routing then relies on the reactive cache/sync path.
 */
public class TenantDatasourceInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(TenantDatasourceInitializer.class);

    private static final String LOAD_SQL =
            "SELECT tenant_id, db_url, db_username, db_password, driver_class_name, max_pool_size "
          + "FROM tenant_datasource_config";

    private final DynamicDataSource dynamicDataSource;

    public TenantDatasourceInitializer(DynamicDataSource dynamicDataSource) {
        this.dynamicDataSource = dynamicDataSource;
    }

    @Override
    public void run(ApplicationArguments args) {
        DataSource defaultDs = dynamicDataSource.getDefaultDataSource();
        if (defaultDs == null) {
            return;
        }

        int registered = 0;
        try (Connection conn = defaultDs.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(LOAD_SQL)) {
            while (rs.next()) {
                String tenantId = rs.getString("tenant_id");
                try {
                    DatasourceConfig config = new DatasourceConfig(
                            tenantId,
                            rs.getString("db_url"),
                            rs.getString("db_username"),
                            rs.getString("db_password"));
                    String driver = rs.getString("driver_class_name");
                    if (driver != null && !driver.isBlank()) {
                        config.setDriverClassName(driver);
                    }
                    int maxPool = rs.getInt("max_pool_size");
                    if (!rs.wasNull()) {
                        config.setMaxPoolSize(maxPool);
                    }
                    dynamicDataSource.registerDataSource(tenantId, config);
                    registered++;
                } catch (Exception e) {
                    log.warn("Failed to register datasource for tenant '{}' at startup: {}",
                            tenantId, e.getMessage());
                }
            }
            if (registered > 0) {
                log.info("Eagerly registered {} tenant datasource(s) at startup", registered);
            }
        } catch (Exception e) {
            log.warn("Skipped eager datasource loading ({}). Tenant routing will rely on cache/sync.",
                    e.getMessage());
        }
    }
}
