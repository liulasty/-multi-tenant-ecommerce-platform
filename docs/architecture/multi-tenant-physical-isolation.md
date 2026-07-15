# 多租户物理隔离架构方案与实施路线

> 最后更新：2026-07-15

---

## 一、架构决策：方案A — SaaS 托管模式（当前项目采用）

### 决策背景

| 维度 | 说明 |
|------|------|
| 项目定位 | 面向中小商户的 SaaS 电商平台 |
| 目标用户 | 普通商户，无数据库运维能力 |
| 演示目标 | 开箱即用，浏览器完成全流程操作 |
| 安全要求 | 租户间物理库隔离，平台统一管控凭证 |

### 两种方案对比

| 维度 | 方案A：SaaS 托管（采用） | 方案B：租户自托管（不适用） |
|------|------------------------|--------------------------|
| 数据库归属 | 平台统一运维的 MySQL 集群 | 租户自持 MySQL 实例 |
| 租户创建 | 自动建库 + 初始化表结构 | 租户填写 IP/端口/库名/密码 |
| 使用门槛 | 租户只填业务信息即可开通 | 租户需懂数据库配置 |
| 安全风险 | 凭证平台内部管控 | 租户向平台提交数据库凭证 |
| 适用场景 | 标准 SaaS，商户无运维能力 | 大客户私有化接入 |
| **本项目适用** | **✅ 当前 MVP 目标完全匹配** | ❌ 不符合开箱即用定位 |

### 结论

**当前项目全程按方案A实施。租户创建表单只有业务信息（租户名称 / 联系人 / 电话），不出现任何数据库相关字段。** `tenant_datasource_config` 表是平台内部存储层，数据由程序自动生成，不对外暴露。

---

## 二、创建租户完整生命周期（方案A）

```
平台管理员 → 登录 admin-ui → 填写租户信息 → 提交
                                                      │
                                                      ▼
                                           ┌─────────────────────┐
                                           │  ① 校验请求头       │
                                           │  X-Tenant-Id =      │
                                           │  tenant_platform    │
                                           └─────────┬───────────┘
                                                     ▼
                                           ┌─────────────────────┐
                                           │  ② 自动生成         │
                                           │  tenantId = T{seq}  │
                                           └─────────┬───────────┘
                                                     ▼
                                           ┌─────────────────────┐
                                           │  ③ 插入             │
                                           │  tenant_info 记录   │
                                           │  (平台库)           │
                                           └─────────┬───────────┘
                                                     ▼
                                           ┌─────────────────────┐
                                           │  ④ CREATE DATABASE  │
                                           │  `tenant_Txxx`      │
                                           │  (DDL, 独立连接)    │
                                           └─────────┬───────────┘
                                                     ▼
                                           ┌─────────────────────┐
                                           │  ⑤ 执行租户模板     │
                                           │  建表脚本           │
                                           │  (7张业务表)        │
                                           └─────────┬───────────┘
                                                     ▼
                                           ┌─────────────────────┐
                                           │  ⑥ 写入             │
                                           │  tenant_datasource  │
                                           │  _config            │
                                           │  (平台全局配置读取) │
                                           └─────────┬───────────┘
                                                     ▼
                                           ┌─────────────────────┐
                                           │  ⑦ MQ 广播          │
                                           │  DataSourceSyncMsg  │
                                           │  → 所有微服务       │
                                           └─────────┬───────────┘
                                                     ▼
                                           ┌─────────────────────┐
                                           │  ⑧ Redis 缓存       │
                                           │  租户启用状态       │
                                           └─────────┬───────────┘
                                                     ▼
                                           ┌─────────────────────┐
                                           │  ⑨ 返回             │
                                           │  {tenantId,         │
                                           │   tenantName,       │
                                           │   status}           │
                                           └─────────────────────┘
```

---

## 三、当前项目完成度总览（MVP 阶段）

### 已完成 — 架构底座

