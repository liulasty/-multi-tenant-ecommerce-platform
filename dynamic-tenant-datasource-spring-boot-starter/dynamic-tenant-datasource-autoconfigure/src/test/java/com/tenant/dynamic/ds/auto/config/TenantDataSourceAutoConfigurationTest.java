package com.tenant.dynamic.ds.auto.config;

import com.tenant.dynamic.ds.core.router.DynamicDataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import javax.sql.DataSource;

import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest(
    properties = {
        "tenant.datasource.enabled=true",
        "tenant.datasource.pool.max-pool-size=5",
        "tenant.datasource.cache.local-enable=true",
        "tenant.datasource.sync.mq-enable=false",
        "spring.datasource.url=jdbc:h2:mem:autotest;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver"
    }
)
class TenantDataSourceAutoConfigurationTest {

    @Autowired
    private DynamicDataSource dynamicDataSource;

    @TestConfiguration
    static class TestConfig {
        @Bean
        @Primary
        public DataSource dataSource() {
            DriverManagerDataSource ds = new DriverManagerDataSource();
            ds.setUrl("jdbc:h2:mem:autotest;DB_CLOSE_DELAY=-1");
            ds.setUsername("sa");
            ds.setPassword("");
            ds.setDriverClassName("org.h2.Driver");
            return ds;
        }
    }

    @Test
    void contextLoads() {
        assertNotNull(dynamicDataSource);
    }
}
