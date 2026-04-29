-- 见微 —— 基于深度学习的驾驶行为实时识别与可视化监管系统
-- 数据库最终版（包含外键约束，所有字段均已添加注释）
-- 字符集 utf8mb4，排序规则 utf8mb4_general_ci

CREATE DATABASE IF NOT EXISTS `jianwei_drive_supervision`
  DEFAULT CHARACTER SET utf8mb4
  COLLATE utf8mb4_general_ci;

USE `jianwei_drive_supervision`;

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;  -- 临时关闭外键检查，便于建表

-- =========================
-- 1. 用户与权限
-- =========================

DROP TABLE IF EXISTS `sys_user`;
CREATE TABLE `sys_user` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `username` VARCHAR(64) NOT NULL COMMENT '登录账号（唯一）',
  `password` VARCHAR(255) NOT NULL COMMENT '密码（BCrypt加密）',
  `role` TINYINT NOT NULL COMMENT '角色：1-超级管理员 2-管理员 3-驾驶员',
  `real_name` VARCHAR(64) DEFAULT NULL COMMENT '真实姓名',
  `email` VARCHAR(128) DEFAULT NULL COMMENT '电子邮箱',
  `phone` VARCHAR(32) DEFAULT NULL COMMENT '手机号码',
  `avatar_url` VARCHAR(255) DEFAULT NULL COMMENT '头像URL',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态：0-禁用 1-启用',
  `last_login_time` DATETIME DEFAULT NULL COMMENT '最后登录时间',
  `last_login_ip` VARCHAR(64) DEFAULT NULL COMMENT '最后登录IP',
  `remark` VARCHAR(255) DEFAULT NULL COMMENT '备注',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除 1-已删除',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_username` (`username`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='系统用户表';

DROP TABLE IF EXISTS `admin_register_apply`;
CREATE TABLE `admin_register_apply` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `email` VARCHAR(128) NOT NULL COMMENT '申请邮箱',
  `username` VARCHAR(64) NOT NULL COMMENT '申请的管理员账号',
  `password` VARCHAR(255) NOT NULL COMMENT '申请时填写的密码（明文或加密）',
  `purpose` VARCHAR(255) NOT NULL COMMENT '用途说明',
  `verify_code` VARCHAR(16) DEFAULT NULL COMMENT '邮箱验证码（可选）',
  `apply_status` TINYINT NOT NULL DEFAULT 0 COMMENT '审核状态：0-待审核 1-通过 2-拒绝',
  `review_by` BIGINT DEFAULT NULL COMMENT '审核人ID（关联sys_user.id）',
  `review_time` DATETIME DEFAULT NULL COMMENT '审核时间',
  `review_reason` VARCHAR(255) DEFAULT NULL COMMENT '审核说明',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除 1-已删除',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_apply_status` (`apply_status`),
  CONSTRAINT `fk_admin_apply_review_by` FOREIGN KEY (`review_by`) REFERENCES `sys_user`(`id`) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='管理员注册申请表';

-- =========================
-- 2. 驾驶员与车辆
-- =========================