| 模块 | 状态 | 说明 |
|------|------|------|
| 动态数据源 Starter | ✅ | TenantContext + DynamicDataSource + 多级缓存 + MQ 同步 |
| 条件装配 | ✅ | `@ConditionalOnTenantDatasource` 控制开关 |
| 连接池监控 | ✅ | 泄漏检测 + Micrometer 指标 |
| 配置属性绑定 | ✅ | 19 个配置项，支持 kebab-case |

### 已完成 — 6 个微服务

| 服务 | 状态 | 关键能力 |
|------|------|----------|
| API Gateway | ✅ | JWT 鉴权 / CORS / XSS / 限流 / 路由 |
| Tenant Admin | ✅ | 租户 CRUD / 自动建库 / MQ 同步 / 数据源配置 |
| User Service | ✅ | 注册 / JWT 登录 / BCrypt / 登录限流 |
| Product Service | ✅ | 商品 CRUD / 分类 / 库存 / Redis 缓存 / ES 降级 |
| Cart Service | ✅ | Redis Hash 购物车 / 30d TTL / DB 同步 |
| Order Service | ✅ | 订单状态机 / 分布式锁 / RabbitMQ 延迟取消 |

### 已完成 — 7 项 P0 修复

| P0 | 内容 | 文件 |
|----|------|------|
| P0-1 | 网关安全（CORS / XSS / 安全头 / JWT 环境变量） | api-gateway |
| P0-2 | `getCurrentUserId()` 从 X-User-Id 获取 | order/cart service |
| P0-3 | @Async 租户上下文透传 | common/AsyncConfig |
| P0-4 | RabbitMQ 可靠性（publisher-confirm + returns） | order-service |
| P0-5 | Dockerfile ×6 / 启动脚本 / seed.sql | 项目根目录 |
| P0-6 | 业务服务测试 37 个 | order/product/cart |
| P1-1 | 创建租户全生命周期（自动建库 + schema + MQ） | tenant-admin |

### 已完成 — 交付物料

| 物料 | 路径 |
|------|------|
| Docker Compose | `docs/deploy/docker-compose.yml` |
| Dockerfile ×6 | `api-gateway/Dockerfile`, `*/Dockerfile` |
| 启动脚本 (Windows) | `start-all.bat` |
| 启动脚本 (Linux/Mac) | `start-all.sh` |
| 种子数据 | `docs/database/seed.sql` |
| 平台库 Schema | `docs/database/platform-schema.sql` |
| 租户模板 Schema | `docs/database/tenant-template-schema.sql` |
| API 文档 ×5 | `docs/deploy/api-*.md` |
| 启动指南 | `docs/deploy/startup-guide.md` |
| 配置指南 | `docs/deploy/configuration-guide.md` |

---

## 四、MVP 阶段剩余任务

### 🔴 P0/P1 — 必须完成（阻碍演示）

| # | 任务 | 模块 | 说明 |
|---|------|------|------|
| 1 | ~~P0-1 网关安全~~ | ✅ 已完成 | |
| 2 | ~~P0-2 UserId 修复~~ | ✅ 已完成 | |
| 3 | ~~P0-3 @Async 透传~~ | ✅ 已完成 | |
| 4 | ~~P0-4 MQ 可靠性~~ | ✅ 已完成 | |
| 5 | ~~P0-5 交付物料~~ | ✅ 已完成 | |
| 6 | ~~P0-6 业务测试~~ | ✅ 已完成 | |
| 7 | ~~P1-1 创建租户生命周期~~ | ✅ 已完成 | |
| 8 | **租户创建后自动在新建库插入初始商户管理员账号** | tenant-admin | 新建库只有空表结构，无管理员账号，无法登录 merchant-ui |
| 9 | **Gateway 路由 `/api/admin/**` 白名单不校验 JWT，需确认安全性** | gateway | 当前平台管理接口无 JWT 校验，存在安全隐患 |

### 🟡 P2 — MVP 阶段建议完成

