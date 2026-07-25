package com.tenant.demo.custom.spi;

import com.tenant.dynamic.ds.spi.DialectAdapter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 自定义 DialectAdapter：识别 PostgreSQL JDBC URL。
 */
@Slf4j
@Component
public class PostgresDialectAdapter implements DialectAdapter {

    @Override
    public boolean supports(String url) {
        boolean supported = url != null && url.startsWith("jdbc:postgresql:");
        if (supported) {
            log.info("[CustomDialect] PostgreSQL URL detected: {}", url);
        }
        return supported;
    }

    @Override
    public String getDatabaseType() {
        return "POSTGRESQL";
    }

    @Override
    public String getDriverClassName() {
        return "org.postgresql.Driver";
    }

    @Override
    public String getValidationQuery() {
        return "SELECT 1";
    }
}
