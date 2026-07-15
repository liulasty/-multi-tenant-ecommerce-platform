-- ============================================================================
-- Tenant Business Database Template
-- ============================================================================
-- This is the template schema for each tenant's isolated business database.
-- When a new tenant is registered, the platform creates a database named
-- `tenant_{TENANT_ID}` and applies all CREATE TABLE statements below.
--
-- Each tenant gets a fully isolated MySQL database:
--   DATABASE: tenant_{TENANT_ID}
--   CHARSET:  utf8mb4
--   COLLATION: utf8mb4_unicode_ci
--   ENGINE:   InnoDB
--
-- Service Ownership:
--   product-service (8082): product, category, inventory
--   cart-service    (8083): cart_item
--   order-service   (8084): orders, order_item
--   user-service    (8085): user
-- ============================================================================

-- Replace {TENANT_ID} with the actual tenant's business ID at creation time.
CREATE DATABASE IF NOT EXISTS tenant_{TENANT_ID}
    DEFAULT CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE tenant_{TENANT_ID};

-- ============================================================================
-- Product & Inventory Tables (product-service, port 8082)
-- ============================================================================

-- ----------------------------------------------------------------------------
-- Table: product
-- Purpose: Core product catalog. Each product belongs to a category and
--          has a lifecycle status (DRAFT / ENABLED / DISABLED).
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `product` (
    `id`            BIGINT       NOT NULL AUTO_INCREMENT COMMENT 'Product ID',
    `product_name`  VARCHAR(255) NOT NULL                COMMENT 'Product name',
    `description`   TEXT                                 COMMENT 'Product description',
    `category_id`   BIGINT       NOT NULL                COMMENT 'Category ID',
    `price`         DECIMAL(10, 2) NOT NULL              COMMENT 'Unit price',
    `image_url`     VARCHAR(512)                         COMMENT 'Product image URL',
    `status`        INT          NOT NULL DEFAULT 0      COMMENT 'Status: 0=DRAFT, 1=ENABLED, 2=DISABLED',
    `tags`          VARCHAR(512)                         COMMENT 'Comma-separated tags',
    `create_time`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'Create time',
    `update_time`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT 'Update time',
    PRIMARY KEY (`id`),
    KEY `idx_category_status` (`category_id`, `status`),
    KEY `idx_product_name` (`product_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Product table';

-- ----------------------------------------------------------------------------
-- Table: category
-- Purpose: Product category tree. Supports parent-child hierarchy via the
--          parent_id column (0 = root category).
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `category` (
    `id`            BIGINT       NOT NULL AUTO_INCREMENT COMMENT 'Category ID',
    `category_name` VARCHAR(255) NOT NULL                COMMENT 'Category name',
    `parent_id`     BIGINT       NOT NULL DEFAULT 0      COMMENT 'Parent category ID, 0 for root',
    `sort_order`    INT          NOT NULL DEFAULT 0      COMMENT 'Sort order',
    `create_time`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'Create time',
    `update_time`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT 'Update time',
    PRIMARY KEY (`id`),
    KEY `idx_parent_id` (`parent_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Category table';

-- ----------------------------------------------------------------------------
-- Table: inventory
-- Purpose: Product inventory tracking with optimistic locking. Uses a
--          version column for concurrent stock updates. The available_stock
--          is computed as total_stock - locked_stock and must remain
--          non-negative at the application level.
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `inventory` (
    `id`               BIGINT NOT NULL AUTO_INCREMENT COMMENT 'Inventory ID',
    `product_id`       BIGINT NOT NULL                COMMENT 'Product ID',
    `total_stock`      INT    NOT NULL DEFAULT 0      COMMENT 'Total inventory',
    `locked_stock`     INT    NOT NULL DEFAULT 0      COMMENT 'Locked by pending orders',
    `available_stock`  INT    NOT NULL DEFAULT 0      COMMENT 'Available for sale',
    `version`          INT    NOT NULL DEFAULT 0      COMMENT 'Optimistic locking version',
    `create_time`      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'Create time',
    `update_time`      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT 'Update time',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_product_id` (`product_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Inventory table';

-- ============================================================================
-- Order Tables (order-service, port 8084)
-- ============================================================================

-- ----------------------------------------------------------------------------
-- Table: orders
-- Purpose: Order headers with full lifecycle status tracking. Each order
--          transitions through PENDING_PAYMENT -> PAID -> SHIPPED -> COMPLETED,
--          or enters CANCELLED/REFUNDING/REFUNDED states as needed.
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS orders (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT 'Order ID',
    order_no VARCHAR(32) NOT NULL COMMENT 'Unique order number (yyyyMMdd + 8 random digits)',
    tenant_id VARCHAR(64) DEFAULT NULL COMMENT 'Tenant identifier for MQ context delivery (not for SQL filtering)',
    user_id BIGINT NOT NULL COMMENT 'User who placed the order',
    total_amount DECIMAL(10, 2) NOT NULL DEFAULT 0.00 COMMENT 'Total order amount',
    status TINYINT NOT NULL DEFAULT 0 COMMENT 'Order status: 0=PENDING_PAYMENT, 1=PAID, 2=SHIPPED, 3=COMPLETED, 4=CANCELLED, 5=REFUNDING, 6=REFUNDED',
    receiver_name VARCHAR(100) DEFAULT NULL COMMENT 'Receiver name',
    receiver_phone VARCHAR(20) DEFAULT NULL COMMENT 'Receiver phone',
    receiver_address VARCHAR(500) DEFAULT NULL COMMENT 'Receiver address',
    remark VARCHAR(500) DEFAULT NULL COMMENT 'Order remark',
    payment_time DATETIME DEFAULT NULL COMMENT 'Time of payment',
    ship_time DATETIME DEFAULT NULL COMMENT 'Time of shipping',
    complete_time DATETIME DEFAULT NULL COMMENT 'Time of completion',
    cancel_time DATETIME DEFAULT NULL COMMENT 'Time of cancellation',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'Creation time',
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT 'Last update time',
    UNIQUE KEY uk_order_no (order_no),
    INDEX idx_user_id_status_create_time (user_id, status, create_time),
    INDEX idx_status_create_time (status, create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Order headers';

-- ----------------------------------------------------------------------------
-- Table: order_item
-- Purpose: Line items for each order. Denormalizes product name, image,
--          and price at the time of order to preserve historical accuracy
--          even if the product catalog changes later.
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS order_item (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT 'Order item ID',
    order_id BIGINT NOT NULL COMMENT 'FK to orders.id',
    product_id BIGINT NOT NULL COMMENT 'Product ID',
    product_name VARCHAR(255) DEFAULT NULL COMMENT 'Denormalized product name at time of order',
    product_image VARCHAR(500) DEFAULT NULL COMMENT 'Denormalized product image URL',
    price DECIMAL(10, 2) NOT NULL COMMENT 'Unit price at time of order',
    quantity INT NOT NULL COMMENT 'Quantity ordered',
    subtotal DECIMAL(10, 2) NOT NULL COMMENT 'price * quantity',
    INDEX idx_order_id (order_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Order items';

-- ============================================================================
-- Cart Table (cart-service, port 8083)
-- ============================================================================

-- ----------------------------------------------------------------------------
-- Table: cart_item
-- Purpose: Persisted shopping cart items synced from Redis. Denormalizes
--          product name, image, and price at the time of adding to cart
--          for quick display without joining the product table.
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS cart_item (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL COMMENT 'User who owns this cart item',
    product_id BIGINT NOT NULL COMMENT 'Product ID',
    product_name VARCHAR(255) DEFAULT NULL COMMENT 'Denormalized product name for quick display',
    product_image VARCHAR(500) DEFAULT NULL COMMENT 'Denormalized product image URL',
    product_price DECIMAL(10, 2) DEFAULT NULL COMMENT 'Denormalized product price at time of adding',
    quantity INT NOT NULL DEFAULT 1 COMMENT 'Quantity in cart',
    selected TINYINT(1) NOT NULL DEFAULT 1 COMMENT 'Whether this item is selected for checkout',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'Creation time',
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT 'Last update time',
    UNIQUE KEY uk_user_product (user_id, product_id),
    INDEX idx_user_id (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Shopping cart items';

-- ============================================================================
-- User Table (user-service, port 8085)
-- ============================================================================

-- ----------------------------------------------------------------------------
-- Table: user
-- Purpose: User accounts within a tenant. Each tenant has its own isolated
--          user table, so a unique index on username is sufficient (no need
--          for a tenant_id column since the database enforces isolation).
--          Passwords are stored as BCrypt hashes.
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `user` (
    `id`            BIGINT       NOT NULL AUTO_INCREMENT  COMMENT 'Primary key',
    `username`      VARCHAR(64)  NOT NULL                  COMMENT 'Login username (unique within tenant)',
    `password_hash` VARCHAR(256) NOT NULL                  COMMENT 'BCrypt hashed password',
    `phone`         VARCHAR(20)  DEFAULT NULL              COMMENT 'Phone number',
    `email`         VARCHAR(128) DEFAULT NULL              COMMENT 'Email address',
    `nick_name`     VARCHAR(64)  DEFAULT NULL              COMMENT 'Display nickname',
    `avatar`        VARCHAR(512) DEFAULT NULL              COMMENT 'Avatar URL',
    `status`        TINYINT      NOT NULL DEFAULT 1        COMMENT 'Status: 1=ENABLED, 0=DISABLED',
    `need_change_pwd` TINYINT(1) NOT NULL DEFAULT 1 COMMENT '是否需修改密码: 1=是, 0=否',
    `last_login_time` DATETIME   DEFAULT NULL              COMMENT 'Last login timestamp',
    `create_time`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'Creation time',
    `update_time`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT 'Last update time',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_username` (`username`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='User account table';