| # | 任务 | 模块 | 说明 |
|---|------|------|------|
| 10 | 前端 admin-ui 与后端接口对齐完整验证 | admin-ui | 测通所有页面：租户列表/创建/编辑、数据源、功能开关、监控 |
| 11 | 前端 merchant-ui 与后端接口对齐验证 | merchant-ui | 测通：商品 CRUD、分类、库存、订单、用户管理 |
| 12 | merchant-ui 登录流程验证（租户隔离） | user-service | 使用新创建租户的 tenantId 登录，确认数据隔离 |
| 13 | 订单完整链路联调 | order + product + cart | 创建商品 → 加入购物车 → 下单 → 支付 → 取消 |
| 14 | 一键启动脚本完善 | 根目录 | 确保首次运行全流程无报错 |
| 15 | 全量 API 自动化测试 | 各服务 | 补充集成测试覆盖核心业务链路 |

### 🟢 中长期优化（MVP 后可做）

| # | 任务 | 优先级 | 说明 |
|---|------|--------|------|
| 16 | 创建租户时自动创建初始商户管理员账号 | 🟢 P3 | 新建库插入 admin 用户，避免手动建账号 |
| 17 | 租户自定义数据源（方案B） | 🟢 P3 | 编辑页面增加「高级：自定义数据源」面板 |
| 18 | HTTPS 支持 | 🟢 P3 | 网关层 TLS termination |
| 19 | CI/CD 流水线（GitHub Actions） | 🟢 P3 | 自动构建 + 测试 + 部署 |
| 20 | 租户资源配额限制 | 🟢 P3 | 用户数、存储空间、API 调用频次 |

---

## 五、关键数据流图

### 请求链路

```
Browser → localhost:5173/5174 (Vite)
         ↓ proxy /api/*
API Gateway (8080)
  ├─ JwtAuthGlobalFilter    → 验证 JWT、校验 tenantId 一致性
  ├─ XssRequestGlobalFilter → 拦截 XSS 攻击
  ├─ SecurityHeadersFilter  → 添加安全响应头
  ├─ TenantStatusFilter     → 检查租户是否被停用
  ├─ CorsWebFilter          → 跨域放行
  └─ RateLimiter             → 限流
         ↓
Microservice (8081-8085)
  ├─ TenantContextFilter   → 设置 ThreadLocal<tenantId>
  ├─ DynamicDataSource     → 路由到对应租户 DB
  └─ GlobalExceptionHandler → 统一异常处理
```

### 数据隔离

```
Client Request
  Header: X-Tenant-Id: T001
         ↓
TenantContext.setTenantId("T001")
         ↓
DynamicDataSource.determineCurrentLookupKey()
  → 返回 "T001"
  → 查找 T001 对应的 DataSource (HikariCP)
  → 路由到 `tenant_T001` 数据库
         ↓
所有 SQL 查询 → tenant_T001.product, tenant_T001.orders ...
（无需 WHERE tenant_id = ?，物理库天然隔离）
```

### 缓存隔离

```
Redis Key 格式: {tenantId}:{prefix}:{suffix}

  T001:product:1001    ← 租户 T001 的商品缓存
  T002:product:1001    ← 租户 T002 的商品缓存（不同物理库，不同缓存）
```

---

## 六、技术栈清单

| 层 | 技术 | 版本 |
|----|------|------|
| 基础 | JDK | 17 |
| 框架 | Spring Boot | 3.2.5 |
| 微服务 | Spring Cloud | 2023.0.3 |
| 网关 | Spring Cloud Gateway | 4.1.x |
| ORM | MyBatis-Plus | 3.5.7 |
| 数据库 | MySQL | 8.0 |
| 缓存 | Redis 7 + Caffeine 3 | - |
| 分布式锁 | Redisson | 3.27.1 |
| 消息队列 | RabbitMQ | 3.12 |
| 搜索引擎 | Elasticsearch | 8.11（可选）|
| 前端 | Vue 3 + Element Plus + Axios | - |
| 构建 | Maven | 3.9+ |
| 容器化 | Docker / Docker Compose | - |
