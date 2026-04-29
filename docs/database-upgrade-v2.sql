-- 见微 | 驾驶监管
-- 数据库升级脚本 v2
-- 目标：补齐通知中心、驾驶员电子档案、月度报告、安全画像、已读状态、文件上传等能力
-- 说明：在已执行 database_init.sql 的前提下运行本脚本

USE `jianwei_drive_supervision`;

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- =========================
-- 1. driver_profile 补字段
-- =========================
ALTER TABLE `driver_profile`
  ADD COLUMN IF NOT EXISTS `employee_id` VARCHAR(32) NOT NULL COMMENT '工号（前端 employeeId）' AFTER `created_by`,
  ADD COLUMN IF NOT EXISTS `license_type` VARCHAR(16) DEFAULT NULL COMMENT '准驾类型：A1/A2/B1/B2/C1' AFTER `license_no`,
  ADD COLUMN IF NOT EXISTS `score` DECIMAL(6,2) NOT NULL DEFAULT 100.00 COMMENT '当前综合安全分' AFTER `status`,
  ADD COLUMN IF NOT EXISTS `safety_rating` DECIMAL(3,1) NOT NULL DEFAULT 5.0 COMMENT '安全评级（前端 safetyRating）' AFTER `score`;

ALTER TABLE `driver_profile`
  ADD UNIQUE KEY `uk_employee_id` (`employee_id`);

-- =========================
-- 2. violation_record 补审核字段
-- =========================
ALTER TABLE `violation_record`
  ADD COLUMN IF NOT EXISTS `review_status` TINYINT NOT NULL DEFAULT 0 COMMENT '审核状态：0-待审核 1-已确认 2-已驳回' AFTER `status`,
  ADD COLUMN IF NOT EXISTS `review_by` BIGINT DEFAULT NULL COMMENT '审核管理员ID（sys_user.id）' AFTER `review_status`,
  ADD COLUMN IF NOT EXISTS `review_time` DATETIME DEFAULT NULL COMMENT '审核时间' AFTER `review_by`,
  ADD COLUMN IF NOT EXISTS `review_note` VARCHAR(255) DEFAULT NULL COMMENT '审核备注' AFTER `review_time`;

ALTER TABLE `violation_record`
  ADD KEY `idx_violation_review_status` (`review_status`),
  ADD CONSTRAINT `fk_violation_review_by` FOREIGN KEY (`review_by`) REFERENCES `sys_user`(`id`) ON DELETE SET NULL;

