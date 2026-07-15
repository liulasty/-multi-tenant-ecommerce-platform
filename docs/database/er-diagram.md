# Entity Relationship Description — 实体关系描述

本文档描述平台库和租户业务库的实体关系。每个租户拥有独立隔离的数据库，表之间关联仅存在于**同一租户**内部。

This document describes the entity relationships across the platform and tenant business databases. Since each tenant has an isolated database, cross-table relationships exist only **within** a tenant's database. The platform database is completely separate.

---

## Platform Database Entities (`tenant_platform`)

### Entity: `tenant_info`

| Field | Type | Notes |
|---|---|---|
| `id` | BIGINT (PK) | Auto-increment primary key |
| `tenant_id` | VARCHAR(64) | Unique business ID, used in `X-Tenant-Id` header |
| `tenant_name` | VARCHAR(128) | Display name |
| `contact_name` | VARCHAR(64) | Contact person |
| `contact_phone` | VARCHAR(32) | Phone number |
| `contact_email` | VARCHAR(128) | Email address |
| `status` | TINYINT | 1=ENABLED, 0=DISABLED |
| `expire_time` | DATETIME | Nullable; NULL means no expiration |
| `max_user_count` | INT | Default 0 (unlimited) |
| `remark` | VARCHAR(512) | Free-text remarks |
| `create_time` | DATETIME | Auto-set |
| `update_time` | DATETIME | Auto-updated |

**Relationships**: One-to-many with `tenant_datasource_config`, `tenant_feature_flag`, `tenant_metrics`.

### Entity: `tenant_datasource_config`

| Field | Type | Notes |
|---|---|---|
| `id` | BIGINT (PK) | Auto-increment primary key |
| `tenant_id` | VARCHAR(64) | FK-like reference to `tenant_info.tenant_id` |
| `db_url` | VARCHAR(512) | JDBC URL (`jdbc:mysql://...`) |
| `db_username` | VARCHAR(128) | Database user |
| `db_password` | VARCHAR(256) | Encrypted or plaintext password |
| `driver_class_name` | VARCHAR(256) | Default: `com.mysql.cj.jdbc.Driver` |
| `max_pool_size` | INT | Default 10 |
| `create_time` | DATETIME | Auto-set |
| `update_time` | DATETIME | Auto-updated |

**Relationships**: Many-to-one with `tenant_info` (one config per tenant).

### Entity: `tenant_feature_flag`

| Field | Type | Notes |
|---|---|---|
| `id` | BIGINT (PK) | Auto-increment primary key |
| `tenant_id` | VARCHAR(64) | FK-like reference to `tenant_info.tenant_id` |
| `feature_key` | VARCHAR(128) | e.g., `seckill`, `es_search`, `mq_async` |
| `enabled` | TINYINT | 1=enabled, 0=disabled |
| `create_time` | DATETIME | Auto-set |
| `update_time` | DATETIME | Auto-updated |

**Relationships**: Many-to-one with `tenant_info` (many flags per tenant).

### Entity: `tenant_metrics`

| Field | Type | Notes |
|---|---|---|
| `id` | BIGINT (PK) | Auto-increment primary key |
| `tenant_id` | VARCHAR(64) | FK-like reference to `tenant_info.tenant_id` |
| `metrics_key` | VARCHAR(128) | e.g., `qps`, `connection_usage`, `cache_hit_rate` |
| `metrics_value` | VARCHAR(256) | String-encoded metric value |
| `record_time` | DATETIME | Timestamp of the metric recording |

**Relationships**: Many-to-one with `tenant_info` (many metric records per tenant).

---

## Tenant Business Database Entities (`tenant_{TENANT_ID}`)

### Entity: `product`

| Field | Type | Notes |
|---|---|---|
| `id` | BIGINT (PK) | Auto-increment primary key |
| `product_name` | VARCHAR(255) | Product display name |
| `description` | TEXT | Full product description |
| `category_id` | BIGINT (FK) | References `category.id` |
| `price` | DECIMAL(10,2) | Unit price |
| `image_url` | VARCHAR(512) | Product image link |
| `status` | INT | 0=DRAFT, 1=ENABLED, 2=DISABLED |
| `tags` | VARCHAR(512) | Comma-separated tags for filtering |
| `create_time` | DATETIME | Auto-set |
| `update_time` | DATETIME | Auto-updated |

