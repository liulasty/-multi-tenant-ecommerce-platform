-- Tenant Platform Schema for MySQL 8.0
-- This script creates the platform-level tables for tenant administration.

CREATE TABLE IF NOT EXISTS tenant_info (
    id              BIGINT          AUTO_INCREMENT PRIMARY KEY  COMMENT 'Primary key',
    tenant_id       VARCHAR(64)     NOT NULL                    COMMENT 'Business tenant ID, used in X-Tenant-Id header',
    tenant_name     VARCHAR(128)    NOT NULL                    COMMENT 'Tenant display name',
    contact_name    VARCHAR(64)                                 COMMENT 'Contact person name',
    contact_phone   VARCHAR(32)                                 COMMENT 'Contact phone number',
    contact_email   VARCHAR(128)                                COMMENT 'Contact email address',
    status          TINYINT         NOT NULL DEFAULT 1          COMMENT '1=ENABLED, 0=DISABLED',
    expire_time     DATETIME                                    COMMENT 'Tenant expiration time',
    max_user_count  INT             DEFAULT 0                   COMMENT 'Maximum number of users',
    remark          VARCHAR(512)                                COMMENT 'Remarks',
    create_time     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'Creation time',
    update_time     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT 'Last update time',
    UNIQUE KEY uk_tenant_id (tenant_id),
    INDEX idx_status (status),
    INDEX idx_create_time (create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Tenant information table';

CREATE TABLE IF NOT EXISTS tenant_datasource_config (
    id              BIGINT          AUTO_INCREMENT PRIMARY KEY  COMMENT 'Primary key',
    tenant_id       VARCHAR(64)     NOT NULL                    COMMENT 'Business tenant ID',
    db_url          VARCHAR(512)    NOT NULL                    COMMENT 'Database JDBC URL',
    db_username     VARCHAR(128)    NOT NULL                    COMMENT 'Database username',
    db_password     VARCHAR(256)    NOT NULL                    COMMENT 'Database password',
    driver_class_name VARCHAR(256)  DEFAULT 'com.mysql.cj.jdbc.Driver' COMMENT 'JDBC driver class name',
    max_pool_size   INT             DEFAULT 10                  COMMENT 'HikariCP maximum pool size',
    create_time     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'Creation time',
    update_time     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT 'Last update time',
    UNIQUE KEY uk_ds_tenant_id (tenant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Tenant datasource configuration table';

CREATE TABLE IF NOT EXISTS tenant_feature_flag (
    id              BIGINT          AUTO_INCREMENT PRIMARY KEY  COMMENT 'Primary key',
    tenant_id       VARCHAR(64)     NOT NULL                    COMMENT 'Business tenant ID',
    feature_key     VARCHAR(128)    NOT NULL                    COMMENT 'Feature identifier, e.g. seckill, es_search, mq_async',
    enabled         TINYINT         NOT NULL DEFAULT 0          COMMENT 'Whether the feature is enabled (1=enabled, 0=disabled)',
    create_time     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'Creation time',
    update_time     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT 'Last update time',
    UNIQUE KEY uk_tenant_feature (tenant_id, feature_key),
    INDEX idx_tenant_id (tenant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Tenant feature flag table';

CREATE TABLE IF NOT EXISTS tenant_metrics (
    id              BIGINT          AUTO_INCREMENT PRIMARY KEY  COMMENT 'Primary key',
    tenant_id       VARCHAR(64)     NOT NULL                    COMMENT 'Business tenant ID',
    metrics_key     VARCHAR(128)    NOT NULL                    COMMENT 'Metric key, e.g. qps, connection_usage, cache_hit_rate',
    metrics_value   VARCHAR(256)    NOT NULL                    COMMENT 'Metric value',
    record_time     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'Record timestamp',
    INDEX idx_tenant_metric (tenant_id, metrics_key),
    INDEX idx_record_time (record_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Tenant metrics recording table';