-- =========================
-- 3. 系统通知表
-- =========================
DROP TABLE IF EXISTS `sys_notification`;
CREATE TABLE `sys_notification` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `title` VARCHAR(128) NOT NULL COMMENT '消息标题',
  `content` TEXT NOT NULL COMMENT '消息内容',
  `type` VARCHAR(32) NOT NULL COMMENT '消息类型：notice/alert/policy/assessment/internal',
  `author_id` BIGINT DEFAULT NULL COMMENT '发布人ID（sys_user.id）',
  `author_name` VARCHAR(64) DEFAULT NULL COMMENT '发布人展示名称',
  `target_role` TINYINT DEFAULT NULL COMMENT '目标角色：NULL-全员 1-超级管理员 2-管理员 3-驾驶员',
  `target_user_id` BIGINT DEFAULT NULL COMMENT '指定接收用户ID，为空表示按角色群发',
  `is_pinned` TINYINT NOT NULL DEFAULT 0 COMMENT '是否置顶：0-否 1-是',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态：0-草稿 1-已发布 2-已撤回',
  `publish_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '发布时间',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除 1-已删除',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_notification_type` (`type`),
  KEY `idx_notification_target_role` (`target_role`),
  KEY `idx_notification_target_user_id` (`target_user_id`),
  KEY `idx_notification_publish_time` (`publish_time`),
  CONSTRAINT `fk_notification_author` FOREIGN KEY (`author_id`) REFERENCES `sys_user`(`id`) ON DELETE SET NULL,
  CONSTRAINT `fk_notification_target_user` FOREIGN KEY (`target_user_id`) REFERENCES `sys_user`(`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='系统通知消息表';

-- =========================
-- 4. 消息已读状态表
-- =========================
DROP TABLE IF EXISTS `sys_notification_read`;
CREATE TABLE `sys_notification_read` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `notification_id` BIGINT NOT NULL COMMENT '通知ID（sys_notification.id）',
  `user_id` BIGINT NOT NULL COMMENT '已读用户ID（sys_user.id）',
  `read_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '已读时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_notification_user` (`notification_id`, `user_id`),
  KEY `idx_notification_read_user` (`user_id`),
  CONSTRAINT `fk_notification_read_notification` FOREIGN KEY (`notification_id`) REFERENCES `sys_notification`(`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_notification_read_user` FOREIGN KEY (`user_id`) REFERENCES `sys_user`(`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='系统通知已读记录表';

-- =========================
-- 5. 驾驶员电子档案表
-- =========================
DROP TABLE IF EXISTS `driver_document`;
CREATE TABLE `driver_document` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `driver_id` BIGINT NOT NULL COMMENT '驾驶员ID（driver_profile.id）',
  `doc_type` VARCHAR(32) NOT NULL COMMENT '材料类型：id_card_front/id_card_back/license_main/license_sub/health_cert/contract',
  `doc_name` VARCHAR(64) NOT NULL COMMENT '材料展示名称',
  `file_url` VARCHAR(255) DEFAULT NULL COMMENT '文件地址',
  `upload_status` TINYINT NOT NULL DEFAULT 0 COMMENT '上传状态：0-待上传 1-已上传',
  `upload_time` DATETIME DEFAULT NULL COMMENT '上传时间',
  `remark` VARCHAR(255) DEFAULT NULL COMMENT '备注',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除 1-已删除',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_driver_doc_type` (`driver_id`, `doc_type`),
  CONSTRAINT `fk_driver_document_driver` FOREIGN KEY (`driver_id`) REFERENCES `driver_profile`(`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='驾驶员电子档案材料表';

-- =========================
-- 6. 驾驶员月度报告表
-- =========================
DROP TABLE IF EXISTS `driver_monthly_report`;
CREATE TABLE `driver_monthly_report` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `driver_id` BIGINT NOT NULL COMMENT '驾驶员ID（driver_profile.id）',
  `report_month` CHAR(7) NOT NULL COMMENT '报告月份，格式 yyyy.MM',
  `score` DECIMAL(6,2) DEFAULT NULL COMMENT '月度评分',
  `summary` VARCHAR(1000) DEFAULT NULL COMMENT '月报摘要',
  `report_json` JSON DEFAULT NULL COMMENT '报告详情JSON，便于前端直接渲染',
  `generate_status` TINYINT NOT NULL DEFAULT 0 COMMENT '生成状态：0-生成中 1-已完成 2-失败',
  `generate_time` DATETIME DEFAULT NULL COMMENT '生成时间',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除 1-已删除',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_driver_report_month` (`driver_id`, `report_month`),
  CONSTRAINT `fk_driver_monthly_report_driver` FOREIGN KEY (`driver_id`) REFERENCES `driver_profile`(`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='驾驶员月度安全报告表';

-- =========================
-- 7. 驾驶员安全画像表
-- =========================
DROP TABLE IF EXISTS `driver_safety_profile`;
CREATE TABLE `driver_safety_profile` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `driver_id` BIGINT NOT NULL COMMENT '驾驶员ID（driver_profile.id）',
  `profile_status` TINYINT NOT NULL DEFAULT 0 COMMENT '画像状态：0-生成中 1-已完成 2-失败',
  `profile_score` DECIMAL(6,2) DEFAULT NULL COMMENT '综合画像分',
  `risk_tags_json` JSON DEFAULT NULL COMMENT '风险标签JSON数组',
  `trend_json` JSON DEFAULT NULL COMMENT '趋势图JSON',
  `summary` VARCHAR(1000) DEFAULT NULL COMMENT '画像摘要',
  `last_calculated_time` DATETIME DEFAULT NULL COMMENT '最后计算时间',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除 1-已删除',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_driver_safety_profile` (`driver_id`),
  CONSTRAINT `fk_driver_safety_profile_driver` FOREIGN KEY (`driver_id`) REFERENCES `driver_profile`(`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='驾驶员安全画像汇总表';

-- =========================
-- 8. 文件上传记录表
-- =========================
DROP TABLE IF EXISTS `file_storage_record`;
CREATE TABLE `file_storage_record` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `biz_type` VARCHAR(32) NOT NULL COMMENT '业务类型：avatar/document/evidence/report/notification',
  `biz_id` BIGINT DEFAULT NULL COMMENT '业务主键ID',
  `file_name` VARCHAR(255) NOT NULL COMMENT '原始文件名',
  `file_url` VARCHAR(500) NOT NULL COMMENT '文件访问地址',
  `file_size` BIGINT DEFAULT NULL COMMENT '文件大小（字节）',
  `mime_type` VARCHAR(128) DEFAULT NULL COMMENT '文件类型',
  `upload_by` BIGINT DEFAULT NULL COMMENT '上传人ID（sys_user.id）',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除 1-已删除',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_file_storage_biz` (`biz_type`, `biz_id`),
  CONSTRAINT `fk_file_storage_upload_by` FOREIGN KEY (`upload_by`) REFERENCES `sys_user`(`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='统一文件上传记录表';

-- =========================
-- 9. 驾驶员消息推送/待办快照表（可用于首页聚合）
-- =========================
DROP TABLE IF EXISTS `driver_dashboard_snapshot`;
CREATE TABLE `driver_dashboard_snapshot` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `driver_id` BIGINT NOT NULL COMMENT '驾驶员ID（driver_profile.id）',
  `snapshot_date` DATE NOT NULL COMMENT '快照日期',
  `today_score` DECIMAL(6,2) DEFAULT NULL COMMENT '今日评分',
  `pending_violation_count` INT NOT NULL DEFAULT 0 COMMENT '待处理违规数',
  `unread_notification_count` INT NOT NULL DEFAULT 0 COMMENT '未读消息数',
  `online_status` TINYINT NOT NULL DEFAULT 0 COMMENT '是否在线：0-否 1-是',
  `extra_json` JSON DEFAULT NULL COMMENT '扩展快照信息',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_driver_snapshot_date` (`driver_id`, `snapshot_date`),
  CONSTRAINT `fk_driver_dashboard_snapshot_driver` FOREIGN KEY (`driver_id`) REFERENCES `driver_profile`(`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='驾驶员首页聚合快照表';

SET FOREIGN_KEY_CHECKS = 1;
