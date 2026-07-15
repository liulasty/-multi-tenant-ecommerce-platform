-- ============================================================================
-- Migration: V2026-07-15-001
-- Description: Add need_change_pwd column to user table
-- Applies to: All existing tenant databases
-- ============================================================================

ALTER TABLE `user`
    ADD COLUMN `need_change_pwd` TINYINT(1) NOT NULL DEFAULT 1
    COMMENT '是否需修改密码: 1=是, 0=否'
    AFTER `status`;

-- 对所有已有管理员账号保持默认值 1（强制首次登录改密）
-- 新租户通过 tenant-template-schema.sql 自动包含此列，无需此迁移
