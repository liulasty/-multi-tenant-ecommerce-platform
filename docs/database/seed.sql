-- ============================================================================
-- Seed Data Script — Multi-Tenant E-Commerce Platform
-- ============================================================================
-- This script provides out-of-the-box demo data for MVP evaluation.
-- It is idempotent: safe to run multiple times without duplicate data.
--
-- Target: tenant_platform database
-- Dependencies: platform-schema.sql must be applied first
--
-- Contents:
--   1. Platform DB — demo tenant and datasource config, admin user table
--   2. Demo tenant DB — create schema, tables, and seed data
--      (admin user, categories, products)
-- ============================================================================

-- ============================================================================
-- Part 1: Platform Database Seeds
-- ============================================================================

USE tenant_platform;

-- --------------------------------------------------------------------------
-- 1a. Demo tenant
-- --------------------------------------------------------------------------
INSERT IGNORE INTO tenant_info (tenant_id, tenant_name, contact_name, contact_phone, contact_email, status, max_user_count, remark, create_time, update_time)
VALUES ('T001', 'Demo Merchant', 'Demo Admin', '13800138000', 'admin@demo-merchant.com', 1, 100, 'Demo tenant for MVP evaluation', NOW(), NOW());

-- --------------------------------------------------------------------------
-- 1b. Datasource configuration for the demo tenant
-- --------------------------------------------------------------------------
INSERT IGNORE INTO tenant_datasource_config (tenant_id, db_url, db_username, db_password, driver_class_name, max_pool_size, create_time, update_time)
VALUES ('T001', 'jdbc:mysql://localhost:3307/tenant_demo?useSSL=false&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true&characterEncoding=utf8mb4', 'root', 'root', 'com.mysql.cj.jdbc.Driver', 10, NOW(), NOW());

