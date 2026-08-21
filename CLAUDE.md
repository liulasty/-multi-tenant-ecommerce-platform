# CLAUDE.md

此文件提供对 Claude Code (claude.ai/code) 的指引，用于在此仓库中操作代码。

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## 构建与测试命令 / Build & Test Commands

```bash
# Build all modules (skip tests for speed)
mvn clean install -DskipTests

# Build a specific module
mvn -pl product-service -am clean install -DskipTests

# Run all tests
mvn clean test

# Run tests for a specific module
mvn -pl dynamic-tenant-datasource-spring-boot-starter/dynamic-tenant-datasource-core test

# Run a single test class
mvn -pl dynamic-tenant-datasource-spring-boot-starter/dynamic-tenant-datasource-core test -Dtest=FullIntegrationTest

# Start a service locally
mvn -pl order-service spring-boot:run

# Start infrastructure (Docker)
cd docs/deploy && docker-compose up -d mysql redis rabbitmq

# Frontend dev servers
cd frontend/admin-ui && npm install && npm run dev     # Port 5173
cd frontend/merchant-ui && npm install && npm run dev  # Port 5174
```

## Architecture Overview

Multi-tenant e-commerce platform with **6 microservices** and **2 Vue 3 frontends**.

### Project Structure

```
dynamic-tenant/
├── pom.xml                                    # Parent BOM (Spring Boot 3.2.5, Cloud 2023.0.3)
├── dynamic-tenant-datasource-spring-boot-starter/  # Core: dynamic datasource per tenant
│   ├── dynamic-tenant-datasource-core/        # TenantContext, DynamicDataSource, RedisCacheManager
│   └── dynamic-tenant-datasource-autoconfigure/ # Auto-config, conditional beans
├── dynamic-tenant-common/                     # Shared: Result<T>, exceptions, TenantContextFilter, TenantKeyHelper
├── tenant-admin-service/           (8081)     # Platform admin: tenant CRUD, datasource config, feature flags
├── product-service/                (8082)     # Products, categories, inventory, Redis cache, ES search
├── cart-service/                   (8083)     # Shopping cart (Redis Hash + DB sync)
├── order-service/                  (8084)     # Orders, distributed locks, RabbitMQ async, rate limiting
├── user-service/                   (8085)     # JWT auth, user management, login rate limiting
├── api-gateway/                    (8080)     # Spring Cloud Gateway, rate limiting, tenant auth
├── frontend/
│   ├── admin-ui/                              # Platform admin dashboard (Vue3 + Element Plus)
│   └── merchant-ui/                           # Merchant operations dashboard (Vue3 + Element Plus)
└── docs/
    ├── test/                                  # Test documents (order, product, cart API)
    ├── business/                              # Business docs (order lifecycle, cache strategy, concurrency)
    ├── database/                              # Schema scripts + ER docs
    └── deploy/                                # Docker Compose, startup guide, API overview
```

### Data Flow

```
Client → API Gateway (8080) → Microservices (8081-8085)
                                  ↓
                          TenantContextFilter (X-Tenant-Id header)
                                  ↓
                        DynamicDataSource (AbstractRoutingDataSource)
                                  ↓
                    ┌────────────────┴────────────────┐
              Platform DB (tenant_platform)    Tenant DBs (tenant_{id} × N)
```

### Key Technical Patterns