**Relationships**:
- Many-to-one with `category` (via `category_id`)
- One-to-one with `inventory` (via shared `product_id`)
- One-to-many with `cart_item` (via `product_id`)
- One-to-many with `order_item` (via `product_id`)

### Entity: `category`

| Field | Type | Notes |
|---|---|---|
| `id` | BIGINT (PK) | Auto-increment primary key |
| `category_name` | VARCHAR(255) | Category display name |
| `parent_id` | BIGINT | 0 for root; references `category.id` for children |
| `sort_order` | INT | Ordering within same parent |
| `create_time` | DATETIME | Auto-set |
| `update_time` | DATETIME | Auto-updated |

**Relationships**:
- Self-referencing parent-child tree (via `parent_id` -> `id`)
- One-to-many with `product` (via `product.category_id`)

### Entity: `inventory`

| Field | Type | Notes |
|---|---|---|
| `id` | BIGINT (PK) | Auto-increment primary key |
| `product_id` | BIGINT (FK) | Unique; references `product.id` |
| `total_stock` | INT | Total inventory count |
| `locked_stock` | INT | Stock locked by pending orders |
| `available_stock` | INT | Computed: `total_stock - locked_stock` |
| `version` | INT | Optimistic lock version counter |
| `create_time` | DATETIME | Auto-set |
| `update_time` | DATETIME | Auto-updated |

**Relationships**:
- One-to-one with `product` (via `product_id`)

### Entity: `orders`

| Field | Type | Notes |
|---|---|---|
| `id` | BIGINT (PK) | Auto-increment primary key |
| `order_no` | VARCHAR(32) | Unique: `yyyyMMdd` + 8 random digits |
| `user_id` | BIGINT (FK) | References `user.id` |
| `total_amount` | DECIMAL(10,2) | Sum of all order item subtotals |
| `status` | TINYINT | 0=PENDING_PAYMENT, 1=PAID, 2=SHIPPED, 3=COMPLETED, 4=CANCELLED, 5=REFUNDING, 6=REFUNDED |
| `receiver_name` | VARCHAR(100) | Shipping recipient |
| `receiver_phone` | VARCHAR(20) | Contact phone |
| `receiver_address` | VARCHAR(500) | Shipping address |
| `remark` | VARCHAR(500) | Order notes |
| `payment_time` | DATETIME | Nullable |
| `ship_time` | DATETIME | Nullable |
| `complete_time` | DATETIME | Nullable |
| `cancel_time` | DATETIME | Nullable |
| `create_time` | DATETIME | Auto-set |
| `update_time` | DATETIME | Auto-updated |

**Relationships**:
- Many-to-one with `user` (via `user_id`)
- One-to-many with `order_item` (via `order_item.order_id`)

### Entity: `order_item`

| Field | Type | Notes |
|---|---|---|
| `id` | BIGINT (PK) | Auto-increment primary key |
| `order_id` | BIGINT (FK) | References `orders.id` |
| `product_id` | BIGINT | References `product.id` (not enforced as FK to allow historical data) |
| `product_name` | VARCHAR(255) | Denormalized at order time |
| `product_image` | VARCHAR(500) | Denormalized at order time |
| `price` | DECIMAL(10,2) | Unit price at order time |
| `quantity` | INT | Quantity ordered |
| `subtotal` | DECIMAL(10,2) | `price * quantity` |

**Relationships**:
- Many-to-one with `orders` (via `order_id`)
- Many-to-one with `product` (via `product_id`, logical FK only)

### Entity: `cart_item`

