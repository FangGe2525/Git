-- ============================================================
-- P5 + P6 增量迁移：评价回访字段 + 站内通知表
-- 适用于已有数据的 community_repair 库，可重复执行。
-- 全新环境直接执行 docs/database/schema.sql 即可，无需本脚本。
-- ============================================================

USE `community_repair`;

-- 1) 站内通知表
CREATE TABLE IF NOT EXISTS `notifications` (
    `id`         BIGINT       NOT NULL AUTO_INCREMENT,
    `user_id`    BIGINT       NOT NULL COMMENT '接收人',
    `ticket_id`  BIGINT       DEFAULT NULL,
    `type`       VARCHAR(30)  NOT NULL COMMENT 'ASSIGNED/FINISHED/URGED…',
    `title`      VARCHAR(100) NOT NULL,
    `content`    VARCHAR(500) DEFAULT NULL,
    `read_at`    DATETIME     DEFAULT NULL COMMENT '为空表示未读',
    `created_at` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_notifications_user` (`user_id`, `read_at`, `created_at`),
    KEY `idx_notifications_ticket` (`ticket_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='站内通知';

-- 2) 评价表补充回访字段（MySQL 8.0 不支持 ADD COLUMN IF NOT EXISTS，用 information_schema 判断）
SET @add_follow_up := (
    SELECT IF(
        COUNT(*) = 0,
        'ALTER TABLE `reviews`
            ADD COLUMN `needs_follow_up` TINYINT NOT NULL DEFAULT 0 COMMENT ''低分需回访'' AFTER `comment`,
            ADD COLUMN `follow_up_by` BIGINT DEFAULT NULL COMMENT ''回访人'' AFTER `follow_up`,
            ADD COLUMN `follow_up_at` DATETIME DEFAULT NULL COMMENT ''回访时间'' AFTER `follow_up_by`,
            ADD KEY `idx_reviews_follow_up` (`needs_follow_up`, `created_at`)',
        'SELECT ''reviews follow-up columns already exist'''
    )
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'reviews' AND COLUMN_NAME = 'needs_follow_up'
);
PREPARE stmt FROM @add_follow_up;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
