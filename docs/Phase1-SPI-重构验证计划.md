# Phase 1 SPI 重构完整验证计划

> 2026-07-25 定稿。Caffeine 已移除，仅 Redis 缓存。
> 执行命令前请确保 `mvn clean install -DskipTests` 已运行。

---

## 第一层：编译与单元测试基线（10 分钟）

```bash
mvn clean install -DskipTests          # 全项目编译
mvn test                                # 全项目测试（重点 core 模块 33 个）
```

**验收：** BUILD SUCCESS，33/33 核心测试全绿。

---

## 第二层：Demo1 存量兼容启动验证（20 分钟）

使用现有 `tenant-admin-service`，零业务代码改动。

### 2.1 启动基础设施

```bash
docs/deploy/infra-start.bat
```

### 2.2 启动服务校验 SPI Bean 装配

```bash
mvn -pl tenant-admin-service spring-boot:run
```

**验收日志关键词：**

```
Creating bean 'routingStrategy' -> DefaultTenantRoutingStrategy
Creating bean 'dialectAdapter' -> DefaultDialectAdapter
Creating bean 'dataSourceFactory' -> HikariDataSourceFactory
Creating bean 'datasourceCache' -> RedisDatasourceCache
Creating bean 'syncProvider' -> RabbitMqSyncProvider
```

确认无 Caffeine 相关日志，无 `"Initialized local Caffeine cache"`。

### 2.3 全链路闭环

```bash
# 创建租户 → 数据源创建 → Redis 缓存 → MQ 广播
curl -X POST http://localhost:8081/api/admin/tenants \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer <admin-token>" \
  -d '{"tenantName":"verify-tenant","url":"jdbc:mysql://localhost:3307/tenant_verify","username":"root","password":"root"}'
```

**预期日志：** `RedisDatasourceCache.put` → `HikariDataSourceFactory.create` → `DynamicDataSource.addDataSource` → `RabbitMqSyncProvider.broadcast`

```bash
# 路由到正确租户
curl -X GET http://localhost:8082/api/products \
  -H "Authorization: Bearer <token>" -H "X-Tenant-Id: T003"
```

```bash
# 无租户头 → fallback 默认数据源
curl -X GET http://localhost:8082/api/products -H "Authorization: Bearer <token>"
```

```bash
# 不存在租户 → fallback
curl -X GET http://localhost:8082/api/products \
  -H "Authorization: Bearer <token>" -H "X-Tenant-Id: NONEXISTENT"
```

### 2.4 Redis 降级

```bash
docker stop redis
# 创建租户 → 直读 DB 配置表，业务不中断
docker start redis
```

### 2.5 删除租户

```bash
curl -X DELETE http://localhost:8081/api/admin/tenants/T003 \
  -H "Authorization: Bearer <admin-token>"
```

**预期日志：** `RedisDatasourceCache.evict` → `HikariDataSourceFactory.destroy` → `DynamicDataSource.removeDataSource` → `RabbitMqSyncProvider.broadcast`

### 2.6 指标 + 泄漏检测

```bash
curl http://localhost:8081/actuator/metrics/tenant.datasource.total.count
curl http://localhost:8081/actuator/metrics/tenant.datasource.switch.count
curl http://localhost:8081/actuator/metrics/tenant.datasource.pool.active
```

泄漏检测日志无 `ClassCastException`。

---

## 第三层：SPI 可插拔扩展验证（30 分钟）

新建 `demo-custom-spi` 测试工程，依赖 starter，覆盖 5 个 SPI Bean。

| 接口 | 自定义实现 | 关键验证点 |
|------|-----------|-----------|
| `RoutingStrategy` | 固定 `test001` 强制降级 | 自定义决策日志 |
| `DialectAdapter` | PostgreSQL URL 识别 | `supports(jdbc:postgresql:)` 生效 |
| `DataSourceFactory` | 简易 H2 工厂 | 替代 Hikari，返回 H2 DataSource |
| `DatasourceCache` | ConcurrentHashMap 内存缓存 | 关闭 Redis 后仍可读写 |
| `SyncProvider` | Noop（消息丢弃） | 移除 RabbitMQ 后无报错 |

**通用规则：** 自定义实现加 `@Component`，`@ConditionalOnMissingBean` 自动覆盖默认。

---

## 第四层：集群多实例 MQ 同步（20 分钟）

```bash
# 实例 A (8081)
mvn -pl tenant-admin-service spring-boot:run -Dspring-boot.run.arguments="--server.port=8081"
# 实例 B (8082)
mvn -pl tenant-admin-service spring-boot:run -Dspring-boot.run.arguments="--server.port=8082"
```

- 实例 A 创建租户 → 实例 B 自动创建数据源（`Synced added datasource`）
- 实例 A 删除租户 → 实例 B 自动销毁连接池（`Synced removed datasource`）
- 重复消息去重：`Duplicate sync message ignored`

---

## 第五层：边界异常（15 分钟）

| # | 场景 | 预期 |
|---|------|------|
| 1 | 关闭 Redis | 缓存降级，业务不中断 |
| 2 | 移除 RabbitMQ 依赖 | SyncProvider 不创建，单机正常运行 |
| 3 | 双无（Redis + MQ） | 极简运行，仅路由 + 连接池 |
| 4 | 非法 JDBC URL | `IllegalArgumentException` |
| 5 | 数据库不可达 | `validate()` 返回 false，友好错误 |
| 6 | 空 X-Tenant-Id | fallback 默认数据源 |
| 7 | 并发创建同一租户 | 写锁序列化 |
| 8 | 无 spring.datasource | 启动失败（Spring Boot 自身行为） |

---

## 验收检查清单

```
[ ] 1.  mvn clean install -DskipTests → BUILD SUCCESS
[ ] 2.  mvn test → 33+ 测试全绿
[ ] 3.  启动日志确认 5 个 SPI bean 加载
[ ] 4.  创建租户 → 含 RedisDatasourceCache.put + MQ broadcast
[ ] 5.  X-Tenant-Id 路由正确
[ ] 6.  无 X-Tenant-Id → fallback
[ ] 7.  不存在租户 → fallback + WARN
[ ] 8.  Redis 不可用 → 缓存降级业务不中断
[ ] 9.  删除租户 → destroy + evict + MQ DELETE
[ ]10.  Actuator /metrics 可查
[ ]11.  泄漏检测无 ClassCastException
[ ]12-16. 5 个 SPI 自定义实现全部生效
[ ]17-18. 双实例 ADD/DELETE 同步
[ ]19.  去重消息被忽略
[ ]20-21. 无 Redis / 无 MQ 极简模式正常
[ ]22.  非法 URL 友好错误
[ ]23.  无 Caffeine 日志
[ ]24.  废弃类只有 warning 无 error
```
