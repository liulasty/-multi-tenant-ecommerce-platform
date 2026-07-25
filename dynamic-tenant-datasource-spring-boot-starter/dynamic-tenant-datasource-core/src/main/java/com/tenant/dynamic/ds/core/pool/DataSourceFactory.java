package com.tenant.dynamic.ds.core.pool;

import com.tenant.dynamic.ds.auto.properties.DatasourcePoolProperties;
import com.tenant.dynamic.ds.exception.DataSourceConnectException;
import com.tenant.dynamic.ds.spi.DefaultDialectAdapter;
import com.tenant.dynamic.ds.util.DatasourceConfig;
import com.tenant.dynamic.ds.util.DatabaseType;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.Statement;

/**
 * @deprecated Phase1 SPI 重构过渡类，Phase2 完全移除，请使用 {@link com.tenant.dynamic.ds.pool.HikariDataSourceFactory} 替代
 */
@Deprecated
public class DataSourceFactory {

    private static final Logger log = LoggerFactory.getLogger(DataSourceFactory.class);

    private final DatasourcePoolProperties defaultPoolProperties;

    public DataSourceFactory(DatasourcePoolProperties defaultPoolProperties) {
        this.defaultPoolProperties = defaultPoolProperties;
    }

    public HikariDataSource createDataSource(DatasourceConfig config) {
        try {
            HikariConfig hikariConfig = new HikariConfig();
            hikariConfig.setJdbcUrl(config.getUrl());
            hikariConfig.setUsername(config.getUsername());
            hikariConfig.setPassword(config.getPassword());
            hikariConfig.setDriverClassName(config.getDriverClassName() != null
                ? config.getDriverClassName()
                : DatabaseType.fromUrl(config.getUrl()).getDriverClassName());

            hikariConfig.setMaximumPoolSize(
                config.getMaxPoolSize() != null ? config.getMaxPoolSize() : defaultPoolProperties.getMaxPoolSize());
            hikariConfig.setMinimumIdle(defaultPoolProperties.getMinIdle());
            hikariConfig.setConnectionTimeout(
                config.getConnectionTimeoutMs() != null ? config.getConnectionTimeoutMs() : defaultPoolProperties.getConnectionTimeoutMs());
            hikariConfig.setIdleTimeout(defaultPoolProperties.getIdleTimeoutMs());
            hikariConfig.setMaxLifetime(defaultPoolProperties.getMaxLifetimeMs());
            hikariConfig.setLeakDetectionThreshold(
                config.getLeakDetectionThresholdMs() != null ? config.getLeakDetectionThresholdMs() : defaultPoolProperties.getLeakDetectionThresholdMs());
            hikariConfig.setConnectionTestQuery(defaultPoolProperties.getValidationQuery());
            hikariConfig.setAutoCommit(defaultPoolProperties.isAutoCommit());
            hikariConfig.setPoolName("Tenant-" + config.getTenantId());
            hikariConfig.setRegisterMbeans(true);

            HikariDataSource ds = new HikariDataSource(hikariConfig);
            log.info("Created HikariDataSource for tenant '{}', URL: {}", config.getTenantId(), config.getUrl());
            return ds;
        } catch (Exception e) {
            throw new DataSourceConnectException(config.getTenantId(), e);
        }
    }

    public boolean validateDataSource(DatasourceConfig config) {
        try (HikariDataSource ds = createDataSource(config);
             Connection conn = ds.getConnection();
             Statement stmt = conn.createStatement()) {
            boolean valid = stmt.execute(defaultPoolProperties.getValidationQuery());
            log.info("Datasource validation for tenant '{}': {}", config.getTenantId(), valid ? "SUCCESS" : "FAILED");
            return valid;
        } catch (Exception e) {
            log.error("Datasource validation failed for tenant '{}': {}", config.getTenantId(), e.getMessage());
            return false;
        }
    }
}
