# Database Architecture Overview — 数据库架构

## 双层数据库设计 / Two-Tier Database Design

多租户电商平台采用**一租户一库**模式，中心**平台库**用于全局管理。每个租户拥有独立的 MySQL 数据库，确保完全数据隔离。

The Multi-Tenant E-Commerce Platform uses a **database-per-tenant** model with a central **platform database** for global management. Each tenant receives an isolated MySQL database, ensuring full data separation.

```
+------------------------------------------------------------------+
|                     PLATFORM DATABASE                             |
|                    (tenant_platform)                              |
|                                                                   |
|  tenant_info          tenant_datasource_config                    |
|  tenant_feature_flag  tenant_metrics                              |
|                                                                   |
|  Manages: tenant registration, datasource connections,            |
|           feature flags, platform-wide metrics                    |
+------------------------------------------------------------------+
          |                     |                     |
          v                     v                     v
+------------------+ +------------------+ +------------------+
| tenant_acme_corp | | tenant_megastore| | tenant_shopnow   |
| (Business DB)    | | (Business DB)    | | (Business DB)    |
|                  | |                  | |                  |
| product          | | product          | | product          |
| category         | | category         | | category         |
| inventory        | | inventory        | | inventory        |
| orders           | | orders           | | orders           |
| order_item       | | order_item       | | order_item       |
| cart_item        | | cart_item        | | cart_item        |
| user             | | user             | | user             |
+------------------+ +------------------+ +------------------+
```

---

## 1. Platform Database (`tenant_platform`)

The platform database is a single shared database that stores all global multi-tenant metadata.

### Tables

| Table | Purpose |
|---|---|
| `tenant_info` | Tenant registration details (name, contact, status, expiration, user limits) |
| `tenant_datasource_config` | JDBC connection details per tenant (URL, credentials, pool size) |
| `tenant_feature_flag` | Per-tenant feature toggles (e.g., seckill, ES search, async messaging) |
| `tenant_metrics` | Platform-level metrics for each tenant (QPS, connection usage, cache hit rate) |

### Interaction Flow

1. Admin UI calls **tenant-admin-service** (port 8081) to register a new tenant.
2. `tenant_info` and `tenant_datasource_config` records are inserted.
3. The service creates a new database `tenant_{TENANT_ID}` and applies the template schema.
4. `DynamicDataSource` registers a new HikariCP connection pool for this tenant.
5. The change is broadcast via RabbitMQ to all cluster instances.

---

## 2. Tenant Business Databases (`tenant_{TENANT_ID}`)

Each tenant gets an independent MySQL database named `tenant_{TENANT_ID}`. The naming convention uses the tenant's business ID (from the `X-Tenant-Id` header).

### Tables per Tenant

| Table | Service | Purpose |
|---|---|---|
| `product` | product-service (8082) | Product catalog |
| `category` | product-service (8082) | Product categorization (tree structure) |
| `inventory` | product-service (8082) | Stock tracking with optimistic locking |
| `orders` | order-service (8084) | Order headers with lifecycle status |
| `order_item` | order-service (8084) | Individual line items per order |
| `cart_item` | cart-service (8083) | Shopping cart items (synced from Redis) |
| `user` | user-service (8085) | User accounts within the tenant |

---

## 3. Dynamic Data Source Routing

The platform uses a custom `AbstractRoutingDataSource` implementation to route each request to the correct tenant database.

### Routing Flow

```
Client Request
     |
     | Header: X-Tenant-Id: acme_corp
     v
TenantContextFilter (reads X-Tenant-Id header)
     |
     v
TenantContext.setTenantId("acme_corp")
     |  (ThreadLocal storage)
     v
DynamicDataSource.determineCurrentLookupKey()
     |  returns "acme_corp"
     v
AbstractRoutingDataSource.getDataSource()
     |  selects HikariCP pool for "acme_corp"
     v
Connection to tenant_acme_corp database
```

### Key Components

