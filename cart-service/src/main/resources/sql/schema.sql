-- Cart Service Schema
-- Table: cart_item
-- Stores shopping cart items synced from Redis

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
