-- ============================================================
-- 自动派单 / AI 分类 / 二维码 相关增量
-- system_settings 保存可运行时切换的开关（自动派单、AI 分类）
-- 可重复执行
-- ============================================================

USE `community_repair`;

CREATE TABLE IF NOT EXISTS `system_settings` (
    `setting_key`   VARCHAR(64)  NOT NULL,
    `setting_value` VARCHAR(500) NOT NULL,
    `updated_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`setting_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='运行时可改的系统开关';

INSERT IGNORE INTO `system_settings` (`setting_key`, `setting_value`) VALUES
('dispatch.autoEnabled', 'true'),
('ai.enabled', 'true');
