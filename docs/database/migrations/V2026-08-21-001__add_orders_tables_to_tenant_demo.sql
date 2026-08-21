-- ============================================================================
-- Migration: V2026-08-21-001
-- Description: Add orders / order_item / cart_item tables to tenant_demo (T001)
-- Applies to: 已存在的租户库（demo 租户由 seed.sql 引导，早期版本只建了
--             user/category/product/inventory，缺 order 链路 3 张表 → 下单 500）
-- Fix:        直接执行本脚本（幂等，CREATE TABLE IF NOT EXISTS）。
--             新租户经 tenant-admin 创建时自动使用 tenant-template-schema.sql
--             全量模板，无需本迁移。
-- ============================================================================

USE tenant_demo;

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

-- 其他已有租户库（如 tenant_T002 / tenant_T015）若同样缺表，把上面 USE tenant_demo
-- 改成对应库名后重跑即可；表结构与 tenant-template-schema.sql 完全一致。
