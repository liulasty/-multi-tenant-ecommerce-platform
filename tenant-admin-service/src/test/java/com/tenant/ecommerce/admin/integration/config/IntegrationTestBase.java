package com.tenant.ecommerce.admin.integration.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * 集成测试基类。
 *
 * <p>所有集成测试继承此类，统一管理外部服务依赖和配置。</p>
 *
 * <h3>运行方式</h3>
 * <ul>
 *   <li><b>本地运行</b>: 启动 Docker (MySQL/Redis/RabbitMQ) 后直接运行测试</li>
 *   <li><b>CI 运行</b>: 通过 Testcontainers 自动启动容器（需添加 testcontainers 依赖）</li>
 *   <li><b>H2 回退</b>: 使用 H2 内存数据库运行逻辑验证（不覆盖建库等 MySQL 特定功能）</li>
 * </ul>
 *
 * <h3>Testcontainers 接入（推荐）</h3>
 * 在 pom.xml 中添加:
 * <pre>{@code
 * <dependency>
 *     <groupId>org.testcontainers</groupId>
 *     <artifactId>testcontainers</artifactId>
 *     <version>1.20.1</version>
 *     <scope>test</scope>
 * </dependency>
 * <dependency>
 *     <groupId>org.testcontainers</groupId>
 *     <artifactId>mysql</artifactId>
 *     <version>1.20.1</version>
 *     <scope>test</scope>
 * </dependency>
 * <dependency>
 *     <groupId>org.testcontainers</groupId>
 *     <artifactId>rabbitmq</artifactId>
 *     <version>1.20.1</version>
 *     <scope>test</scope>
 * </dependency>
 * <dependency>
 *     <groupId>org.testcontainers</groupId>
 *     <artifactId>junit-jupiter</artifactId>
 *     <version>1.20.1</version>
 *     <scope>test</scope>
 * </dependency>
 * }</pre>
 *
 * <p>然后在 CI 中通过 {@code -Dspring.profiles.active=testcontainers} 激活容器模式。</p>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("integration-test")
@Import(IntegrationTestConfig.class)
public abstract class IntegrationTestBase {

    protected static final Logger log = LoggerFactory.getLogger(IntegrationTestBase.class);

    /**
     * 动态属性注入点。
     * 子类可覆盖此方法设置 Testcontainers 的连接参数。
     */
    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        // 子类通过覆盖注入 Testcontainers 动态端口
        // registry.add("spring.datasource.url", mysqlContainer::getJdbcUrl);
        // registry.add("spring.datasource.username", mysqlContainer::getUsername);
        // registry.add("spring.datasource.password", mysqlContainer::getPassword);
    }
}
