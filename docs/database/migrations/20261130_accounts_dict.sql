-- ============================================================
-- 账号与主数据增量迁移
-- 1) users 增加 status / unit，并为手机号加唯一索引（支持手机号登录）
-- 2) 新增 dict_items 通用字典（楼栋/单元/工种/问题类型）
-- 可重复执行；全新环境直接执行 schema.sql。
-- ============================================================

USE `community_repair`;

-- 1.1 users.status
SET @sql := (
    SELECT IF(COUNT(*) = 0,
        'ALTER TABLE `users` ADD COLUMN `status` ENUM(''ACTIVE'',''DISABLED'') NOT NULL DEFAULT ''ACTIVE'' COMMENT ''账号状态'' AFTER `role`',
        'SELECT ''users.status exists''')
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'users' AND COLUMN_NAME = 'status'
);
PREPARE s1 FROM @sql;
EXECUTE s1;
DEALLOCATE PREPARE s1;

-- 1.2 users.unit（业主房号绑定用）
SET @sql := (
    SELECT IF(COUNT(*) = 0,
        'ALTER TABLE `users` ADD COLUMN `unit` VARCHAR(20) DEFAULT NULL COMMENT ''单元'' AFTER `building`',
        'SELECT ''users.unit exists''')
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'users' AND COLUMN_NAME = 'unit'
);
PREPARE s2 FROM @sql;
EXECUTE s2;
DEALLOCATE PREPARE s2;

-- 1.3 手机号唯一索引（先确认没有重复手机号）
SET @sql := (
    SELECT IF(COUNT(*) = 0,
        'ALTER TABLE `users` ADD UNIQUE KEY `uk_users_phone` (`phone`)',
        'SELECT ''uk_users_phone exists''')
    FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'users' AND INDEX_NAME = 'uk_users_phone'
);
PREPARE s3 FROM @sql;
EXECUTE s3;
DEALLOCATE PREPARE s3;

-- 2. 通用字典
CREATE TABLE IF NOT EXISTS `dict_items` (
    `id`         BIGINT      NOT NULL AUTO_INCREMENT,
    `type`       VARCHAR(30) NOT NULL COMMENT 'BUILDING/UNIT/CATEGORY/PROBLEM_TYPE',
    `value`      VARCHAR(50) NOT NULL COMMENT '显示值与存储值',
    `sort_no`    INT         NOT NULL DEFAULT 0,
    `enabled`    TINYINT     NOT NULL DEFAULT 1,
    `created_at` DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_dict_type_value` (`type`, `value`),
    KEY `idx_dict_type` (`type`, `sort_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='通用字典';

-- 3. 初始字典（已存在则跳过）
INSERT IGNORE INTO `dict_items` (`type`, `value`, `sort_no`) VALUES
('BUILDING', 'B1', 1), ('BUILDING', 'B2', 2), ('BUILDING', 'B3', 3),
('UNIT', '1', 1), ('UNIT', '2', 2),
('CATEGORY', '水电', 1), ('CATEGORY', '电工', 2), ('CATEGORY', '木工', 3), ('CATEGORY', '瓦工', 4),
('CATEGORY', '电梯', 5), ('CATEGORY', '保洁', 6), ('CATEGORY', '安防', 7), ('CATEGORY', '其他', 99),
('PROBLEM_TYPE', '漏水', 1), ('PROBLEM_TYPE', '断电', 2), ('PROBLEM_TYPE', '堵塞', 3),
('PROBLEM_TYPE', '门窗损坏', 4), ('PROBLEM_TYPE', '电梯故障', 5), ('PROBLEM_TYPE', '照明', 6),
('PROBLEM_TYPE', '其他', 99);
