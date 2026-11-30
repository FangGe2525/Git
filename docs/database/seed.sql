-- ============================================================
-- 开发环境演示数据（密码均为 123456）
-- 生产环境请勿执行本脚本
-- ============================================================

USE `community_repair`;

-- admin      客服（CS）
-- worker1    维修工（WORKER），技能：电工
-- worker2    维修工（WORKER），技能：水工,木工
-- owner1     业主（OWNER），B3-1201
-- community1 社区工作人员（COMMUNITY）
INSERT INTO `users` (`username`, `password`, `real_name`, `role`, `phone`, `building`, `room`, `skill_tags`) VALUES
('admin',      '$2a$10$bEF5wHIET.3S1uuM925jNeAVrGCJZlCrSI6hXTxwL.TG.yVn/BC02', '张客服', 'CS',        '13800000001', NULL, NULL, NULL),
('community1', '$2a$10$bEF5wHIET.3S1uuM925jNeAVrGCJZlCrSI6hXTxwL.TG.yVn/BC02', '李社区', 'COMMUNITY', '13800000002', NULL, NULL, NULL),
('worker1',    '$2a$10$bEF5wHIET.3S1uuM925jNeAVrGCJZlCrSI6hXTxwL.TG.yVn/BC02', '王师傅', 'WORKER',    '13800000003', NULL, NULL, '电工'),
('worker2',    '$2a$10$bEF5wHIET.3S1uuM925jNeAVrGCJZlCrSI6hXTxwL.TG.yVn/BC02', '赵师傅', 'WORKER',    '13800000004', NULL, NULL, '水工,木工'),
('owner1',     '$2a$10$bEF5wHIET.3S1uuM925jNeAVrGCJZlCrSI6hXTxwL.TG.yVn/BC02', '陈业主', 'OWNER',     '13800000005', 'B3', '1201', NULL)
ON DUPLICATE KEY UPDATE `real_name` = VALUES(`real_name`);

-- 基础字典：楼栋 / 单元 / 工种 / 问题类型
INSERT IGNORE INTO `dict_items` (`type`, `value`, `sort_no`) VALUES
('BUILDING', 'B1', 1), ('BUILDING', 'B2', 2), ('BUILDING', 'B3', 3),
('UNIT', '1', 1), ('UNIT', '2', 2),
('CATEGORY', '水电', 1), ('CATEGORY', '电工', 2), ('CATEGORY', '木工', 3), ('CATEGORY', '瓦工', 4),
('CATEGORY', '电梯', 5), ('CATEGORY', '保洁', 6), ('CATEGORY', '安防', 7), ('CATEGORY', '其他', 99),
('PROBLEM_TYPE', '漏水', 1), ('PROBLEM_TYPE', '断电', 2), ('PROBLEM_TYPE', '堵塞', 3),
('PROBLEM_TYPE', '门窗损坏', 4), ('PROBLEM_TYPE', '电梯故障', 5), ('PROBLEM_TYPE', '照明', 6),
('PROBLEM_TYPE', '其他', 99);

INSERT IGNORE INTO `system_settings` (`setting_key`, `setting_value`) VALUES
('dispatch.autoEnabled', 'true'),
('ai.enabled', 'true');