| Field | Type | Notes |
|---|---|---|
| `id` | BIGINT (PK) | Auto-increment primary key |
| `user_id` | BIGINT (FK) | References `user.id` |
| `product_id` | BIGINT (FK) | References `product.id` |
| `product_name` | VARCHAR(255) | Denormalized at add-to-cart time |
| `product_image` | VARCHAR(500) | Denormalized at add-to-cart time |
| `product_price` | DECIMAL(10,2) | Price at add-to-cart time |
| `quantity` | INT | Quantity |
| `selected` | TINYINT(1) | 1=selected for checkout, 0=not selected |
| `create_time` | DATETIME | Auto-set |
| `update_time` | DATETIME | Auto-updated |

**Relationships**:
- Many-to-one with `user` (via `user_id`)
- Many-to-one with `product` (via `product_id`)

### Entity: `user`

| Field | Type | Notes |
|---|---|---|
| `id` | BIGINT (PK) | Auto-increment primary key |
| `username` | VARCHAR(64) | Unique within tenant database |
| `password_hash` | VARCHAR(256) | BCrypt hash |
| `phone` | VARCHAR(20) | Phone number |
| `email` | VARCHAR(128) | Email address |
| `nick_name` | VARCHAR(64) | Display nickname |
| `avatar` | VARCHAR(512) | Avatar URL |
| `status` | TINYINT | 1=ENABLED, 0=DISABLED |
| `last_login_time` | DATETIME | Nullable |
| `create_time` | DATETIME | Auto-set |
| `update_time` | DATETIME | Auto-updated |

**Relationships**:
- One-to-many with `orders` (via `orders.user_id`)
- One-to-many with `cart_item` (via `cart_item.user_id`)

---

## Entity Relationship Summary

```
+------------------+       +--------------------+
|   category       |       |     product        |
+------------------+       +--------------------+
| id (PK)          |<------| category_id (FK)   |
| category_name    | 1   N | id (PK)            |
| parent_id (self) |       | product_name       |
| sort_order       |       | description        |
+------------------+       | price              |
                            | image_url          |
       1                    | status             |
       |                    | tags               |
       |                    +--------------------+
       |                        |        |
       |                        | 1      | 1
       |                        |        |
       |               +--------+        +--------+
       |               |                          |
       |               v                          v
       |        +--------------+          +--------------+
       |        |  inventory   |          |  order_item  |
       |        +--------------+          +--------------+
       |        | product_id   |          | order_id (FK)|
       |        | (UK,FK)      |          | product_id   |
       |        | total_stock  |          | price        |
       |        | locked_stock |          | quantity     |
       |        | available_   |          | subtotal     |
       |        | stock        |          +--------------+
       |        | version      |                |
       |        +--------------+                |
       |                                        | N
       |                                        |
       |                               +--------+
       |                               |
       |                               v
       |                       +--------------+
       |                       |   orders     |
       |                       +--------------+
       |                       | id (PK)      |
       |                       | order_no(UK) |
       |                       | user_id (FK) |
       |                       | total_amount |
       |                       | status       |
       |                       | receiver_*   |
       |                       | times        |
       |                       +--------------+
       |                             |
       |                             | N
       |                   +---------+
       |                   |
       |                   v
       |          +--------------+       +--------------+
       |          |  cart_item   |       |    user      |
       |          +--------------+       +--------------+
       |          | user_id (FK) |<------| id (PK)      |
       |          | product_id   |  1  N | username(UK) |
       |          | (FK)         |       | password_hash|
       |          | quantity     |       | phone        |
       |          | selected     |       | email        |
       |          +--------------+       | nick_name    |
       |                                | status       |
       |                                +--------------+
       |                                       |
       |                            +----------+----------+
       |                            |                     |
       |                            v                     v
       |                    +--------------+       +--------------+
       |                    | cart_item    |       |   orders     |
       |                    | (already     |       | (already     |
       |                    |  shown)      |       |  shown above)|
       |                    +--------------+       +--------------+
```

---

## Index Strategy for High-Concurrency Tables

### `orders` (write-heavy, status transitions)

| Index | Columns | Rationale |
|---|---|---|
| `uk_order_no` | `order_no` | Order number lookup is the most common access path |
| `idx_user_id_status_create_time` | `(user_id, status, create_time)` | Composite index covering "my orders" queries with status filtering and date sorting; index-only scans for many queries |
| `idx_status_create_time` | `(status, create_time)` | Admin queries: find all orders in a given status sorted by time (e.g., pending payment orders to process) |