-- --------------------------------------------------------------------------
-- 1c. Admin user table + default admin account for platform datasource auth
--     (Required: login goes through the default datasource fallback path
--      before the tenant-specific datasource is dynamically registered)
-- --------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `user` (
    id              BIGINT          AUTO_INCREMENT PRIMARY KEY  COMMENT 'Primary key',
    username        VARCHAR(64)     NOT NULL                    COMMENT 'Username',
    password_hash   VARCHAR(256)    NOT NULL                    COMMENT 'BCrypt password hash',
    nick_name       VARCHAR(128)                                COMMENT 'Display nickname',
    avatar          VARCHAR(512)                                COMMENT 'Avatar URL',
    email           VARCHAR(128)                                COMMENT 'Email address',
    phone           VARCHAR(32)                                 COMMENT 'Phone number',
    status          TINYINT         NOT NULL DEFAULT 1          COMMENT '1=ENABLED, 0=DISABLED',
    need_change_pwd TINYINT(1)      NOT NULL DEFAULT 1          COMMENT '是否需要修改密码: 1=是, 0=否',
    last_login_time DATETIME                                    COMMENT 'Last login timestamp',
    create_time     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_username (username),
    INDEX idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Platform admin user table';

INSERT IGNORE INTO `user` (username, password_hash, nick_name, email, status, create_time, update_time)
VALUES ('admin', '$2b$10$YYM5W/THgHVlegnL0jVxP.XcLqAvqynzCGkphcU.Zpu3YGcap9Hga', 'Administrator', 'admin@platform.com', 1, NOW(), NOW());

-- ============================================================================
-- Part 2: Demo Tenant Database
-- ============================================================================

-- Create the demo tenant database (idempotent)
CREATE DATABASE IF NOT EXISTS tenant_demo
    DEFAULT CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE tenant_demo;

-- --------------------------------------------------------------------------
-- 2a. Tables (subset of tenant-template-schema.sql for MVP)
-- --------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `user` (
    id              BIGINT          AUTO_INCREMENT PRIMARY KEY  COMMENT 'Primary key',
    username        VARCHAR(64)     NOT NULL                    COMMENT 'Username',
    password_hash   VARCHAR(256)    NOT NULL                    COMMENT 'BCrypt password hash',
    nick_name       VARCHAR(128)                                COMMENT 'Display nickname',
    avatar          VARCHAR(512)                                COMMENT 'Avatar URL',
    email           VARCHAR(128)                                COMMENT 'Email address',
    phone           VARCHAR(32)                                 COMMENT 'Phone number',
    status          TINYINT         NOT NULL DEFAULT 1          COMMENT '1=ENABLED, 0=DISABLED',
    need_change_pwd TINYINT(1)      NOT NULL DEFAULT 1          COMMENT '是否需要修改密码: 1=是, 0=否',
    last_login_time DATETIME                                    COMMENT 'Last login timestamp',
    create_time     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_username (username),
    INDEX idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='User table';

CREATE TABLE IF NOT EXISTS `category` (
    id              BIGINT          AUTO_INCREMENT PRIMARY KEY  COMMENT 'Primary key',
    category_name   VARCHAR(128)    NOT NULL                    COMMENT 'Category name',
    parent_id       BIGINT          DEFAULT 0                   COMMENT 'Parent category ID (0 = root)',
    sort_order      INT             DEFAULT 0                   COMMENT 'Display sort order',
    create_time     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_parent (parent_id),
    INDEX idx_sort (sort_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Product category table';

CREATE TABLE IF NOT EXISTS `product` (
    id              BIGINT          AUTO_INCREMENT PRIMARY KEY  COMMENT 'Primary key',
    product_name    VARCHAR(256)    NOT NULL                    COMMENT 'Product name',
    description     TEXT                                        COMMENT 'Product description',
    category_id     BIGINT          DEFAULT 0                   COMMENT 'Category ID',
    price           DECIMAL(12,2)   NOT NULL DEFAULT 0.00       COMMENT 'Unit price',
    image_url       VARCHAR(512)                                COMMENT 'Product image URL',
    tags            VARCHAR(512)                                COMMENT 'Comma-separated tags',
    status          TINYINT         NOT NULL DEFAULT 1          COMMENT '0=DRAFT, 1=ENABLED, 2=DISABLED (default ENABLED for demo)',
    create_time     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_category (category_id),
    INDEX idx_status (status),
    INDEX idx_name (product_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Product table';

CREATE TABLE IF NOT EXISTS `inventory` (
    id              BIGINT          AUTO_INCREMENT PRIMARY KEY  COMMENT 'Primary key',
    product_id      BIGINT          NOT NULL                    COMMENT 'Product ID',
    total_stock     INT             NOT NULL DEFAULT 0          COMMENT 'Total stock quantity',
    locked_stock    INT             NOT NULL DEFAULT 0          COMMENT 'Locked (pending order) quantity',
    available_stock INT             NOT NULL DEFAULT 0          COMMENT 'Available (can be ordered) quantity',
    version         INT             NOT NULL DEFAULT 0          COMMENT 'Optimistic lock version',
    create_time     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_product (product_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Inventory table';

-- --------------------------------------------------------------------------
-- 2a. (continued) Order & cart tables — tenant_demo must match the full
--     tenant template (tenant-template-schema.sql), otherwise order creation
--     fails with 500 because the tables don't exist.
-- --------------------------------------------------------------------------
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

-- --------------------------------------------------------------------------
-- 2b. Seed: Admin user (password: admin123, BCrypt encoded)
-- --------------------------------------------------------------------------
INSERT IGNORE INTO `user` (username, password_hash, nick_name, email, status, create_time, update_time)
VALUES ('admin', '$2b$10$YYM5W/THgHVlegnL0jVxP.XcLqAvqynzCGkphcU.Zpu3YGcap9Hga', 'Administrator', 'admin@demo-merchant.com', 1, NOW(), NOW());

-- --------------------------------------------------------------------------
-- 2c. Seed: Product categories
-- --------------------------------------------------------------------------
INSERT IGNORE INTO `category` (id, category_name, parent_id, sort_order, create_time, update_time)
VALUES (1, 'Electronics', 0, 1, NOW(), NOW());

INSERT IGNORE INTO `category` (id, category_name, parent_id, sort_order, create_time, update_time)
VALUES (2, 'Clothing', 0, 2, NOW(), NOW());

INSERT IGNORE INTO `category` (id, category_name, parent_id, sort_order, create_time, update_time)
VALUES (3, 'Home & Garden', 0, 3, NOW(), NOW());

-- --------------------------------------------------------------------------
-- 2d. Seed: Demo products
-- --------------------------------------------------------------------------

-- Electronics products
INSERT IGNORE INTO `product` (id, product_name, description, category_id, price, image_url, tags, status, create_time, update_time)
VALUES (1001, 'Wireless Bluetooth Headphones', 'High-quality wireless headphones with noise cancellation, 30-hour battery life, and comfortable over-ear design.', 1, 299.00, '/images/headphones.jpg', 'electronics,audio,wireless', 1, NOW(), NOW());

INSERT IGNORE INTO `product` (id, product_name, description, category_id, price, image_url, tags, status, create_time, update_time)
VALUES (1002, 'Smart Watch Pro', 'Advanced smartwatch with heart-rate monitoring, GPS tracking, and 7-day battery life. Water-resistant to 50m.', 1, 459.00, '/images/smartwatch.jpg', 'electronics,wearable,fitness', 1, NOW(), NOW());

INSERT IGNORE INTO `product` (id, product_name, description, category_id, price, image_url, tags, status, create_time, update_time)
VALUES (1003, 'Portable Bluetooth Speaker', 'Compact waterproof speaker with 360-degree sound, 12-hour playtime, and built-in microphone.', 1, 89.00, '/images/speaker.jpg', 'electronics,audio,portable', 1, NOW(), NOW());

-- Clothing products
INSERT IGNORE INTO `product` (id, product_name, description, category_id, price, image_url, tags, status, create_time, update_time)
VALUES (2001, 'Classic Cotton T-Shirt', 'Premium 100% organic cotton t-shirt. Available in multiple colors. Machine washable.', 2, 29.99, '/images/tshirt.jpg', 'clothing,casual,cotton', 1, NOW(), NOW());

INSERT IGNORE INTO `product` (id, product_name, description, category_id, price, image_url, tags, status, create_time, update_time)
VALUES (2002, 'Slim Fit Denim Jeans', 'Modern slim-fit jeans made from stretch denim for all-day comfort. Five-pocket styling.', 2, 79.00, '/images/jeans.jpg', 'clothing,denim,casual', 1, NOW(), NOW());

-- --------------------------------------------------------------------------
-- 2e. Seed: Inventory for demo products
-- --------------------------------------------------------------------------
INSERT IGNORE INTO `inventory` (product_id, total_stock, locked_stock, available_stock, version, create_time, update_time)
VALUES (1001, 500, 0, 500, 0, NOW(), NOW());

INSERT IGNORE INTO `inventory` (product_id, total_stock, locked_stock, available_stock, version, create_time, update_time)
VALUES (1002, 200, 0, 200, 0, NOW(), NOW());

INSERT IGNORE INTO `inventory` (product_id, total_stock, locked_stock, available_stock, version, create_time, update_time)
VALUES (1003, 1000, 0, 1000, 0, NOW(), NOW());

INSERT IGNORE INTO `inventory` (product_id, total_stock, locked_stock, available_stock, version, create_time, update_time)
VALUES (2001, 5000, 0, 5000, 0, NOW(), NOW());

INSERT IGNORE INTO `inventory` (product_id, total_stock, locked_stock, available_stock, version, create_time, update_time)
VALUES (2002, 1500, 0, 1500, 0, NOW(), NOW());
