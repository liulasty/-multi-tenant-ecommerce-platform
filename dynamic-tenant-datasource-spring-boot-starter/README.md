# Dynamic Tenant Datasource Spring Boot Starter

[![Java 17](https://img.shields.io/badge/Java-17-blue.svg)](https://adoptium.net/)
[![Spring Boot 3.2](https://img.shields.io/badge/Spring%20Boot-3.2.5-brightgreen.svg)](https://spring.io/projects/spring-boot)
[![Maven](https://img.shields.io/badge/Maven-3.8+-orange.svg)](https://maven.apache.org/)
[![Tests](https://img.shields.io/badge/Tests-38%20passing-success.svg)]()

生产级多租户动态数据源 Spring Boot Starter。基于 `AbstractRoutingDataSource` 实现租户感知的连接路由，每个租户独立 HikariCP 连接池，支持多级缓存（Caffeine + Redis）、RabbitMQ 集群同步、Micrometer 监控指标和连接泄漏自动检测。

---

## 功能特性

- **ThreadLocal 租户上下文** — 基于栈的租户 ID 持有器，提供 `runWithTenant` / `callWithTenant` 安全编程模型，支持嵌套租户作用域
- **动态数据源路由** — 继承 `AbstractRoutingDataSource`，运行时解析当前租户 ID 并路由到正确数据源
- **租户级 HikariCP 连接池** — 每个租户独立连接池，支持按租户自定义或继承全局默认配置
- **自动数据库类型识别** — 基于 JDBC URL 自动识别 MySQL、Oracle、H2 驱动
- **多级缓存** — 本地 Caffeine（进程内，高速）+ Redis（分布式，共享）。缓存旁路模式：本地命中即返回，未命中回退到 Redis 并填充本地缓存
- **RabbitMQ 集群同步** — 任意实例新增/修改/删除数据源时，通过 RabbitMQ 广播至所有集群成员，消息幂等处理 + 重复检测
- **Micrometer 监控指标** — 数据源切换计数（成功/失败）、切换耗时直方图（p50/p95/p99 百分位）、各租户连接池指标（活跃/空闲/等待）、数据源总数
- **连接泄漏检测** — 定时任务监控所有租户连接池，活跃连接超过池容量 80% 或线程等待时发出告警
- **完整异常体系** — 类型化异常（租户不存在、连接失败、连接泄漏、同步异常）附带机器可读错误码
- **Spring Boot 自动装配** — `AutoConfiguration.imports` 零代码集成，所有特性通过 `@ConditionalOnProperty`、`@ConditionalOnClass`、`@ConditionalOnBean`、`@ConditionalOnMissingBean` 条件装配
- **租户 ID 校验** — 内置校验器，格式：`^[a-zA-Z0-9_-]{1,64}$`

---

## 技术栈

| 组件 | 技术 |
|------|------|
| 框架 | Spring Boot 3.2.5, Spring Data JDBC |
| 语言 | Java 17 |
| 构建工具 | Maven 3.8+ |
| 连接池 | HikariCP |
| 本地缓存 | Caffeine 3.1.8 |
| 分布式缓存 | Spring Data Redis |
| 集群同步 | Spring AMQP / RabbitMQ |
| 监控 | Micrometer 1.12.5 + Prometheus |
| 数据库支持 | MySQL, Oracle, H2（可通过 `DatabaseType` 扩展） |
| ORM 兼容 | MyBatis-Plus 3.5.7, Spring Data JPA, JDBC |
| 测试 | JUnit 5.10.2, Mockito 5.11.0, H2 内存数据库 |

---

## 快速开始

### 1. 添加依赖

```xml
<dependency>
    <groupId>com.tenant.dynamic</groupId>
    <artifactId>dynamic-tenant-datasource-autoconfigure</artifactId>
    <version>1.0.0-SNAPSHOT</version>
</dependency>
```

### 2. 配置 application.yml

```yaml
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/default_db
    username: root
    password: root
  data:
    redis:
      host: localhost
      port: 6379
  rabbitmq:
    host: localhost
    port: 5672
    username: guest
    password: guest

tenant:
  datasource:
    enabled: true
    pool:
      max-pool-size: 10
      leak-detection-threshold-ms: 5000
    cache:
      local-enable: true
      redis-expire: 3600
    sync:
      mq-enable: true
```

### 3. 使用租户上下文

```java
// 方式一：手动管理（注意 finally 中清理）
TenantContext.setTenantId("tenant-123");
try {
    List<User> users = userService.list();
} finally {
    TenantContext.clear();
}

// 方式二：安全包装器（推荐）
TenantContext.runWithTenant("tenant-123", () -> {
    List<User> users = userService.list();
});
```

### 4. 运行时添加租户数据源

```java
@Autowired
private DynamicDataSource dynamicDataSource;

public void registerTenant(String tenantId, String url, String username, String password) {
    DatasourceConfig config = new DatasourceConfig(tenantId, url, username, password);
    config.setMaxPoolSize(5);
    dynamicDataSource.addDataSource(tenantId, config);
}
```

### 5. 完整过滤器示例

```java
@Component
public class TenantFilter implements Filter {
    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        String tenantId = extractFromRequest(request);
        TenantContext.runWithTenant(tenantId, () -> {
            try {
                chain.doFilter(request, response);
            } catch (IOException | ServletException e) {
                throw new RuntimeException(e);
            }
        });
    }

    private String extractFromRequest(ServletRequest request) {
        HttpServletRequest httpReq = (HttpServletRequest) request;
        String tenantId = httpReq.getHeader("X-Tenant-Id");
        return tenantId != null ? tenantId : "default";
    }
}
```

---

## 配置参考

### 主开关

| 属性 | 类型 | 默认值 | 说明 |
|------|------|--------|------|
| `tenant.datasource.enabled` | `Boolean` | `true` | 启用多租户动态数据源。设为 false 则使用默认单数据源 |

### 连接池设置（`tenant.datasource.pool.*`）

| 属性 | 类型 | 默认值 | 说明 |
|------|------|--------|------|
| `pool.max-pool-size` | `Integer` | `10` | 每个租户 HikariCP 最大连接数 |
| `pool.min-idle` | `Integer` | `2` | 最小空闲连接数 |
| `pool.connection-timeout-ms` | `Long` | `30000` | 获取连接超时时间（毫秒） |
| `pool.idle-timeout-ms` | `Long` | `600000` | 连接最大空闲时间（毫秒） |
| `pool.max-lifetime-ms` | `Long` | `1800000` | 连接最大存活时间（毫秒） |
| `pool.leak-detection-threshold-ms` | `Long` | `5000` | 连接泄漏检测阈值（毫秒） |
| `pool.validation-query` | `String` | `SELECT 1` | 连接校验 SQL |
| `pool.auto-commit` | `Boolean` | `true` | 默认自动提交 |

### 缓存设置（`tenant.datasource.cache.*`）

| 属性 | 类型 | 默认值 | 说明 |
|------|------|--------|------|
| `cache.local-enable` | `Boolean` | `true` | 启用 Caffeine 本地缓存（L1） |
| `cache.local-max-size` | `Integer` | `1000` | 本地缓存最大条目数 |
| `cache.local-expire-minutes` | `Integer` | `30` | 本地缓存写入后过期时间（分钟） |
| `cache.redis-expire-seconds` | `Long` | `3600` | Redis 缓存 TTL（秒） |

### 集群同步设置（`tenant.datasource.sync.*`）

| 属性 | 类型 | 默认值 | 说明 |
|------|------|--------|------|
| `sync.mq-enable` | `Boolean` | `true` | 启用 RabbitMQ 集群同步 |
| `sync.exchange-name` | `String` | `tenant.ds.sync.exchange` | RabbitMQ Direct 交换机名称 |
| `sync.routing-key` | `String` | `tenant.ds.sync.routing` | 绑定路由键 |
| `sync.queue-name` | `String` | `tenant.ds.sync.queue` | 持久队列名称 |

### 按租户覆盖（通过 `DatasourceConfig` 设置）

调用 `dynamicDataSource.addDataSource(tenantId, config)` 时，以下字段可覆盖全局默认值：

| 字段 | 类型 | 说明 |
|------|------|------|
| `maxPoolSize` | `Integer` | 覆盖 `pool.max-pool-size` |
| `connectionTimeoutMs` | `Long` | 覆盖 `pool.connection-timeout-ms` |
| `leakDetectionThresholdMs` | `Long` | 覆盖 `pool.leak-detection-threshold-ms` |
| `autoCommit` | `Boolean` | 覆盖 `pool.auto-commit` |

---

## 集群部署指南

### RabbitMQ 拓扑

自动装配声明以下拓扑：

- **交换机：** `tenant.ds.sync.exchange`（Direct，持久化）
- **队列：** `tenant.ds.sync.queue`（持久化）
- **绑定：** `tenant.ds.sync.routing` 绑定队列到交换机

### 工作原理

1. 实例 A 调用 `dynamicDataSource.addDataSource("tenant-1", config)`
2. 本地 `DataSourceSyncProducer` 发布 `DataSourceSyncMsg`（含 Operation.ADD、完整 DatasourceConfig、UUID messageId、时间戳）到交换机
3. RabbitMQ 将消息广播到集群中所有绑定队列
4. 每个实例的 `DataSourceSyncConsumer`（`@RabbitListener` 注解）接收消息，通过内存中已处理消息 ID 集合去重，然后调用 `dynamicDataSource.addDataSource()` 和 `cacheManager.put()` 应用变更

### 消息格式

```json
{
  "messageId": "a1b2c3d4-e5f6-7890-abcd-ef1234567890",
  "operation": "ADD",
  "tenantId": "tenant-1",
  "datasourceConfig": {
    "tenantId": "tenant-1",
    "url": "jdbc:mysql://...",
    "username": "app_user",
    "password": "encrypted_password",
    "driverClassName": "com.mysql.cj.jdbc.Driver",
    "maxPoolSize": 10
  },
  "timestamp": "2026-07-13T10:30:00Z",
  "sourceInstance": null
}
```

### 操作广播

| 操作 | 生产端行为 | 消费端行为 |
|------|-----------|-----------|
| `ADD` | 本地添加数据源，发布到 RabbitMQ | 创建 HikariCP 连接池，缓存配置到 Caffeine + Redis |
| `UPDATE` | 移除旧连接池，创建新连接池，发布到 RabbitMQ | 同 ADD 消费端行为 |
| `DELETE` | 移除连接池和缓存，发布到 RabbitMQ | 移除连接池，清除 Caffeine 和 Redis 缓存 |

### 去重与幂等

消费者维护 `ConcurrentHashMap.newKeySet()` 存储已处理消息 ID，用于去重（如队列重新投递或同一实例绑定多个队列）。消息 ID 在生产端以 UUID 方式生成。

### 自定义交换机/队列

在 `application.yml` 中覆盖默认值：

```yaml
tenant:
  datasource:
    sync:
      exchange-name: my-custom-exchange
      routing-key: my.custom.routing
      queue-name: my-custom-queue
```

如需完全禁用同步：

```yaml
tenant:
  datasource:
    sync:
      mq-enable: false
```

---

## 监控

### 暴露的 Micrometer 指标

当 `io.micrometer.core.instrument.MeterRegistry` 在 classpath 上时（例如通过 `micrometer-core` 或 `micrometer-registry-prometheus`），自动注册以下指标：

| 指标名称 | 类型 | Tags | 说明 |
|---------|------|------|------|
| `tenant.datasource.total.count` | Gauge | `type=total` | 已注册租户数据源总数 |
| `tenant.datasource.switch.count` | Gauge | `type=switch` | 数据源切换累计成功次数 |
| `tenant.datasource.switch.failure.count` | Gauge | `type=failure` | 数据源切换累计失败次数 |
| `tenant.datasource.switch.duration` | Timer | `tenant=<id>` | 切换耗时直方图（p50/p95/p99） |
| `tenant.datasource.pool.active` | Gauge | `tenant=<id>`, `state=active` | 租户连接池活跃连接数 |
| `tenant.datasource.pool.idle` | Gauge | `tenant=<id>`, `state=idle` | 租户连接池空闲连接数 |
| `tenant.datasource.pool.waiting` | Gauge | `tenant=<id>`, `state=waiting` | 等待租户连接池的线程数 |

### 连接泄漏检测

`ConnectionLeakDetector` 按固定间隔运行（默认等于 `leak-detection-threshold-ms`，通常 5000ms）。遍历所有租户连接池，在以下情况记录警告日志：

- 活跃连接数超过连接池 `maximumPoolSize` 的 80%
- 有线程在等待连接（`threadsAwaiting > 0`）

### Prometheus 集成示例

添加依赖：

```xml
<dependency>
    <groupId>io.micrometer</groupId>
    <artifactId>micrometer-registry-prometheus</artifactId>
</dependency>
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-actuator</artifactId>
</dependency>
```

配置暴露端点：

```yaml
management:
  endpoints:
    web:
      exposure:
        include: prometheus
```

访问 `GET /actuator/prometheus` 查看指标。

---

## 项目结构

```
dynamic-tenant-datasource-spring-boot-starter/
|-- pom.xml                                              （父 POM，依赖管理，构建插件）
|-- dynamic-tenant-datasource-core/                      （核心库 — 无需 Spring Boot 依赖）
|   |-- pom.xml
|   |-- src/main/java/com/tenant/dynamic/ds/
|   |   |-- auto/
|   |   |   |-- condition/
|   |   |   |   |-- ConditionalOnTenantDatasource.java   （@ConditionalOnProperty 注解）
|   |   |   |-- properties/
|   |   |       |-- TenantDatasourceProperties.java       （根 @ConfigurationProperties）
|   |   |       |-- DatasourcePoolProperties.java         （HikariCP 连接池设置）
|   |   |       |-- CacheProperties.java                 （Caffeine + Redis 缓存设置）
|   |   |       |-- SyncProperties.java                  （RabbitMQ 同步设置）
|   |   |-- cache/
|   |   |   |-- DatasourceCacheManager.java              （编排器：L1 Caffeine + L2 Redis）
|   |   |   |-- caffeine/
|   |   |   |   |-- LocalCacheManager.java               （Caffeine 缓存封装含统计）
|   |   |   |-- redis/
|   |   |       |-- RedisCacheManager.java               （Redis 模板封装含 TTL）
|   |   |-- core/
|   |   |   |-- context/
|   |   |   |   |-- TenantContext.java                   （ThreadLocal<Deque<String>> 栈）
|   |   |   |-- pool/
|   |   |   |   |-- DataSourceFactory.java               （HikariCP 数据源创建 + 校验）
|   |   |   |-- router/
|   |   |       |-- DynamicDataSource.java               （AbstractRoutingDataSource + 读写锁）
|   |   |-- exception/
|   |   |   |-- TenantException.java                     （带错误码的基础运行时异常）
|   |   |   |-- TenantExceptionCode.java                 （错误码枚举 T-001, DS-001 等）
|   |   |   |-- TenantNotFoundException.java
|   |   |   |-- DataSourceConnectException.java
|   |   |   |-- ConnectionLeakException.java
|   |   |   |-- SyncException.java
|   |   |-- monitor/
|   |   |   |-- leak/
|   |   |   |   |-- ConnectionLeakDetector.java          （@Scheduled 连接池健康检查）
|   |   |   |-- metric/
|   |   |       |-- DatasourceMetricsCollector.java      （Micrometer gauge/timer 注册）
|   |   |-- sync/
|   |   |   |-- model/
|   |   |   |   |-- DataSourceSyncMsg.java               （可序列化的同步消息）
|   |   |   |-- rabbit/
|   |   |       |-- DataSourceSyncProducer.java          （RabbitTemplate 发布者）
|   |   |       |-- DataSourceSyncConsumer.java          （@RabbitListener 含去重）
|   |   |-- util/
|   |       |-- DatabaseType.java                        （基于 URL 的驱动解析枚举）
|   |       |-- DatasourceConfig.java                    （租户数据源元数据 POJO）
|   |       |-- TenantIdValidator.java                   （基于正则的租户 ID 校验）
|   |       |-- ConfigCopier.java                        （合并工具，支持覆盖语义）
|   |-- src/test/java/com/tenant/dynamic/ds/
|       |-- cache/DatasourceCacheManagerTest.java
|       |-- core/context/TenantContextTest.java
|       |-- core/pool/DataSourceFactoryTest.java
|       |-- core/router/DynamicDataSourceTest.java
|       |-- exception/TenantIdValidatorTest.java
|       |-- sync/DataSourceSyncMsgTest.java
|       |-- test/FullIntegrationTest.java               （端到端生命周期 + 并发 + 回退）
|
|-- dynamic-tenant-datasource-autoconfigure/             （Spring Boot 自动装配模块）
    |-- pom.xml
    |-- src/main/java/com/tenant/dynamic/ds/auto/config/
    |   |-- TenantDataSourceAutoConfiguration.java       （主 @Configuration，创建所有核心 Bean）
    |   |-- TenantCacheAutoConfiguration.java            （条件装配缓存 Bean 定义）
    |   |-- TenantRabbitAutoConfiguration.java           （条件装配 RabbitMQ 交换机/队列/生产者/消费者）
    |-- src/main/resources/META-INF/
    |   |-- spring/
    |   |   |-- org.springframework.boot.autoconfigure.AutoConfiguration.imports
    |   |-- additional-spring-configuration-metadata.json  （IDE 属性文档）
    |-- src/test/java/com/tenant/dynamic/ds/auto/config/
        |-- TestApplication.java                          （@SpringBootApplication 测试入口）
        |-- TenantDataSourceAutoConfigurationTest.java     （@SpringBootTest 上下文验证）
```

---

## 构建

### 前置要求

- **Java 17** 或更高版本
- **Maven 3.8+**
- **Redis**（可选，Redis 缓存功能需要）
- **RabbitMQ**（可选，集群同步功能需要）

### 命令

```shell
# 完整构建（编译、测试、打包）
mvn clean install

# 仅运行测试
mvn test

# 跳过测试快速构建
mvn clean install -DskipTests

# 构建指定模块
mvn clean install -pl dynamic-tenant-datasource-core
mvn clean install -pl dynamic-tenant-datasource-autoconfigure
```

执行 `mvn clean install` 后，制品将安装到本地 Maven 仓库：

```
com/tenant/dynamic/dynamic-tenant-datasource-spring-boot-starter/1.0.0-SNAPSHOT/
com/tenant/dynamic/dynamic-tenant-datasource-core/1.0.0-SNAPSHOT/
com/tenant/dynamic/dynamic-tenant-datasource-autoconfigure/1.0.0-SNAPSHOT/
```

### 测试套件

项目包含 **38 个通过测试**（core 33 + autoconfigure 5）：

| 测试类 | 测试内容 |
|--------|---------|
| `TenantContextTest` | ThreadLocal 栈 push/pop/peek，嵌套作用域，`runWithTenant`/`callWithTenant`，线程隔离 |
| `DataSourceFactoryTest` | HikariCP 连接池创建（默认/覆盖），连接校验，无效 URL 处理 |
| `DynamicDataSourceTest` | 租户路由，默认回退，增/删/查生命周期，并发访问，线程隔离 |
| `DatasourceCacheManagerTest` | 仅本地模式，L1+L2 级联，get/put/evict 操作，缓存未命中行为 |
| `DataSourceSyncMsgTest` | JSON 序列化/反序列化，操作字段正确性 |
| `TenantIdValidatorTest` | 合法/非法租户 ID，边界情况（null、空、特殊字符、长度限制） |
| `FullIntegrationTest` | 端到端生命周期（添加租户→写数据→读数据→移除租户），并发多租户访问，默认回退 |
| `TenantDataSourceAutoConfigurationTest` | Spring 上下文加载，Bean 创建，属性绑定 |
| `TenantDataSourceDisabledTest` | `tenant.datasource.enabled=false` 时降级为默认单数据源 |

---

## 异常参考

| 异常类 | 错误码 | 触发条件 |
|--------|--------|---------|
| `TenantNotFoundException` | `TENANT_001` | 请求的租户 ID 没有已注册的数据源 |
| `DataSourceConnectException` | `DS_001` | 无法建立到租户数据库的 JDBC 连接 |
| `ConnectionLeakException` | `DS_003` | 定时泄漏检测发现连接池异常状态 |
| `SyncException` | `SYNC_001` | RabbitMQ 消息发布失败 |

所有异常继承 `TenantException`（`RuntimeException`），除格式化消息外还携带机器可读的 `code` 字符串。

---

## 要求

- **Java 17+**
- **Spring Boot 3.2.x**
- **Redis**（可选，分布式缓存需要）
- **RabbitMQ**（可选，集群同步需要）
- **数据库驱动**（MySQL、Oracle 或 H2；其他可通过扩展 `DatabaseType` 添加）
- **Micrometer**（可选，指标收集需要；自动检测）
- **MyBatis-Plus / Spring Data JPA / JDBC** — 兼容任何基于 JDBC 的数据访问层
