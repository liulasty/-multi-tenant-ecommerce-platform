package com.tenant.ecommerce.common.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;

import javax.sql.DataSource;

/**
 * Provides a {@link PlatformTransactionManager} bean for services that use
 * {@code @EnableTransactionManagement} together with the dynamic datasource starter.
 * <p>
 * The {@link DataSourceTransactionManager} wraps the {@link DataSource} exposed by
 * the {@code DynamicDataSource} (or the auto-configured HikariCP pool) and enables
 * {@code @Transactional} support.
 * <p>
 * This configuration is conditional on {@link DataSource} being on the classpath
 * (JDBC environment) and only activates when no other {@link PlatformTransactionManager}
 * has been explicitly defined.
 */
@Configuration
@ConditionalOnClass(DataSource.class)
public class TransactionConfig {

    @Bean
    @ConditionalOnMissingBean(PlatformTransactionManager.class)
    public PlatformTransactionManager transactionManager(DataSource dataSource) {
        return new DataSourceTransactionManager(dataSource);
    }
}
