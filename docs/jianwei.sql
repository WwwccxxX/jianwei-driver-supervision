-- 见微项目。请在独立空库中执行，按外键依赖顺序创建表。
SET NAMES utf8mb4;

CREATE TABLE `fleet_report` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `admin_user_id` bigint(20) NOT NULL COMMENT '管理员用户ID',
  `report_date` datetime NOT NULL COMMENT '报告日期',
  `report_year` int(11) NOT NULL COMMENT '年份',
  `report_month` int(11) NOT NULL COMMENT '月份',
  `report_day` int(11) NOT NULL COMMENT '日期',
  `range_type` varchar(20) NOT NULL COMMENT 'day/week/month/year',
  `model_name` varchar(100) DEFAULT NULL COMMENT '模型名称',
  `report_title` varchar(255) NOT NULL COMMENT '报告标题',
  `risk_level` varchar(50) DEFAULT NULL COMMENT '风险等级',
  `report_score` decimal(10,2) DEFAULT NULL COMMENT '报告评分',
  `total_drivers` int(11) DEFAULT NULL COMMENT '覆盖驾驶员数',
  `total_violations` int(11) DEFAULT NULL COMMENT '违规总数',
  `report_markdown` longtext COMMENT '车队报告Markdown正文',
  `pdf_url` varchar(500) DEFAULT NULL COMMENT 'PDF地址',
  `deleted` tinyint(4) NOT NULL DEFAULT '0',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_admin_date` (`admin_user_id`,`report_year`,`report_month`,`report_day`),
  KEY `idx_admin_range` (`admin_user_id`,`range_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='车队安全报告';

CREATE TABLE `sys_user` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `username` varchar(64) NOT NULL COMMENT '登录账号（唯一）',
  `password` varchar(255) NOT NULL COMMENT '密码（BCrypt加密）',
  `role` tinyint(4) NOT NULL COMMENT '角色：1-超级管理员 2-管理员 3-驾驶员',
  `real_name` varchar(64) DEFAULT NULL COMMENT '真实姓名',
  `email` varchar(128) DEFAULT NULL COMMENT '电子邮箱',
  `phone` varchar(32) DEFAULT NULL COMMENT '手机号码',
  `avatar_url` varchar(255) DEFAULT NULL COMMENT '头像URL',
  `status` tinyint(4) NOT NULL DEFAULT '1' COMMENT '状态：0-禁用 1-启用',
  `is_online` tinyint(4) NOT NULL DEFAULT '0' COMMENT '站内在线状态：0-离线 1-在线',
  `last_login_time` datetime DEFAULT NULL COMMENT '最后登录时间',
  `last_login_ip` varchar(64) DEFAULT NULL COMMENT '最后登录IP',
  `remark` varchar(255) DEFAULT NULL COMMENT '备注',
  `deleted` tinyint(4) NOT NULL DEFAULT '0' COMMENT '逻辑删除：0-未删除 1-已删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_username` (`username`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='系统用户表';

CREATE TABLE `vehicle_info` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `plate_no` varchar(32) NOT NULL COMMENT '车牌号（唯一）',
  `vehicle_type` varchar(64) DEFAULT NULL COMMENT '车辆类型（如：大型客车、危化品车）',
  `brand_model` varchar(128) DEFAULT NULL COMMENT '品牌型号',
  `device_sn` varchar(64) DEFAULT NULL COMMENT '车载设备序列号',
  `camera_channel_no` varchar(64) DEFAULT NULL COMMENT '摄像头通道号',
  `status` tinyint(4) NOT NULL DEFAULT '1' COMMENT '状态：0-停用 1-启用',
  `deleted` tinyint(4) NOT NULL DEFAULT '0' COMMENT '逻辑删除：0-未删除 1-已删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_plate_no` (`plate_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='车辆信息表';

CREATE TABLE `admin_register_apply` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `contact_name` varchar(64) NOT NULL COMMENT '联系人姓名',
  `company_name` varchar(128) DEFAULT NULL COMMENT '企业名称',
  `email` varchar(128) NOT NULL COMMENT '申请邮箱',
  `username` varchar(64) NOT NULL COMMENT '申请的管理员账号',
  `password` varchar(255) NOT NULL COMMENT '申请时填写的密码（加密后存储）',
  `purpose` varchar(500) NOT NULL COMMENT '需求说明',
  `verify_code` varchar(16) DEFAULT NULL COMMENT '邮箱验证码',
  `apply_status` tinyint(4) NOT NULL DEFAULT '0' COMMENT '审核状态：0-待审核 1-通过 2-拒绝',
  `review_by` bigint(20) DEFAULT NULL COMMENT '审核人ID（关联sys_user.id）',
  `review_time` datetime DEFAULT NULL COMMENT '审核时间',
  `review_reason` varchar(255) DEFAULT NULL COMMENT '审核说明',
  `deleted` tinyint(4) NOT NULL DEFAULT '0' COMMENT '逻辑删除：0-未删除 1-已删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_apply_status` (`apply_status`),
  KEY `fk_admin_apply_review_by` (`review_by`),
  CONSTRAINT `fk_admin_apply_review_by` FOREIGN KEY (`review_by`) REFERENCES `sys_user` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='管理员注册申请表';