DROP TABLE IF EXISTS `driver_profile`;
CREATE TABLE `driver_profile` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` BIGINT NOT NULL COMMENT '关联系统用户ID（sys_user.id，角色为驾驶员）',
  `created_by` BIGINT NOT NULL COMMENT '创建该驾驶员的管理员ID（sys_user.id，角色为管理员）',
  `employee_id` VARCHAR(32) NOT NULL COMMENT '工号（前端 employeeId）',
  `id_card_no` VARCHAR(32) NOT NULL COMMENT '身份证号（唯一）',
  `license_no` VARCHAR(64) DEFAULT NULL COMMENT '驾驶证号',
  `license_type` VARCHAR(16) DEFAULT NULL COMMENT '准驾类型：A1/A2/B1/B2/C1',
  `gender` TINYINT DEFAULT NULL COMMENT '性别：0-未知 1-男 2-女',
  `birth_date` DATE DEFAULT NULL COMMENT '出生日期',
  `address` VARCHAR(255) DEFAULT NULL COMMENT '家庭住址',
  `emergency_contact` VARCHAR(64) DEFAULT NULL COMMENT '紧急联系人',
  `emergency_phone` VARCHAR(32) DEFAULT NULL COMMENT '紧急联系电话',
  `hire_date` DATE DEFAULT NULL COMMENT '入职日期',
  `photo_url` VARCHAR(255) DEFAULT NULL COMMENT '证件照URL',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态：0-停用 1-在岗 2-休假',
  `score` DECIMAL(6,2) NOT NULL DEFAULT 100.00 COMMENT '当前综合安全分',
  `safety_rating` DECIMAL(3,1) NOT NULL DEFAULT 5.0 COMMENT '安全评级（前端 safetyRating）',
  `last_medical_check` DATE DEFAULT NULL COMMENT '最近体检日期',
  `last_login_time` DATETIME DEFAULT NULL COMMENT '最近登录时间（档案冗余）',
  `total_trips` INT NOT NULL DEFAULT 0 COMMENT '累计行程次数',
  `total_violations` INT NOT NULL DEFAULT 0 COMMENT '累计违规次数',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除 1-已删除',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_id` (`user_id`),
  UNIQUE KEY `uk_employee_id` (`employee_id`),
  UNIQUE KEY `uk_id_card_no` (`id_card_no`),
  KEY `idx_created_by` (`created_by`),
  CONSTRAINT `fk_driver_profile_user` FOREIGN KEY (`user_id`) REFERENCES `sys_user`(`id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_driver_created_by` FOREIGN KEY (`created_by`) REFERENCES `sys_user`(`id`) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='驾驶员档案表';

DROP TABLE IF EXISTS `vehicle_info`;
CREATE TABLE `vehicle_info` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `plate_no` VARCHAR(32) NOT NULL COMMENT '车牌号（唯一）',
  `vehicle_type` VARCHAR(64) DEFAULT NULL COMMENT '车辆类型（如：大型客车、危化品车）',
  `brand_model` VARCHAR(128) DEFAULT NULL COMMENT '品牌型号',
  `device_sn` VARCHAR(64) DEFAULT NULL COMMENT '车载设备序列号',
  `camera_channel_no` VARCHAR(64) DEFAULT NULL COMMENT '摄像头通道号',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态：0-停用 1-启用',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除 1-已删除',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_plate_no` (`plate_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='车辆信息表';

DROP TABLE IF EXISTS `driver_vehicle_bind`;
CREATE TABLE `driver_vehicle_bind` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `driver_id` BIGINT NOT NULL COMMENT '驾驶员ID（driver_profile.id）',
  `vehicle_id` BIGINT NOT NULL COMMENT '车辆ID（vehicle_info.id）',
  `bind_start_time` DATETIME NOT NULL COMMENT '绑定开始时间',
  `bind_end_time` DATETIME DEFAULT NULL COMMENT '绑定结束时间（NULL表示当前绑定）',
  `is_current` TINYINT NOT NULL DEFAULT 1 COMMENT '是否当前绑定：0-历史绑定 1-当前绑定',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除 1-已删除',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_driver_current` (`driver_id`, `is_current`),
  CONSTRAINT `fk_bind_driver` FOREIGN KEY (`driver_id`) REFERENCES `driver_profile`(`id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_bind_vehicle` FOREIGN KEY (`vehicle_id`) REFERENCES `vehicle_info`(`id`) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='驾驶员车辆绑定关系表';

DROP TABLE IF EXISTS `driver_document`;
CREATE TABLE `driver_document` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `driver_id` BIGINT NOT NULL COMMENT '驾驶员ID（driver_profile.id）',
  `doc_type` VARCHAR(32) NOT NULL COMMENT '材料类型：id_card_front/id_card_back/license_main/license_sub/health_cert/contract',
  `doc_name` VARCHAR(64) NOT NULL COMMENT '材料展示名称',
  `file_url` VARCHAR(255) DEFAULT NULL COMMENT '文件地址',
  `upload_status` TINYINT NOT NULL DEFAULT 0 COMMENT '上传状态：0-待上传 1-已上传',
  `upload_time` DATETIME DEFAULT NULL COMMENT '上传时间',
  `expire_date` DATE DEFAULT NULL COMMENT '证照到期日期',
  `remark` VARCHAR(255) DEFAULT NULL COMMENT '备注',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除 1-已删除',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_driver_doc_type` (`driver_id`, `doc_type`),
  CONSTRAINT `fk_driver_document_driver` FOREIGN KEY (`driver_id`) REFERENCES `driver_profile`(`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='驾驶员电子档案材料表';

DROP TABLE IF EXISTS `driver_safety_profile`;
CREATE TABLE `driver_safety_profile` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `driver_id` BIGINT NOT NULL COMMENT '驾驶员ID（driver_profile.id）',
  `profile_status` TINYINT NOT NULL DEFAULT 0 COMMENT '画像状态：0-生成中 1-已就绪 2-失败',
  `profile_score` DECIMAL(6,2) DEFAULT NULL COMMENT '画像综合分',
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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='驾驶员安全画像表';

-- =========================
-- 3. 驾驶行程（核心表）
-- =========================

DROP TABLE IF EXISTS `driving_session`;
CREATE TABLE `driving_session` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `driver_id` BIGINT NOT NULL COMMENT '驾驶员ID（driver_profile.id）',
  `vehicle_id` BIGINT DEFAULT NULL COMMENT '车辆ID（vehicle_info.id）',
  `start_time` DATETIME NOT NULL COMMENT '行程开始时间（点火）',
  `end_time` DATETIME DEFAULT NULL COMMENT '行程结束时间（熄火）',
  `duration_seconds` INT DEFAULT NULL COMMENT '行程总时长（秒）',
  `session_score` DECIMAL(6,2) DEFAULT NULL COMMENT '本次行程安全评分（0-100，根据扣分公式计算）',
  `violation_count` INT NOT NULL DEFAULT 0 COMMENT '本次行程违规次数',
  `emotion_abnormal_count` INT NOT NULL DEFAULT 0 COMMENT '本次行程负面情绪次数',
  `max_danger_level` TINYINT DEFAULT NULL COMMENT '本次行程最高危险等级（1-轻度 2-中度 3-严重 4-极严重）',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除 1-已删除',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_session_driver_time` (`driver_id`, `start_time`),
  CONSTRAINT `fk_session_driver` FOREIGN KEY (`driver_id`) REFERENCES `driver_profile`(`id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_session_vehicle` FOREIGN KEY (`vehicle_id`) REFERENCES `vehicle_info`(`id`) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='驾驶行程记录表';

-- =========================
-- 4. 实时监控流
-- =========================

DROP TABLE IF EXISTS `driver_location`;
CREATE TABLE `driver_location` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `driver_id` BIGINT NOT NULL COMMENT '驾驶员ID（driver_profile.id）',
  `vehicle_id` BIGINT DEFAULT NULL COMMENT '车辆ID（vehicle_info.id）',
  `longitude` DECIMAL(10,7) NOT NULL COMMENT '经度',
  `latitude` DECIMAL(10,7) NOT NULL COMMENT '纬度',
  `speed` DECIMAL(6,2) DEFAULT NULL COMMENT '速度 km/h',
  `location_time` DATETIME NOT NULL COMMENT '定位时间',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除 1-已删除',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_driver_location_time` (`driver_id`, `location_time`),
  CONSTRAINT `fk_driver_location_driver` FOREIGN KEY (`driver_id`) REFERENCES `driver_profile`(`id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_driver_location_vehicle` FOREIGN KEY (`vehicle_id`) REFERENCES `vehicle_info`(`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='驾驶员实时位置记录表';

DROP TABLE IF EXISTS `monitor_stream`;
CREATE TABLE `monitor_stream` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `driver_id` BIGINT NOT NULL COMMENT '驾驶员ID（driver_profile.id）',
  `vehicle_id` BIGINT DEFAULT NULL COMMENT '车辆ID（vehicle_info.id）',
  `stream_name` VARCHAR(64) NOT NULL COMMENT '视频流名称',
  `stream_url` VARCHAR(500) NOT NULL COMMENT '视频流地址（RTMP/FLV/HLS）',
  `stream_protocol` VARCHAR(32) DEFAULT 'flv' COMMENT '协议类型：flv/hls/webrtc/rtsp',
  `is_online` TINYINT NOT NULL DEFAULT 0 COMMENT '在线状态：0-离线 1-在线',
  `last_heartbeat_time` DATETIME DEFAULT NULL COMMENT '最后心跳时间',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除 1-已删除',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  CONSTRAINT `fk_stream_driver` FOREIGN KEY (`driver_id`) REFERENCES `driver_profile`(`id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_stream_vehicle` FOREIGN KEY (`vehicle_id`) REFERENCES `vehicle_info`(`id`) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='监控视频流配置表';

-- =========================
-- 5. 预警、违规、情绪（均关联行程）
-- =========================

DROP TABLE IF EXISTS `alert_record`;
CREATE TABLE `alert_record` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `driver_id` BIGINT NOT NULL COMMENT '驾驶员ID（driver_profile.id）',
  `vehicle_id` BIGINT DEFAULT NULL COMMENT '车辆ID（vehicle_info.id）',
  `stream_id` BIGINT DEFAULT NULL COMMENT '视频流ID（monitor_stream.id）',
  `session_id` BIGINT DEFAULT NULL COMMENT '所属行程ID（driving_session.id）',
  `behavior_type` VARCHAR(64) NOT NULL COMMENT '行为类型（PHONE/FATIGUE/SMOKE/ALCOHOL等）',
  `emotion_type` VARCHAR(32) DEFAULT NULL COMMENT '情绪类型（ANGRY/NEUTRAL/HAPPY等）',
  `danger_level` TINYINT NOT NULL COMMENT '危险等级：1-轻度 2-中度 3-严重 4-极严重',
  `confidence` DECIMAL(5,4) DEFAULT NULL COMMENT '识别置信度（0~1）',
  `start_time` DATETIME NOT NULL COMMENT '预警开始时间',
  `end_time` DATETIME DEFAULT NULL COMMENT '预警结束时间',
  `duration_seconds` INT DEFAULT NULL COMMENT '持续时长（秒）',
  `snapshot_url` VARCHAR(255) DEFAULT NULL COMMENT '预警时刻截图URL',
  `audio_warn_sent` TINYINT NOT NULL DEFAULT 0 COMMENT '语音预警是否已播报：0-否 1-是',
  `sms_warn_sent` TINYINT NOT NULL DEFAULT 0 COMMENT '短信预警是否已发送：0-否 1-是',
  `phone_warn_sent` TINYINT NOT NULL DEFAULT 0 COMMENT '电话预警是否已拨打：0-否 1-是',
  `process_status` TINYINT NOT NULL DEFAULT 0 COMMENT '处理状态：0-未处理 1-已处理',
  `process_note` VARCHAR(255) DEFAULT NULL COMMENT '处理备注',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除 1-已删除',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_alert_driver_time` (`driver_id`, `start_time`),
  CONSTRAINT `fk_alert_driver` FOREIGN KEY (`driver_id`) REFERENCES `driver_profile`(`id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_alert_vehicle` FOREIGN KEY (`vehicle_id`) REFERENCES `vehicle_info`(`id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_alert_stream` FOREIGN KEY (`stream_id`) REFERENCES `monitor_stream`(`id`) ON DELETE SET NULL,
  CONSTRAINT `fk_alert_session` FOREIGN KEY (`session_id`) REFERENCES `driving_session`(`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='实时预警记录表';

-- =========================
-- 违规记录表（已添加 confidence 字段，violation_code 改为 TINYINT 分类）
-- =========================
DROP TABLE IF EXISTS `violation_record`;
CREATE TABLE `violation_record` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `driver_id` BIGINT NOT NULL COMMENT '驾驶员ID（driver_profile.id）',
  `vehicle_id` BIGINT DEFAULT NULL COMMENT '车辆ID（vehicle_info.id）',
  `alert_id` BIGINT DEFAULT NULL COMMENT '来源预警记录ID（alert_record.id）',
  `session_id` BIGINT DEFAULT NULL COMMENT '所属行程ID（driving_session.id）',
  `violation_code` TINYINT NOT NULL COMMENT '违规大类：1-疲劳 2-分心 3-酒驾嫌疑',
  `violation_name` VARCHAR(128) NOT NULL COMMENT '违规详细描述（如：疲劳驾驶（闭眼超2秒））',
  `danger_level` TINYINT NOT NULL COMMENT '危险等级：1-轻度 2-中度 3-严重 4-极严重',
  `score_penalty` DECIMAL(6,2) NOT NULL DEFAULT 0.00 COMMENT '本次违规扣分值（按公式计算）',
  `occur_time` DATETIME NOT NULL COMMENT '违规发生时间',
  `duration_seconds` INT DEFAULT NULL COMMENT '违规持续时长（秒）',
  `specific_behavior` VARCHAR(64) DEFAULT NULL COMMENT '具体行为（如：闭眼、打哈欠、使用手机、抽烟、酒瓶）',
  `confidence` DECIMAL(5,4) DEFAULT NULL COMMENT '识别置信度（0~1）',
  `is_manual` TINYINT NOT NULL DEFAULT 0 COMMENT '是否人工录入：0-否 1-是',
  `manual_reason` VARCHAR(255) DEFAULT NULL COMMENT '人工录入说明',
  `evidence_snapshot_url` VARCHAR(255) DEFAULT NULL COMMENT '证据截图URL',
  `evidence_video_url` VARCHAR(255) DEFAULT NULL COMMENT '证据视频URL',
  `deduct_status` TINYINT NOT NULL DEFAULT 1 COMMENT '扣分状态：1-正常扣分 2-已核销不扣分',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '记录状态：1-有效 2-无效',
  `review_status` TINYINT NOT NULL DEFAULT 0 COMMENT '审核状态：0-待审核 1-已确认 2-已驳回',
  `review_by` BIGINT DEFAULT NULL COMMENT '审核管理员ID（sys_user.id）',
  `review_time` DATETIME DEFAULT NULL COMMENT '审核时间',
  `review_note` VARCHAR(255) DEFAULT NULL COMMENT '审核备注',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除 1-已删除',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_violation_driver_time` (`driver_id`, `occur_time`),
  KEY `idx_violation_review_status` (`review_status`),
  CONSTRAINT `fk_violation_driver` FOREIGN KEY (`driver_id`) REFERENCES `driver_profile`(`id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_violation_vehicle` FOREIGN KEY (`vehicle_id`) REFERENCES `vehicle_info`(`id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_violation_alert` FOREIGN KEY (`alert_id`) REFERENCES `alert_record`(`id`) ON DELETE SET NULL,
  CONSTRAINT `fk_violation_session` FOREIGN KEY (`session_id`) REFERENCES `driving_session`(`id`) ON DELETE SET NULL,
  CONSTRAINT `fk_violation_review_by` FOREIGN KEY (`review_by`) REFERENCES `sys_user`(`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='违规记录表';

DROP TABLE IF EXISTS `violation_appeal`;
CREATE TABLE `violation_appeal` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `violation_id` BIGINT NOT NULL COMMENT '违规记录ID（violation_record.id）',
  `driver_id` BIGINT NOT NULL COMMENT '驾驶员ID（driver_profile.id）',
  `appeal_reason` VARCHAR(500) NOT NULL COMMENT '核销申请理由',
  `appeal_status` TINYINT NOT NULL DEFAULT 0 COMMENT '申请状态：0-待审核 1-通过 2-拒绝',
  `review_by` BIGINT DEFAULT NULL COMMENT '审核管理员ID（sys_user.id）',
  `review_time` DATETIME DEFAULT NULL COMMENT '审核时间',
  `review_note` VARCHAR(255) DEFAULT NULL COMMENT '审核说明',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除 1-已删除',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  CONSTRAINT `fk_appeal_violation` FOREIGN KEY (`violation_id`) REFERENCES `violation_record`(`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_appeal_driver` FOREIGN KEY (`driver_id`) REFERENCES `driver_profile`(`id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_appeal_reviewer` FOREIGN KEY (`review_by`) REFERENCES `sys_user`(`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='违规核销申请表';

DROP TABLE IF EXISTS `emotion_record`;
CREATE TABLE `emotion_record` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `driver_id` BIGINT NOT NULL COMMENT '驾驶员ID（driver_profile.id）',
  `vehicle_id` BIGINT DEFAULT NULL COMMENT '车辆ID（vehicle_info.id）',
  `session_id` BIGINT DEFAULT NULL COMMENT '所属行程ID（driving_session.id）',
  `emotion_type` VARCHAR(32) NOT NULL COMMENT '情绪类型：ANGRY/NEUTRAL/HAPPY/SAD/FEAR/SURPRISE',
  `intensity` DECIMAL(5,4) DEFAULT NULL COMMENT '情绪强度（0~1）',
  `record_time` DATETIME NOT NULL COMMENT '情绪记录时间',
  `duration_seconds` INT DEFAULT NULL COMMENT '情绪持续时长（秒）',
  `trigger_phone_warn` TINYINT NOT NULL DEFAULT 0 COMMENT '是否触发电话预警（长时间愤怒）：0-否 1-是',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除 1-已删除',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_emotion_driver_time` (`driver_id`, `record_time`),
  CONSTRAINT `fk_emotion_driver` FOREIGN KEY (`driver_id`) REFERENCES `driver_profile`(`id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_emotion_vehicle` FOREIGN KEY (`vehicle_id`) REFERENCES `vehicle_info`(`id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_emotion_session` FOREIGN KEY (`session_id`) REFERENCES `driving_session`(`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='情绪记录表';

-- =========================
-- 6. 视频回放证据
-- =========================

DROP TABLE IF EXISTS `video_segment`;
CREATE TABLE `video_segment` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `driver_id` BIGINT NOT NULL COMMENT '驾驶员ID（driver_profile.id）',
  `vehicle_id` BIGINT DEFAULT NULL COMMENT '车辆ID（vehicle_info.id）',
  `stream_id` BIGINT DEFAULT NULL COMMENT '视频流ID（monitor_stream.id）',
  `segment_start_time` DATETIME NOT NULL COMMENT '片段开始时间',
  `segment_end_time` DATETIME NOT NULL COMMENT '片段结束时间',
  `duration_seconds` INT NOT NULL COMMENT '片段时长（秒）',
  `file_url` VARCHAR(255) NOT NULL COMMENT '视频文件URL',
  `file_size` BIGINT DEFAULT NULL COMMENT '文件大小（字节）',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除 1-已删除',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  CONSTRAINT `fk_video_driver` FOREIGN KEY (`driver_id`) REFERENCES `driver_profile`(`id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_video_vehicle` FOREIGN KEY (`vehicle_id`) REFERENCES `vehicle_info`(`id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_video_stream` FOREIGN KEY (`stream_id`) REFERENCES `monitor_stream`(`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='视频回放片段表';

DROP TABLE IF EXISTS `violation_snapshot`;
CREATE TABLE `violation_snapshot` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `violation_id` BIGINT NOT NULL COMMENT '违规记录ID（violation_record.id）',
  `snapshot_time` DATETIME NOT NULL COMMENT '截图时间',
  `snapshot_url` VARCHAR(255) NOT NULL COMMENT '截图URL',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除 1-已删除',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  CONSTRAINT `fk_snapshot_violation` FOREIGN KEY (`violation_id`) REFERENCES `violation_record`(`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='违规关键帧截图表';

-- =========================
-- 7. 月度报告（基于行程评分）
-- =========================

DROP TABLE IF EXISTS `monthly_report`;
CREATE TABLE `monthly_report` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `driver_id` BIGINT NOT NULL COMMENT '驾驶员ID（driver_profile.id）',
  `report_month` CHAR(7) NOT NULL COMMENT '报告月份，格式yyyy.MM',
  `report_title` VARCHAR(128) NOT NULL COMMENT '报告标题',
  `report_summary` TEXT COMMENT '报告摘要',
  `avg_session_score` DECIMAL(6,2) DEFAULT NULL COMMENT '当月行程平均分',
  `total_violations` INT DEFAULT 0 COMMENT '当月违规总数',
  `report_json` JSON DEFAULT NULL COMMENT '月报详情JSON',
  `pdf_url` VARCHAR(255) DEFAULT NULL COMMENT 'PDF文件URL',
  `generate_status` TINYINT NOT NULL DEFAULT 0 COMMENT '生成状态：0-待生成 1-已生成 2-生成失败',
  `push_status` TINYINT NOT NULL DEFAULT 0 COMMENT '推送状态：0-未推送 1-已推送',
  `generate_time` DATETIME DEFAULT NULL COMMENT '报告生成时间',
  `push_time` DATETIME DEFAULT NULL COMMENT '推送时间',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除 1-已删除',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_driver_month` (`driver_id`, `report_month`),
  CONSTRAINT `fk_report_driver` FOREIGN KEY (`driver_id`) REFERENCES `driver_profile`(`id`) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='月度报告表';

-- =========================
-- 8. 公告与操作日志
-- =========================

DROP TABLE IF EXISTS `announcement`;
CREATE TABLE `announcement` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `title` VARCHAR(128) NOT NULL COMMENT '消息标题',
  `content` TEXT NOT NULL COMMENT '消息内容',
  `type` VARCHAR(32) NOT NULL COMMENT '消息类型：notice/alert/policy/assessment/internal',
  `author_name` VARCHAR(64) DEFAULT NULL COMMENT '来源/作者展示名',
  `publisher_id` BIGINT DEFAULT NULL COMMENT '发布人ID（sys_user.id）',
  `target_role` TINYINT DEFAULT NULL COMMENT '目标角色：NULL-全员 1-超级管理员 2-管理员 3-驾驶员',
  `target_user_id` BIGINT DEFAULT NULL COMMENT '指定接收用户ID，为空表示群发',
  `is_pinned` TINYINT NOT NULL DEFAULT 0 COMMENT '是否置顶：0-否 1-是',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态：0-草稿 1-已发布 2-下线',
  `publish_time` DATETIME DEFAULT NULL COMMENT '发布时间',
  `read_count` INT NOT NULL DEFAULT 0 COMMENT '已读人数缓存值',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除 1-已删除',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_announcement_type` (`type`),
  KEY `idx_announcement_publish_time` (`publish_time`),
  CONSTRAINT `fk_announcement_publisher` FOREIGN KEY (`publisher_id`) REFERENCES `sys_user`(`id`) ON DELETE SET NULL,
  CONSTRAINT `fk_announcement_target_user` FOREIGN KEY (`target_user_id`) REFERENCES `sys_user`(`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='公告与系统消息表';

DROP TABLE IF EXISTS `announcement_read`;
CREATE TABLE `announcement_read` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `announcement_id` BIGINT NOT NULL COMMENT '消息ID（announcement.id）',
  `user_id` BIGINT NOT NULL COMMENT '用户ID（sys_user.id）',
  `read_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '阅读时间',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除 1-已删除',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_announcement_read` (`announcement_id`, `user_id`),
  CONSTRAINT `fk_read_announcement` FOREIGN KEY (`announcement_id`) REFERENCES `announcement`(`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_read_user` FOREIGN KEY (`user_id`) REFERENCES `sys_user`(`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='公告与系统消息已读记录表';

DROP TABLE IF EXISTS `operation_log`;
CREATE TABLE `operation_log` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `operator_id` BIGINT DEFAULT NULL COMMENT '操作人ID（sys_user.id）',
  `operator_name` VARCHAR(64) DEFAULT NULL COMMENT '操作人姓名（冗余）',
  `module_name` VARCHAR(64) NOT NULL COMMENT '模块名称',
  `operation_type` VARCHAR(64) NOT NULL COMMENT '操作类型：CREATE/UPDATE/DELETE/REVIEW/LOGIN等',
  `target_id` VARCHAR(64) DEFAULT NULL COMMENT '操作目标对象ID',
  `operation_desc` VARCHAR(255) DEFAULT NULL COMMENT '操作描述',
  `request_method` VARCHAR(16) DEFAULT NULL COMMENT 'HTTP请求方法',
  `request_uri` VARCHAR(255) DEFAULT NULL COMMENT '请求URI',
  `request_ip` VARCHAR(64) DEFAULT NULL COMMENT '请求IP',
  `cost_ms` INT DEFAULT NULL COMMENT '耗时（毫秒）',
  `result_status` TINYINT NOT NULL DEFAULT 1 COMMENT '操作结果：0-失败 1-成功',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除 1-已删除',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_log_operator_time` (`operator_id`, `create_time`),
  CONSTRAINT `fk_log_operator` FOREIGN KEY (`operator_id`) REFERENCES `sys_user`(`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='操作日志表';

-- =========================
-- 9. 初始化默认账号
-- =========================
-- 超级管理员 wcxt / 111（实际开发中密码应加密，这里仅为占位）
INSERT INTO `sys_user` (`username`, `password`, `role`, `real_name`, `status`, `remark`)
VALUES ('wcxt', '111', 1, '超级管理员', 1, '初始化账号');

SET FOREIGN_KEY_CHECKS = 1;