package com.tenant.demo.custom.spi;

import com.tenant.dynamic.ds.spi.DataSourceFactory;
import com.tenant.dynamic.ds.util.DatasourceConfig;
import lombok.extern.slf4j.Slf4j;
import org.h2.jdbcx.JdbcDataSource;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;

/**
 * 自定义 DataSourceFactory：使用 H2 内存数据库替代 HikariCP。
 */
@Slf4j
@Component
public class H2DataSourceFactory implements DataSourceFactory {

    @Override
    public DataSource create(DatasourceConfig config) {
        JdbcDataSource ds = new JdbcDataSource();
        ds.setUrl(config.getUrl() != null ? config.getUrl() : "jdbc:h2:mem:testdb");
        ds.setUser(config.getUsername());
        ds.setPassword(config.getPassword());
        log.info("[CustomFactory] Created H2 DataSource for tenant '{}'", config.getTenantId());
        return ds;
    }

    @Override
    public boolean validate(DatasourceConfig config) {
        log.info("[CustomFactory] Skipping validation for tenant '{}' (H2)", config.getTenantId());
        return true;
    }

    @Override
    public void destroy(DataSource dataSource) {
        log.info("[CustomFactory] H2 DataSource destroyed (no-op for in-memory)");
    }
}
