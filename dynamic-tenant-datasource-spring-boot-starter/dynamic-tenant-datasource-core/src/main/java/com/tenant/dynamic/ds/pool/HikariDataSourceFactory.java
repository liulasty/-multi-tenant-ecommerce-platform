package com.tenant.dynamic.ds.pool;

import com.tenant.dynamic.ds.auto.properties.DatasourcePoolProperties;
import com.tenant.dynamic.ds.exception.DataSourceConnectException;
import com.tenant.dynamic.ds.spi.DatasourceCache;
import com.tenant.dynamic.ds.spi.DialectAdapter;
import com.tenant.dynamic.ds.util.DatasourceConfig;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.Statement;

public class HikariDataSourceFactory implements com.tenant.dynamic.ds.spi.DataSourceFactory {

    private static final Logger log = LoggerFactory.getLogger(HikariDataSourceFactory.class);

    private final DatasourcePoolProperties defaultPoolProperties;
    private final DialectAdapter dialectAdapter;

    public HikariDataSourceFactory(DatasourcePoolProperties defaultPoolProperties, DialectAdapter dialectAdapter) {
        this.defaultPoolProperties = defaultPoolProperties;
        this.dialectAdapter = dialectAdapter;
    }

    @Override
    public DataSource create(DatasourceConfig config) {
        try {
            HikariConfig hikariConfig = new HikariConfig();
            hikariConfig.setJdbcUrl(config.getUrl());
            hikariConfig.setUsername(config.getUsername());
            hikariConfig.setPassword(config.getPassword());
            hikariConfig.setDriverClassName(config.getDriverClassName() != null
                ? config.getDriverClassName()
                : dialectAdapter.getDriverClassName());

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

    @Override
    public boolean validate(DatasourceConfig config) {
        try (HikariDataSource ds = newHikariDataSource(config);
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

    @Override
    public void destroy(DataSource dataSource) {
        if (dataSource instanceof HikariDataSource hikariDs) {
            hikariDs.close();
            log.info("Closed HikariDataSource");
        }
    }

    private HikariDataSource newHikariDataSource(DatasourceConfig config) {
        HikariConfig hikariConfig = new HikariConfig();
        hikariConfig.setJdbcUrl(config.getUrl());
        hikariConfig.setUsername(config.getUsername());
        hikariConfig.setPassword(config.getPassword());
        hikariConfig.setDriverClassName(config.getDriverClassName() != null
            ? config.getDriverClassName()
            : dialectAdapter.getDriverClassName());
        hikariConfig.setMaximumPoolSize(2);
        hikariConfig.setConnectionTimeout(5000);
        hikariConfig.setPoolName("Validation-" + config.getTenantId());
        return new HikariDataSource(hikariConfig);
    }
}
