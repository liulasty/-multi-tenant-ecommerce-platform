-- Order Service Schema
-- Table: orders
-- Stores order headers with lifecycle status tracking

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

-- Table: order_item
-- Stores line items for each order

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