- **Tenant isolation**: Each tenant has a separate physical DB. `DynamicDataSource` (abstract routing) + `TenantContext` (ThreadLocal) route per-request. No tenantId column needed in business tables.
- **Redis key isolation**: `TenantKeyHelper.buildRedisKey(prefix, suffix)` auto-prepends `{tenantId}:` to all cache keys (e.g., `T001:product:1001` vs `T002:product:1001`).
- **Distributed locks**: Redisson `RLock` — inventory deduction (`inventory:deduct:{productId}`), order creation (`order:create:{userId}`), product editing (`product:edit:{id}`). Wait 3s, lease 10s.
- **Rate limiting**: 3-tier — Gateway `RequestRateLimiter` (Redis token bucket), service-level `RRateLimiter` (5 QPS/user for orders, 100 QPS global), login rate limit (10/min per IP, 5/15min per account via Redis INCR).
- **Async processing**: RabbitMQ for order events, inventory deduction, delay cancel (DLQ with TTL). Conditional via `@ConditionalOnProperty`. MQ failure does not affect core business (DB writes are synchronous).
- **Cache strategy**: Product detail (String, 30min + random TTL offset), cart (Hash, 30d TTL), hot orders (ZSet, 30d). Null caching for penetration protection.

### Port Map

| Service | Port | Context Path |
|---------|------|-------------|
| API Gateway | 8080 | `/api/*` |
| Tenant Admin | 8081 | `/api/admin/*` |
| Product | 8082 | `/api/products/*`, `/api/categories/*`, `/api/inventory/*` |
| Cart | 8083 | `/api/cart/*` |
| Order | 8084 | `/api/orders/*` |
| User | 8085 | `/api/auth/*`, `/api/users/*` |

### Order Status Machine

```
PENDING_PAYMENT(0) → PAID(1) → SHIPPED(2) → COMPLETED(3)
                                          ↘ REFUNDING(5) → REFUNDED(6)
                  ↘ CANCELLED(4)
```

Validated in `OrderServiceImpl.validateStatusTransition()` — all invalid transitions return `BusinessException`.

### Database

- **Platform DB** (`tenant_platform`): `tenant_info`, `tenant_datasource_config`, `tenant_feature_flag`, `tenant_metrics`
- **Tenant DB template** (`tenant_{ID}`): `product`, `category`, `inventory`, `orders`, `order_item`, `cart_item`, `user`
- Each service's `src/main/resources/sql/schema.sql` has its own DDL
- Consolidated scripts at `docs/database/`

### External Dependencies

| Service | MySQL | Redis | RabbitMQ | ES |
|---------|-------|-------|----------|----|
| tenant-admin-service | ✅ | - | - | - |
| product-service | ✅ | ✅ | - | ✅ (optional) |
| cart-service | ✅ | ✅ | - | - |
| order-service | ✅ | ✅ | ✅ (optional) | - |
| user-service | ✅ | ✅ | - | - |
| api-gateway | - | ✅ | - | - |

### Key Packages

- `com.tenant.dynamic.ds.*` — The datasource starter (core library)
- `com.tenant.ecommerce.common.*` — Shared DTOs, exceptions, tenant web utils
- `com.tenant.ecommerce.admin.*` — Tenant admin service
- `com.tenant.ecommerce.product.*` — Product service
- `com.tenant.ecommerce.cart.*` — Cart service
- `com.tenant.ecommerce.order.*` — Order service
- `com.tenant.ecommerce.user.*` — User service
- `com.tenant.ecommerce.gateway.*` — API gateway

## Validator 协作接入（与 Business Validator 对接必读）

本仓库由第三方业务验收器 **Business Validator**（独立仓库 `D:\workspace-dev\node\BusinessValidator`）实跑验收，验收以运行时真实证据为准。开发/修复时必须遵循：

- **协作提示词**：见 `docs/validator-collaboration/Coding-Agent协作提示词.md`（角色、接入约定、测试意图输出规范、验收反馈处理、义务清单、当前验收状态）。
- **人工中转守则**：见 `docs/validator-collaboration/人工中转守则.md`。
- **铁律**：Controller/DTO/路由有任何变更，必须保证 `/v3/api-docs` 与代码一致，否则验证器无法验收；涉及建表/数据源变更须交付幂等迁移脚本 + 重启说明；服务日志建议重定向到文件便于排查。
- 验证器接入约定：网关 `:8080`、`Authorization: Bearer <JWT>`、`X-Tenant-Id`、登录成功码 `code:200`、账号 `admin/admin123`（T001 / `tenant_demo`）。
