-- Product Service Schema
-- This schema is created per tenant database by the data source initializer.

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