### `inventory` (high-contention, optimistic locking)

| Index | Columns | Rationale |
|---|---|---|
| `uk_product_id` | `product_id` | Unique lookup for stock queries; supports `SELECT ... FOR UPDATE` row lock on a single row |

The `version` column enables optimistic locking:
```sql
UPDATE inventory
SET available_stock = available_stock - ?,
    locked_stock    = locked_stock + ?,
    version         = version + 1
WHERE product_id = ?
  AND available_stock >= ?
  AND version = ?;
```

### `order_item` (read-heavy, always by parent order)

| Index | Columns | Rationale |
|---|---|---|
| `idx_order_id` | `order_id` | All items for a given order; no need for a composite index since queries always filter by `order_id` |

### `product` (read-heavy, filtered searches)

| Index | Columns | Rationale |
|---|---|---|
| `idx_category_status` | `(category_id, status)` | Category browsing showing only enabled products |
| `idx_product_name` | `product_name` | Name-based search/lookup |

---

## Tenant Isolation Boundary

Each tenant's data is fully isolated by database:
- **No shared data**: Each `tenant_{TENANT_ID}` database contains its own complete set of tables.
- **No cross-tenant queries**: The application never joins across tenant databases.
- **No tenant_id column needed**: The database itself enforces the isolation; no table needs a `tenant_id` discriminator column.
- **Connection-level isolation**: `DynamicDataSource` routes to the correct database via per-tenant HikariCP pools.

---

## Example Queries

### Platform Database Queries

**Register a new tenant**:
```sql
INSERT INTO tenant_info (tenant_id, tenant_name, contact_name, contact_email, status)
VALUES ('acme_corp', 'Acme Corporation', 'John Doe', 'john@acme.com', 1);

INSERT INTO tenant_datasource_config (tenant_id, db_url, db_username, db_password)
VALUES ('acme_corp', 'jdbc:mysql://db-host:3306/tenant_acme_corp', 'tenant_user', 'encrypted_password');
```

**Find active tenants expiring soon**:
```sql
SELECT tenant_id, tenant_name, expire_time
FROM tenant_info
WHERE status = 1
  AND expire_time IS NOT NULL
  AND expire_time BETWEEN NOW() AND DATE_ADD(NOW(), INTERVAL 30 DAY)
ORDER BY expire_time;
```

**Get all enabled features for a tenant**:
```sql SELECT feature_key, enabled
FROM tenant_feature_flag
WHERE tenant_id = 'acme_corp' AND enabled = 1;
```

### Tenant Business Database Queries

**List available products in a category**:
```sql
SELECT id, product_name, price, image_url
FROM product
WHERE category_id = ? AND status = 1
ORDER BY create_time DESC;
```

**Get current stock for a product**:
```sql
SELECT total_stock, locked_stock, available_stock, version
FROM inventory
WHERE product_id = ?;
```

**Safe stock deduction (optimistic locking)**:
```sql
UPDATE inventory
SET available_stock = available_stock - ?,
    locked_stock    = locked_stock + ?,
    version         = version + 1
WHERE product_id = ?
  AND available_stock >= ?
  AND version = ?;
-- Check affected rows: if 0, retry or reject
```

**Get a user's order history**:
```sql
SELECT id, order_no, total_amount, status, create_time
FROM orders
WHERE user_id = ?
ORDER BY create_time DESC
LIMIT 20;
```

**Get full order detail with items**:
```sql
SELECT o.id, o.order_no, o.status, o.total_amount,
       o.receiver_name, o.receiver_address,
       oi.product_name, oi.price, oi.quantity, oi.subtotal
FROM orders o
JOIN order_item oi ON oi.order_id = o.id
WHERE o.id = ?;
```

**Get a user's cart**:
```sql
SELECT ci.product_id, ci.product_name, ci.product_price, ci.quantity, ci.selected
FROM cart_item ci
WHERE ci.user_id = ?;
```

**Find all child categories**:
```sql
SELECT id, category_name
FROM category
WHERE parent_id = ?
ORDER BY sort_order, id;
```
