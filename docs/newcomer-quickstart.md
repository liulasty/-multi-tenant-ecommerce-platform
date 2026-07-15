# 新人 5 分钟上手清单

> 适用: 所有新加入项目的开发人员。读完这份清单，你就能在项目中高效协作。

---

## 第 1 分钟: 理解架构

```
Client → API Gateway (8080) → 微服务 (8081-8085)
                                  ↓
                          DynamicDataSource (X-Tenant-Id → 对应数据库)
                                  ↓
                    ┌────────────────┴────────────────┐
              Platform DB (tenant_platform)    租户 DB (tenant_{id} × N)
```

**关键概念:**
- 每个租户一个物理数据库，`X-Tenant-Id` Header 决定路由到哪个库
- 异步任务/MQ 消费者不会自动继承 `TenantContext`，必须**显式传递** tenantId

---

## 第 2 分钟: 本地启动

```bash
# 1. 启动基础设施
cd docs/deploy && docker compose up -d mysql redis rabbitmq

# 2. 初始化平台库
mysql -h localhost -u root -proot < docs/database/platform-schema.sql

# 3. 编译
mvn clean install -DskipTests

# 4. 启动服务（6 个终端）
mvn -pl api-gateway spring-boot:run
mvn -pl tenant-admin-service spring-boot:run
# ... product-service, cart-service, order-service, user-service
```

---

## 第 3 分钟: 开发规范

### 禁止做的事
| 禁止 | 原因 | 正确做法 |
|------|------|----------|
| 密码/密钥硬编码在 YAML | 安全漏洞 | `${DB_PASSWORD}` 环境变量引用 |
| 空 catch 块 | 问题无法追踪 | 至少 log.error("...", e) |
| 异步任务依赖 ThreadLocal | 上下文丢失 | 消息体携带 tenantId，消费者显式设置 |
| Redis Key 手动拼接 | 租户隔离失效 | `TenantKeyHelper.buildRedisKey()` |

### 合并门禁 (P0 阻断)
> 以下情况**阻塞合并**: CI 密钥扫描失败、核心集成测试失败、安全基线未通过

---

## 第 4 分钟: 代码在哪里

| 模块 | 路径 | 端口 |
|------|------|------|
| 数据源 Starter | `dynamic-tenant-datasource-*-*/` | — |
| 公共模块 | `dynamic-tenant-common/` | — |
| API 网关 | `api-gateway/` | 8080 |
| 租户管理 | `tenant-admin-service/` | 8081 |
| 商品服务 | `product-service/` | 8082 |
| 购物车 | `cart-service/` | 8083 |
| 订单服务 | `order-service/` | 8084 |
| 用户服务 | `user-service/` | 8085 |
| 管理后台 | `frontend/admin-ui/` | 5173 |
| 商户后台 | `frontend/merchant-ui/` | 5174 |

### 关键配置文件

| 文件 | 用途 |
|------|------|
| `docs/development-workflow-specification.md` | 完整开发流程规范 |
| `docs/api-contracts/openapi-core.yaml` | 核心 API 接口契约 |
| `tools/ci-checks/README.md` | CI 工具接入指南 |
| `CLAUDE.md` | Claude Code 编码规范 |

---

## 第 5 分钟: 遇到问题找哪里

| 问题 | 入口 |
|------|------|
| 接口参数不匹配 | 查 OpenAPI 契约 → `docs/api-contracts/openapi-core.yaml` |
| 配置项含义 | 查配置指南 → `docs/deploy/configuration-guide.md` |
| 启动报错 | 查启动指南 → `docs/deploy/startup-guide.md` [Troubleshooting] |
| 部署问题 | 查 Docker Compose → `docs/deploy/docker-compose.yml` |
| 集成测试失败 | 运行 `mvn test -Dgroups=P0-Blocker` 确认核心链路 |
| 代码审查 | 对照 CR Checklist → `docs/cr-checklist-10.md` |

---

## 附录: 关键端口速查

```
网关    8080  租户管理  8081  商品服务  8082
购物车  8083  订单服务  8084  用户服务  8085
Admin UI  5173  Merchant UI  5174
MySQL 3306  Redis 6379  RabbitMQ 5672(AMQP) 15672(Mgmt)
```

> **最后一句话:** 不确定的事先查文档，不要口头约定。文档在 `docs/` 目录下。
