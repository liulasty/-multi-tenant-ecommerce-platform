package com.tenant.ecommerce.admin.integration.config;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;

/**
 * 集成测试配置类。
 *
 * <p>提供测试所需的辅助 Bean，如用于直接 SQL 验证的 JdbcTemplate。</p>
 */
@TestConfiguration
public class IntegrationTestConfig {

    /**
     * 平台库的 JdbcTemplate，用于验证平台数据（tenant_info 表等）。
     */
    @Bean
    public JdbcTemplate platformJdbcTemplate(DataSource dataSource) {
        return new JdbcTemplate(dataSource);
    }
}
