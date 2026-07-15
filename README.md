# 多租户SaaS电商订单管理平台
# Multi-Tenant SaaS E-Commerce Order Management Platform

[![Java 17](https://img.shields.io/badge/Java-17-blue.svg)](https://adoptium.net/)
[![Spring Boot 3.2](https://img.shields.io/badge/Spring%20Boot-3.2.5-brightgreen.svg)](https://spring.io/projects/spring-boot)
[![Spring Cloud](https://img.shields.io/badge/Spring%20Cloud-2023.0.3-blueviolet.svg)](https://spring.io/projects/spring-cloud)
[![Maven](https://img.shields.io/badge/Maven-3.8+-orange.svg)](https://maven.apache.org/)
[![Tests](https://img.shields.io/badge/Tests-93%20passing-success.svg)]()
[![License](https://img.shields.io/badge/License-Apache%202.0-lightgrey.svg)](https://www.apache.org/licenses/LICENSE-2.0)

---

## 项目简介 / Overview

多租户SaaS电商订单管理平台，基于 Spring Cloud 微服务架构 + 自研多租户动态数据源 Starter，实现**一租户一独立物理库**的数据隔离方案。覆盖商品、购物车、订单、用户四大电商核心业务，深度集成 Redis 缓存、Redisson 分布式锁、多级限流、RabbitMQ 异步解耦、ES 检索等高并发解决方案。

A multi-tenant SaaS e-commerce order management platform built on Spring Cloud microservices with a self-developed dynamic-tenant-datasource starter, implementing **database-per-tenant** physical isolation. Covers products, shopping cart, orders, and user management — four core e-commerce domains. Integrates Redis caching, Redisson distributed locks, multi-level rate limiting, RabbitMQ async messaging, and Elasticsearch search.

---

## 架构图 / Architecture

```
 客户端 (Browser / API Client)
        │
        ▼
  API Gateway (8080)           ← JWT鉴权 / 租户状态拦截 / Redis全局限流
        │
  ┌─────┼─────┬─────┬─────┐
  ▼     ▼     ▼     ▼     ▼
 TM    PS    CS    OS    US     ← 5个微服务，独立端口
8081  8082  8083  8084  8085
        │
   DynamicDataSource            ← 自研Starter：按租户ID路由到独立物理库
        │
  ┌─────┴──────┐
  │            │
平台库         租户独立库 (x N)
(元数据)      (一租户一库)
        │
  ┌─────┬─────┬─────┐
  │     │     │     │
MySQL  Redis RabbitMQ ES(opt)
```

---

## 技术栈 / Tech Stack

| 层级 | 技术 |
|------|------|
| **框架** | Spring Boot 3.2.5, Spring Cloud 2023.0.3 |
| **语言** | Java 17 |
| **数据源底座** | 自研 `dynamic-tenant-datasource-spring-boot-starter` |
| **ORM** | MyBatis-Plus 3.5.7 / MySQL 8.0 |
| **缓存** | Redis 7.2 (String/Hash/ZSet) + Caffeine 本地缓存 |
| **分布式锁** | Redisson 3.27.1 (RLock) |
| **消息队列** | RabbitMQ 3.12（可选） |
| **搜索引擎** | Elasticsearch 8.11（可选） |
| **网关** | Spring Cloud Gateway (WebFlux) |
| **前端** | Vue 3 + Element Plus + Axios |
| **监控** | Micrometer + Prometheus |

---

## 模块清单 / Modules

| 模块 | 端口 | 说明 | 关键能力 |
|------|------|------|----------|
| `api-gateway` | 8080 | API网关 | JWT鉴权、租户状态拦截、Redis全局限流、路由转发 |
| `tenant-admin-service` | 8081 | 租户管理 | 租户CRUD、数据源配置、功能白名单、连接池监控 |
| `product-service` | 8082 | 商品服务 | 商品/分类/库存CRUD、Redis缓存、ES搜索降级 |
| `cart-service` | 8083 | 购物车 | Redis Hash存储、定时持久化DB、30天过期清理 |
| `order-service` | 8084 | 订单服务 | 状态机流转、分布式锁、MQ异步、超时自动取消 |
| `user-service` | 8085 | 用户服务 | JWT登录、BCrypt加密、Redis Token管理、登录限流 |
| `dynamic-tenant-common` | - | 公共模块 | Result统一响应、异常体系、全局异常处理器、RedisConfig、TenantContextFilter |

---

## 核心技术实现 / Key Technical Implementations

### 多租户隔离 / Multi-Tenant Isolation

| 维度 | 实现方案 |
|------|----------|
| **数据源** | 一租户一独立物理库，通过 `DynamicDataSource`(AbstractRoutingDataSource) 按 `X-Tenant-Id` 请求头路由 |
| **缓存** | `TenantKeyHelper.buildRedisKey()` 自动为所有Key拼接 `{tenantId}:` 前缀 |
| **消息队列** | MQ 消息体携带 `tenantId` 字段，消费者入口 `TenantContext.setTenantId()` 恢复上下文 |
| **索引** | ES 索引文档携带 `tenantId` 字段（keyword类型），查询时 filter 过滤 |

### 高并发方案 / High Concurrency

| 场景 | 方案 |
|------|------|
| **商品详情缓存** | String结构，LRU淘汰，30min TTL+随机偏移（防雪崩），null值缓存1min（防穿透） |
| **购物车** | Redis Hash，结构 `{tenant}:cart:{userId}` → field:productId → value:CartItemVO |
| **热订单查询** | Redis ZSet，近30天订单，按时间戳排序，快速分页，未命中降级MySQL |
| **库存扣减** | Redisson 分布式锁 + 乐观锁 version 字段，双重防超卖 |
| **订单创建** | Redisson 分布式锁防重复下单 + 用户级 5 QPS + 全局限流 100 QPS |
| **商品编辑** | Redisson 分布式锁防并发编辑冲突 |
| **超时取消** | RabbitMQ 延迟消息（DLQ）+ @Scheduled 定时补偿双保险 |
| **网关限流** | Spring Cloud Gateway RequestRateLimiter，各API组独立配额（30~100 QPS） |

### 安全体系 / Security

- **JWT 鉴权**：Gateway 全局 `JwtAuthGlobalFilter`，白名单路径放行，其余全部校验
- **租户一致性**：JWT 中 tenantId claim 与请求头 X-Tenant-Id 必须一致，不一致返回 403
- **租户状态拦截**：`TenantStatusGlobalFilter` 检查 Redis 中租户状态，已禁用返回 403
- **SQL 注入防护**：搜索字段白名单验证，拒绝未授权列名拼接
- **密码安全**：BCrypt 加密存储

---

## 快速启动 / Quick Start

```bash
# 1. 启动基础设施 (MySQL/Redis/RabbitMQ/ES)
docker-compose -f docs/deploy/docker-compose.yml up -d

# 2. 初始化平台数据库
mysql -h localhost -u root -proot < docs/database/platform-schema.sql

# 3. 编译全部后端
mvn clean install -DskipTests

# 4. 启动微服务
mvn -pl api-gateway spring-boot:run     # 端口 8080
mvn -pl user-service spring-boot:run    # 端口 8085
mvn -pl product-service spring-boot:run # 端口 8082
mvn -pl order-service spring-boot:run   # 端口 8084

# 5. 启动前端
cd frontend/admin-ui && npm run dev     # 管理后台 (5173)
cd frontend/merchant-ui && npm run dev  # 商户后台 (5174)
```

**测试账号**：注册新用户或使用预置账号 `merchant1 / pass123456`，请求头携带 `X-Tenant-Id: test-tenant-001`。

---

## 自研Starter组件 / Self-Developed Starter

底层 `dynamic-tenant-datasource-spring-boot-starter` 提供：

- `TenantContext` — 基于 ThreadLocal 栈的租户 ID 持有器
- `DynamicDataSource` — AbstractRoutingDataSource 动态路由
- `DataSourceFactory` — HikariCP 连接池工厂
- `RedisCacheManager` — Redis 缓存操作（自动 `tenant:ds:config:` 前缀）
- `ConnectionLeakDetector` — 连接泄漏定时检测（>80%告警）
- `DatasourceMetricsCollector` — Micrometer 指标采集（切换次数/耗时/连接池）
- `DataSourceSyncProducer/Consumer` — RabbitMQ 集群数据源同步
- 条件装配：无 Redis/MQ/ES 环境时自动降级

93 个单元测试覆盖全项目（starter 33 + autoconfigure 5 + product 19 + cart 13 + order 13 + gateway 8 + user 2）。

---

## 文档索引 / Documentation

| 文档 | 说明 |
|------|------|
| [部署指南](docs/deploy/README.md) | 环境要求、快速启动、架构说明 |
| [配置指南](docs/deploy/configuration-guide.md) | 各服务 application.yml 详细配置 |
| [启动指南](docs/deploy/startup-guide.md) | 分步启动教程（含故障排除） |
| [API接口文档](docs/deploy/api-overview.md) | 全量 API 端点 + 请求/响应示例 |
| [数据库设计](docs/database/README.md) | 平台库 + 租户模板库设计 |
| [ER图](docs/database/er-diagram.md) | 实体关系描述 + 示例SQL |
| [订单生命周期](docs/business/order-lifecycle.md) | 状态机、字段定义、一致性保障 |
| [缓存策略](docs/business/cache-strategy.md) | Redis 缓存方案 + 三大防护 |
| [高并发设计](docs/business/concurrency-design.md) | 分布式锁、限流、MQ 解耦 |
| [下单接口测试](docs/test/order-api-test.md) | 80+ 测试用例 |
| [商品查询测试](docs/test/product-query-test.md) | 50+ 测试用例 |
| [购物车测试](docs/test/cart-api-test.md) | 50+ 测试用例 |

---

## 项目结构 / Project Structure

```
D:\soft\dynamic-tenant\
├── pom.xml                                    # 父 POM
├── dynamic-tenant-datasource-spring-boot-starter/  # 多租户数据源 Starter
│   ├── dynamic-tenant-datasource-core/        # 核心：TenantContext / DynamicDataSource / 缓存 / 监控
│   └── dynamic-tenant-datasource-autoconfigure/ # 自动装配：@Conditional 条件化 Bean 注册
├── dynamic-tenant-common/                     # 公共：Result / 异常 / TenantContextFilter / RedisConfig
├── api-gateway/                               # API 网关
├── tenant-admin-service/                      # 租户管理
├── product-service/                           # 商品服务
├── cart-service/                              # 购物车服务
├── order-service/                             # 订单服务
├── user-service/                              # 用户服务
├── frontend/
│   ├── admin-ui/                              # 平台管理后台 (Vue3)
│   └── merchant-ui/                           # 商户操作后台 (Vue3)
└── docs/
    ├── deploy/                                # 部署文档
    ├── database/                              # 数据库脚本 + ER
    ├── business/                              # 业务设计文档
    └── test/                                  # 测试文档
```