CREATE TABLE `ai_chat_session` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint(20) NOT NULL COMMENT '所属用户ID（sys_user.id）',
  `title` varchar(128) NOT NULL COMMENT '会话标题',
  `last_message_time` datetime DEFAULT NULL COMMENT '最后消息时间',
  `deleted` tinyint(4) NOT NULL DEFAULT '0' COMMENT '逻辑删除：0-未删除 1-已删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_ai_chat_session_user` (`user_id`,`last_message_time`),
  CONSTRAINT `fk_ai_chat_session_user` FOREIGN KEY (`user_id`) REFERENCES `sys_user` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='AI 对话会话表';

CREATE TABLE `announcement` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `title` varchar(128) NOT NULL COMMENT '公告标题',
  `content` text NOT NULL COMMENT '公告内容',
  `type` varchar(32) NOT NULL COMMENT '公告类型：notice/alert/policy/assessment/internal',
  `author_name` varchar(64) DEFAULT NULL COMMENT '来源/作者展示名',
  `publisher_id` bigint(20) DEFAULT NULL COMMENT '发布人ID（sys_user.id）',
  `is_pinned` tinyint(4) NOT NULL DEFAULT '0' COMMENT '是否置顶：0-否 1-是',
  `status` tinyint(4) NOT NULL DEFAULT '1' COMMENT '状态：0-草稿 1-已发布 2-下线',
  `publish_time` datetime DEFAULT NULL COMMENT '发布时间',
  `read_count` int(11) NOT NULL DEFAULT '0' COMMENT '阅读人数缓存值',
  `deleted` tinyint(4) NOT NULL DEFAULT '0' COMMENT '逻辑删除：0-未删除 1-已删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_announcement_type` (`type`),
  KEY `idx_announcement_publish_time` (`publish_time`),
  KEY `fk_announcement_publisher` (`publisher_id`),
  CONSTRAINT `fk_announcement_publisher` FOREIGN KEY (`publisher_id`) REFERENCES `sys_user` (`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='系统公告表';

CREATE TABLE `announcement_read` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `announcement_id` bigint(20) NOT NULL COMMENT '公告ID（announcement.id）',
  `user_id` bigint(20) NOT NULL COMMENT '已读用户ID（sys_user.id）',
  `read_time` datetime DEFAULT NULL COMMENT '阅读时间',
  `deleted` tinyint(4) NOT NULL DEFAULT '0' COMMENT '逻辑删除：0-未删除 1-已删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_announcement_read_user` (`announcement_id`,`user_id`),
  KEY `fk_announcement_read_user` (`user_id`),
  CONSTRAINT `fk_announcement_read_announcement` FOREIGN KEY (`announcement_id`) REFERENCES `announcement` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_announcement_read_user` FOREIGN KEY (`user_id`) REFERENCES `sys_user` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='公告已读记录表';

CREATE TABLE `driver_profile` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint(20) NOT NULL COMMENT '关联系统用户ID（sys_user.id，角色为驾驶员）',
  `created_by` bigint(20) NOT NULL COMMENT '创建该驾驶员的管理员ID（sys_user.id，角色为管理员）',
  `employee_id` varchar(32) NOT NULL COMMENT '工号（前端 employeeId）',
  `id_card_no` varchar(32) NOT NULL COMMENT '身份证号（唯一）',
  `license_no` varchar(64) DEFAULT NULL COMMENT '驾驶证号',
  `license_type` varchar(16) DEFAULT NULL COMMENT '准驾类型：A1/A2/B1/B2/C1',
  `gender` tinyint(4) DEFAULT NULL COMMENT '性别：0-未知 1-男 2-女',
  `birth_date` date DEFAULT NULL COMMENT '出生日期',
  `address` varchar(255) DEFAULT NULL COMMENT '家庭住址',
  `hire_date` date DEFAULT NULL COMMENT '入职日期',
  `photo_url` varchar(255) DEFAULT NULL COMMENT '证件照URL',
  `deleted` tinyint(4) NOT NULL DEFAULT '0' COMMENT '逻辑删除：0-未删除 1-已删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_id` (`user_id`),
  UNIQUE KEY `uk_employee_id` (`employee_id`),
  UNIQUE KEY `uk_id_card_no` (`id_card_no`),
  KEY `idx_created_by` (`created_by`),
  CONSTRAINT `fk_driver_created_by` FOREIGN KEY (`created_by`) REFERENCES `sys_user` (`id`),
  CONSTRAINT `fk_driver_profile_user` FOREIGN KEY (`user_id`) REFERENCES `sys_user` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='驾驶员档案表';

CREATE TABLE `driver_safety_profile` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `driver_id` bigint(20) NOT NULL COMMENT '驾驶员ID（driver_profile.id）',
  `profile_status` tinyint(4) NOT NULL DEFAULT '0' COMMENT '画像状态：0-生成中 1-已就绪 2-失败',
  `profile_score` decimal(6,2) DEFAULT NULL COMMENT '画像综合分',
  `risk_tags_json` json DEFAULT NULL COMMENT '风险标签JSON数组',
  `trend_json` json DEFAULT NULL COMMENT '趋势图JSON',
  `summary` varchar(1000) DEFAULT NULL COMMENT '画像摘要',
  `last_calculated_time` datetime DEFAULT NULL COMMENT '最后计算时间',
  `deleted` tinyint(4) NOT NULL DEFAULT '0' COMMENT '逻辑删除：0-未删除 1-已删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_driver_safety_profile` (`driver_id`),
  CONSTRAINT `fk_driver_safety_profile_driver` FOREIGN KEY (`driver_id`) REFERENCES `driver_profile` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='驾驶员安全画像表';

CREATE TABLE `driver_vehicle_bind` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `driver_id` bigint(20) NOT NULL COMMENT '驾驶员ID（driver_profile.id）',
  `vehicle_id` bigint(20) NOT NULL COMMENT '车辆ID（vehicle_info.id）',
  `bind_start_time` datetime NOT NULL COMMENT '绑定开始时间',
  `bind_end_time` datetime DEFAULT NULL COMMENT '绑定结束时间（NULL表示当前绑定）',
  `is_current` tinyint(4) NOT NULL DEFAULT '1' COMMENT '是否当前绑定：0-历史绑定 1-当前绑定',
  `deleted` tinyint(4) NOT NULL DEFAULT '0' COMMENT '逻辑删除：0-未删除 1-已删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_driver_current` (`driver_id`,`is_current`),
  KEY `fk_bind_vehicle` (`vehicle_id`),
  CONSTRAINT `fk_bind_driver` FOREIGN KEY (`driver_id`) REFERENCES `driver_profile` (`id`),
  CONSTRAINT `fk_bind_vehicle` FOREIGN KEY (`vehicle_id`) REFERENCES `vehicle_info` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='驾驶员车辆绑定关系表';

CREATE TABLE `driving_session` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `driver_id` bigint(20) NOT NULL COMMENT '驾驶员ID（driver_profile.id）',
  `vehicle_id` bigint(20) DEFAULT NULL COMMENT '车辆ID（vehicle_info.id）',
  `stream_online_status` tinyint(4) NOT NULL DEFAULT '0' COMMENT '本次行程流在线状态：0-离线 1-在线 2-中断',
  `inference_status` tinyint(4) NOT NULL DEFAULT '0' COMMENT '识别状态：0-异常/未运行 1-正常',
  `last_stream_heartbeat_time` datetime DEFAULT NULL COMMENT '本次行程视频流最后心跳时间',
  `start_time` datetime NOT NULL COMMENT '行程开始时间（点火）',
  `end_time` datetime DEFAULT NULL COMMENT '行程结束时间（熄火）',
  `duration_seconds` int(11) DEFAULT NULL COMMENT '行程总时长（秒）',
  `session_score` decimal(6,2) DEFAULT NULL COMMENT '本次行程安全评分（0-100，根据扣分公式计算）',
  `violation_count` int(11) NOT NULL DEFAULT '0' COMMENT '本次行程违规次数',
  `room_id` bigint(20) DEFAULT NULL COMMENT 'TRTC 房间号',
  `vod_file_id` varchar(128) DEFAULT NULL COMMENT '云点播文件ID',
  `recording_status` tinyint(4) DEFAULT '0' COMMENT '录制状态：0未录制 1录制中 2已生成',
  `deleted` tinyint(4) NOT NULL DEFAULT '0' COMMENT '逻辑删除：0-未删除 1-已删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_session_driver_time` (`driver_id`,`start_time`),
  KEY `fk_session_vehicle` (`vehicle_id`),
  CONSTRAINT `fk_session_driver` FOREIGN KEY (`driver_id`) REFERENCES `driver_profile` (`id`),
  CONSTRAINT `fk_session_vehicle` FOREIGN KEY (`vehicle_id`) REFERENCES `vehicle_info` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='驾驶行程记录表';

CREATE TABLE `monthly_report` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `driver_id` bigint(20) NOT NULL COMMENT '驾驶员ID（driver_profile.id）',
  `report_month` char(7) NOT NULL COMMENT '报告月份，格式yyyy.MM',
  `report_title` varchar(128) NOT NULL COMMENT '报告标题',
  `avg_session_score` decimal(6,2) DEFAULT NULL COMMENT '当月行程平均分',
  `total_violations` int(11) DEFAULT '0' COMMENT '当月违规总数',
  `report_markdown` longtext COMMENT '月报Markdown正文',
  `pdf_url` varchar(500) DEFAULT NULL COMMENT '月报PDF地址',
  `read_status` tinyint(4) NOT NULL DEFAULT '0' COMMENT '已读状态：0-未读 1-已读',
  `read_time` datetime DEFAULT NULL COMMENT '已读时间',
  `deleted` tinyint(4) NOT NULL DEFAULT '0' COMMENT '逻辑删除：0-未删除 1-已删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_driver_month` (`driver_id`,`report_month`),
  CONSTRAINT `fk_report_driver` FOREIGN KEY (`driver_id`) REFERENCES `driver_profile` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='月度报告主表';

CREATE TABLE `notification` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `title` varchar(128) NOT NULL COMMENT '通知标题',
  `content` text NOT NULL COMMENT '通知内容',
  `type` varchar(32) NOT NULL COMMENT '通知类型：notice/alert/policy/assessment/internal',
  `author_name` varchar(64) DEFAULT NULL COMMENT '来源/作者展示名',
  `publisher_id` bigint(20) DEFAULT NULL COMMENT '发送人ID（sys_user.id）',
  `target_user_id` bigint(20) NOT NULL COMMENT '接收用户ID（sys_user.id）',
  `is_pinned` tinyint(4) NOT NULL DEFAULT '0' COMMENT '是否置顶：0-否 1-是',
  `status` tinyint(4) NOT NULL DEFAULT '1' COMMENT '状态：0-草稿 1-已发送 2-撤回',
  `publish_time` datetime DEFAULT NULL COMMENT '发送时间',
  `deleted` tinyint(4) NOT NULL DEFAULT '0' COMMENT '逻辑删除：0-未删除 1-已删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_notification_user_time` (`target_user_id`,`publish_time`),
  KEY `fk_notification_publisher` (`publisher_id`),
  CONSTRAINT `fk_notification_publisher` FOREIGN KEY (`publisher_id`) REFERENCES `sys_user` (`id`) ON DELETE SET NULL,
  CONSTRAINT `fk_notification_target_user` FOREIGN KEY (`target_user_id`) REFERENCES `sys_user` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='个人通知表';

CREATE TABLE `notification_read` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `notification_id` bigint(20) NOT NULL COMMENT '通知ID（notification.id）',
  `user_id` bigint(20) NOT NULL COMMENT '用户ID（sys_user.id）',
  `read_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '阅读时间',
  `deleted` tinyint(4) NOT NULL DEFAULT '0' COMMENT '逻辑删除：0-未删除 1-已删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_notification_read` (`notification_id`,`user_id`),
  KEY `fk_notification_read_user` (`user_id`),
  CONSTRAINT `fk_notification_read_notification` FOREIGN KEY (`notification_id`) REFERENCES `notification` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_notification_read_user` FOREIGN KEY (`user_id`) REFERENCES `sys_user` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='通知已读记录表';

CREATE TABLE `video_segment` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `session_id` bigint(20) NOT NULL COMMENT '所属行程ID（driving_session.id）',
  `segment_start_time` datetime NOT NULL COMMENT '片段开始时间',
  `segment_end_time` datetime NOT NULL COMMENT '片段结束时间',
  `duration_seconds` int(11) NOT NULL COMMENT '片段时长（秒）',
  `file_url` varchar(255) NOT NULL COMMENT '视频文件URL',
  `file_size` bigint(20) DEFAULT NULL COMMENT '文件大小（字节）',
  `deleted` tinyint(4) NOT NULL DEFAULT '0' COMMENT '逻辑删除：0-未删除 1-已删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `fk_video_session` (`session_id`),
  CONSTRAINT `fk_video_session` FOREIGN KEY (`session_id`) REFERENCES `driving_session` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='视频回放片段表';

CREATE TABLE `violation_record` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `session_id` bigint(20) NOT NULL COMMENT '所属行程ID（driving_session.id）',
  `violation_type` tinyint(4) NOT NULL COMMENT '违规类型：1-疲劳 2-酒驾 3-危险情绪 4-分心',
  `violation_desc` varchar(255) DEFAULT NULL COMMENT '违规详细说明',
  `danger_level` tinyint(4) NOT NULL COMMENT '危险等级：1-轻度 2-中度 3-严重 4-极严重',
  `confidence` decimal(5,4) DEFAULT NULL COMMENT '识别置信度（0~1）',
  `start_time` datetime NOT NULL COMMENT '违规开始时间',
  `end_time` datetime DEFAULT NULL COMMENT '违规结束时间',
  `duration_seconds` int(11) DEFAULT NULL COMMENT '持续时长（秒）',
  `deleted` tinyint(4) NOT NULL DEFAULT '0' COMMENT '逻辑删除：0-未删除 1-已删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_violation_session_time` (`session_id`,`start_time`),
  CONSTRAINT `fk_violation_session` FOREIGN KEY (`session_id`) REFERENCES `driving_session` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='违规记录表';

CREATE TABLE `ai_chat_message` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `session_id` bigint(20) NOT NULL COMMENT '会话ID（ai_chat_session.id）',
  `role` varchar(16) NOT NULL COMMENT '消息角色：user/ai',
  `content` text NOT NULL COMMENT '消息内容',
  `deleted` tinyint(4) NOT NULL DEFAULT '0' COMMENT '逻辑删除：0-未删除 1-已删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_ai_chat_message_session` (`session_id`,`id`),
  CONSTRAINT `fk_ai_chat_message_session` FOREIGN KEY (`session_id`) REFERENCES `ai_chat_session` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='AI 对话消息表';

CREATE TABLE `driver_document` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `driver_id` bigint(20) NOT NULL COMMENT '驾驶员ID（driver_profile.id）',
  `doc_type` varchar(32) NOT NULL COMMENT '材料类型：id_card_front/id_card_back/license_main/license_sub/health_cert/contract',
  `doc_name` varchar(64) NOT NULL COMMENT '材料展示名称',
  `file_url` varchar(255) DEFAULT NULL COMMENT '文件地址',
  `upload_status` tinyint(4) NOT NULL DEFAULT '0' COMMENT '上传状态：0-待上传 1-已上传',
  `upload_time` datetime DEFAULT NULL COMMENT '上传时间',
  `expire_date` date DEFAULT NULL COMMENT '证照到期日期',
  `remark` varchar(255) DEFAULT NULL COMMENT '备注',
  `deleted` tinyint(4) NOT NULL DEFAULT '0' COMMENT '逻辑删除：0-未删除 1-已删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_driver_doc_type` (`driver_id`,`doc_type`),
  CONSTRAINT `fk_driver_document_driver` FOREIGN KEY (`driver_id`) REFERENCES `driver_profile` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='驾驶员电子档案材料表';

CREATE TABLE `violation_appeal` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `violation_id` bigint(20) NOT NULL COMMENT '违规记录ID（violation_record.id）',
  `driver_id` bigint(20) NOT NULL COMMENT '驾驶员ID（driver_profile.id）',
  `appeal_reason` varchar(500) NOT NULL COMMENT '核销申请理由',
  `appeal_status` tinyint(4) NOT NULL DEFAULT '0' COMMENT '申请状态：0-待审核 1-通过 2-拒绝',
  `review_by` bigint(20) DEFAULT NULL COMMENT '审核管理员ID（sys_user.id）',
  `review_time` datetime DEFAULT NULL COMMENT '审核时间',
  `review_note` varchar(255) DEFAULT NULL COMMENT '审核说明',
  `deleted` tinyint(4) NOT NULL DEFAULT '0' COMMENT '逻辑删除：0-未删除 1-已删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `fk_appeal_violation` (`violation_id`),
  KEY `fk_appeal_driver` (`driver_id`),
  KEY `fk_appeal_reviewer` (`review_by`),
  CONSTRAINT `fk_appeal_driver` FOREIGN KEY (`driver_id`) REFERENCES `driver_profile` (`id`),
  CONSTRAINT `fk_appeal_reviewer` FOREIGN KEY (`review_by`) REFERENCES `sys_user` (`id`) ON DELETE SET NULL,
  CONSTRAINT `fk_appeal_violation` FOREIGN KEY (`violation_id`) REFERENCES `violation_record` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='违规核销申请表';
