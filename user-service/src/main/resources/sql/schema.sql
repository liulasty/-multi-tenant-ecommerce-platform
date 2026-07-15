-- User Service Schema
-- Each tenant has an isolated database, so a simple unique index on (username) is sufficient.

CREATE TABLE IF NOT EXISTS `user` (
    `id`            BIGINT       NOT NULL AUTO_INCREMENT  COMMENT 'Primary key',
    `username`      VARCHAR(64)  NOT NULL                  COMMENT 'Login username (unique within tenant)',
    `password_hash` VARCHAR(256) NOT NULL                  COMMENT 'BCrypt hashed password',
    `phone`         VARCHAR(20)  DEFAULT NULL              COMMENT 'Phone number',
    `email`         VARCHAR(128) DEFAULT NULL              COMMENT 'Email address',
    `nick_name`     VARCHAR(64)  DEFAULT NULL              COMMENT 'Display nickname',
    `avatar`        VARCHAR(512) DEFAULT NULL              COMMENT 'Avatar URL',
    `status`        TINYINT      NOT NULL DEFAULT 1        COMMENT 'Status: 1=ENABLED, 0=DISABLED',
    `need_change_pwd` TINYINT(1) NOT NULL DEFAULT 1        COMMENT '是否需要修改密码: 1=是, 0=否',
    `last_login_time` DATETIME   DEFAULT NULL              COMMENT 'Last login timestamp',
    `create_time`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'Creation time',
    `update_time`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT 'Last update time',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_username` (`username`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='User account table';