- **TenantContext**: ThreadLocal stack-based tenant ID holder with `runWithTenant` / `callWithTenant` helpers for programmatic scoping. Supports nested tenant scopes via `Deque<String>`.
- **TenantContextFilter**: Servlet `Filter` that extracts `X-Tenant-Id` from the HTTP request header and sets it in `TenantContext`. Clears after request completion in a `finally` block.
- **DynamicDataSource**: Extends `AbstractRoutingDataSource`; resolves the current tenant ID at runtime via `TenantContext.getTenantId()` and routes to the correct HikariCP pool. Falls back to the default datasource when no tenant ID is present.
- **DataSourceFactory**: Creates per-tenant HikariCP pools with configurable pool size, timeouts, and validation settings.

---

## 4. Naming Conventions

| Convention | Standard |
|---|---|
| Platform database name | `tenant_platform` |
| Tenant database name | `tenant_{TENANT_ID}` (lowercase, matching X-Tenant-Id) |
| Table names | `snake_case` (e.g., `order_item`, `cart_item`, `tenant_info`) |
| Column names | `snake_case` (e.g., `product_name`, `user_id`, `create_time`) |
| Primary keys | `id BIGINT AUTO_INCREMENT` |
| Foreign key columns | `{referenced_table}_id` (e.g., `product_id`, `order_id`, `category_id`) |
| Unique keys | Prefixed with `uk_` (e.g., `uk_tenant_id`, `uk_order_no`, `uk_username`) |
| Indexes | Prefixed with `idx_` (e.g., `idx_status`, `idx_user_id`) |

---

## 5. Indexing Strategy

| Table | Index | Type | Purpose |
|---|---|---|---|
| `tenant_info` | `idx_status` | B-Tree | Filter active/disabled tenants |
| `tenant_info` | `idx_create_time` | B-Tree | Sort/report by creation date |
| `tenant_datasource_config` | `uk_ds_tenant_id` | Unique | One datasource config per tenant |
| `tenant_feature_flag` | `uk_tenant_feature` | Unique | One flag entry per tenant+feature |
| `tenant_feature_flag` | `idx_tenant_id` | B-Tree | Lookup all flags for a tenant |
| `tenant_metrics` | `idx_tenant_metric` | B-Tree | Query metrics by tenant+key |
| `tenant_metrics` | `idx_record_time` | B-Tree | Time-range metric queries |
| `product` | `idx_category_status` | Composite | Filter products by category+status |
| `product` | `idx_product_name` | B-Tree | Name-based search |
| `category` | `idx_parent_id` | B-Tree | Tree traversal (parent-child) |
| `inventory` | `uk_product_id` | Unique | One inventory row per product |
| `orders` | `uk_order_no` | Unique | Order number lookup |
| `orders` | `idx_user_id_status_create_time` | Composite | User order history queries |
| `orders` | `idx_status_create_time` | Composite | Admin order management queries |
| `order_item` | `idx_order_id` | B-Tree | All items for an order |
| `cart_item` | `uk_user_product` | Unique | One cart entry per user+product |
| `cart_item` | `idx_user_id` | B-Tree | User's entire cart |
| `user` | `uk_username` | Unique | Username uniqueness within tenant |

---

## 6. Character Set and Collation

All databases and tables use:

- **Character set**: `utf8mb4` -- full Unicode support including emoji and CJK characters
- **Collation**: `utf8mb4_unicode_ci` -- Unicode-aware case-insensitive comparisons
- **Engine**: `InnoDB` -- transactional, row-level locking, foreign key support

---

## 7. Multi-Level Caching (Datasource Config)

The datasource configuration for each tenant is cached at two levels to avoid repeatedly reading from the platform database:

| Level | Cache | Purpose |
|---|---|---|
| L1 | Caffeine (local, in-process) | Fast access, low latency, bound to ~30 min TTL |
| L2 | Redis (distributed) | Shared across cluster instances, ~1 hour TTL |

On a cache miss, the system falls through to query the platform database directly, then populates both cache levels.

---

## 8. Cluster Synchronization

When a tenant datasource is added, updated, or deleted:

1. The local `DynamicDataSource` is modified immediately.
2. A `DataSourceSyncMsg` is published to a RabbitMQ exchange.
3. All cluster instances consume the message and update their local state.
4. Deduplication via message UUID prevents double-processing.
