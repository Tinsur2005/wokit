-- ============================================================
-- Wokit 工作助手 · 完整部署 SQL
-- MySQL 8.0+ / utf8mb4
--
-- 包含：全部表结构、系统配置、角色权限、默认任务分类、默认管理员
-- 默认管理员：admin / Wokit@123456
-- 首次登录后请立即修改密码
--
-- 执行方式：
--   mysql -uroot -p < sql/wokit.sql
-- ============================================================

CREATE DATABASE IF NOT EXISTS `wokit`
  DEFAULT CHARACTER SET utf8mb4
  COLLATE utf8mb4_0900_ai_ci;
USE `wokit`;

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ------------------------------------------------------------
-- 表结构
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sys_config` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `config_key` varchar(60) NOT NULL COMMENT '配置键',
  `config_value` varchar(500) DEFAULT NULL COMMENT '配置值',
  `description` varchar(200) DEFAULT NULL COMMENT '配置说明',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_config_key` (`config_key`)
) ENGINE=InnoDB AUTO_INCREMENT=9 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='系统配置表';

CREATE TABLE IF NOT EXISTS `sys_permission` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '权限ID',
  `parent_id` bigint NOT NULL DEFAULT '0' COMMENT '父权限ID，0为根',
  `name` varchar(50) NOT NULL COMMENT '权限名称',
  `type` tinyint NOT NULL COMMENT '类型（0：路由/目录，1：菜单，2：按钮）',
  `path` varchar(120) DEFAULT NULL COMMENT '路由地址',
  `permission_value` varchar(100) DEFAULT NULL COMMENT '按钮权限标识',
  `icon` varchar(50) DEFAULT NULL COMMENT '菜单图标名称',
  `sort` int NOT NULL DEFAULT '0' COMMENT '排序',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态（0：停用，1：启用）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_permission_parent` (`parent_id`),
  KEY `idx_permission_type` (`type`)
) ENGINE=InnoDB AUTO_INCREMENT=2904 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='系统权限表';

CREATE TABLE IF NOT EXISTS `sys_role` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '角色ID',
  `name` varchar(50) NOT NULL COMMENT '角色名称',
  `code` varchar(50) NOT NULL COMMENT '角色编码',
  `description` varchar(200) DEFAULT NULL COMMENT '角色描述',
  `built_in` tinyint NOT NULL DEFAULT '0' COMMENT '是否内置（0：否，1：是）',
  `sort` int NOT NULL DEFAULT '0' COMMENT '排序',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_role_code` (`code`)
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='系统角色表';

CREATE TABLE IF NOT EXISTS `sys_role_permission` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `role_id` bigint NOT NULL COMMENT '角色ID',
  `permission_id` bigint NOT NULL COMMENT '权限ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_role_permission` (`role_id`,`permission_id`),
  KEY `idx_role_permission_permission` (`permission_id`)
) ENGINE=InnoDB AUTO_INCREMENT=171 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='角色权限关联表';

CREATE TABLE IF NOT EXISTS `sys_user` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '用户ID',
  `name` varchar(50) NOT NULL COMMENT '登录账号',
  `password` varchar(60) NOT NULL COMMENT '密码哈希（BCrypt）',
  `real_name` varchar(50) DEFAULT NULL COMMENT '姓名',
  `phone` varchar(20) DEFAULT NULL COMMENT '手机号',
  `email` varchar(100) DEFAULT NULL COMMENT '邮箱',
  `avatar` varchar(255) DEFAULT NULL COMMENT '头像地址',
  `role` tinyint NOT NULL DEFAULT '0' COMMENT '角色（0：普通用户，1：管理员）',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态（0：停用，1：启用）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_user_name` (`name`)
) ENGINE=InnoDB AUTO_INCREMENT=17 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='平台用户表';

CREATE TABLE IF NOT EXISTS `sys_user_role` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `role_id` bigint NOT NULL COMMENT '角色ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_role` (`user_id`),
  KEY `idx_user_role_role` (`role_id`)
) ENGINE=InnoDB AUTO_INCREMENT=11 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户角色关联表';

CREATE TABLE IF NOT EXISTS `wokit_api_key` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `owner_user_id` bigint NOT NULL COMMENT '密钥所属用户ID',
  `app_name` varchar(60) NOT NULL COMMENT '应用名称',
  `platform` varchar(20) NOT NULL DEFAULT 'desktop' COMMENT '平台：desktop/mobile/server/other',
  `key_type` varchar(20) NOT NULL DEFAULT 'app' COMMENT '类型：app（App登录）/service（服务对接）',
  `access_key` varchar(80) NOT NULL COMMENT 'Access Key，公开应用标识',
  `secret_hash` char(64) NOT NULL COMMENT 'Secret Key 的 SHA-256 哈希',
  `secret_hint` varchar(20) DEFAULT NULL COMMENT 'Secret 掩码，仅用于页面展示',
  `secret_version` int NOT NULL DEFAULT '1' COMMENT 'Secret 版本，重置后递增',
  `scopes` varchar(300) DEFAULT NULL COMMENT '授权范围，逗号分隔',
  `ip_whitelist` varchar(300) DEFAULT NULL COMMENT 'IP 白名单，逗号分隔，为空表示不限制',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态（0：停用，1：启用）',
  `expires_at` datetime DEFAULT NULL COMMENT '过期时间，空表示长期有效',
  `last_used_at` datetime DEFAULT NULL COMMENT '最后使用时间',
  `last_used_ip` varchar(64) DEFAULT NULL COMMENT '最后使用IP',
  `remark` varchar(200) DEFAULT NULL COMMENT '备注',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_api_key_access_key` (`access_key`),
  KEY `idx_api_key_owner` (`owner_user_id`),
  KEY `idx_api_key_status` (`status`)
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='API Key 表';

CREATE TABLE IF NOT EXISTS `wokit_refresh_token` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `api_key_id` bigint DEFAULT NULL COMMENT '签发时使用的 API Key ID',
  `token_hash` char(64) NOT NULL COMMENT 'Refresh Token 的 SHA-256 哈希',
  `device_id` varchar(100) DEFAULT NULL COMMENT '设备标识',
  `device_name` varchar(100) DEFAULT NULL COMMENT '设备名称',
  `ip` varchar(64) DEFAULT NULL COMMENT '签发IP',
  `expires_at` datetime NOT NULL COMMENT '过期时间',
  `last_used_at` datetime DEFAULT NULL COMMENT '最后使用时间',
  `revoked_at` datetime DEFAULT NULL COMMENT '撤销时间，非空表示已失效',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_refresh_token_hash` (`token_hash`),
  KEY `idx_refresh_token_user` (`user_id`),
  KEY `idx_refresh_token_api_key` (`api_key_id`),
  KEY `idx_refresh_token_expires` (`expires_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='App 登录刷新令牌表';

CREATE TABLE IF NOT EXISTS `work_log` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '工时记录ID',
  `user_id` bigint NOT NULL COMMENT '所属用户ID',
  `work_date` date NOT NULL COMMENT '工作日期',
  `project` varchar(100) NOT NULL COMMENT '事项名称',
  `project_id` bigint DEFAULT NULL COMMENT '绑定项目ID',
  `content` varchar(500) DEFAULT NULL COMMENT '工作内容',
  `hours` decimal(5,1) NOT NULL DEFAULT '0.0' COMMENT '工时（小时）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_log_user_date` (`user_id`,`work_date`),
  KEY `idx_log_user_project` (`user_id`,`project_id`)
) ENGINE=InnoDB AUTO_INCREMENT=509 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='工时登记表';

CREATE TABLE IF NOT EXISTS `work_memo` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '备忘录ID',
  `user_id` bigint NOT NULL COMMENT '所属用户ID',
  `content` varchar(1000) NOT NULL COMMENT '备忘内容',
  `color` varchar(20) NOT NULL DEFAULT 'blue' COMMENT '卡片颜色标记',
  `pinned` tinyint NOT NULL DEFAULT '0' COMMENT '是否置顶（0：否，1：是）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_memo_user` (`user_id`)
) ENGINE=InnoDB AUTO_INCREMENT=605 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='备忘录表';

CREATE TABLE IF NOT EXISTS `work_project` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '项目ID',
  `user_id` bigint NOT NULL COMMENT '所属用户ID',
  `category_id` bigint NOT NULL COMMENT '分类ID',
  `name` varchar(60) NOT NULL COMMENT '项目名称',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '0规划中 1进行中 2维护中 3暂停 4已完成 5已取消',
  `status_changed_at` datetime DEFAULT NULL COMMENT '状态最近变更时间',
  `released_at` datetime DEFAULT NULL COMMENT '进入维护中/发布时间',
  `completed_at` datetime DEFAULT NULL COMMENT '完成时间',
  `archived_at` datetime DEFAULT NULL COMMENT '归档时间；非空即已归档',
  `archive_reason` varchar(200) DEFAULT NULL COMMENT '归档原因',
  `status_before_archive` tinyint DEFAULT NULL COMMENT '归档前状态，恢复时使用',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_project_user_name` (`user_id`,`name`),
  KEY `idx_project_user_category` (`user_id`,`category_id`),
  KEY `idx_project_user_archived_status` (`user_id`,`archived_at`,`status`)
) ENGINE=InnoDB AUTO_INCREMENT=205 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='项目表';

CREATE TABLE IF NOT EXISTS `work_project_category` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '分类ID',
  `user_id` bigint NOT NULL COMMENT '所属用户ID',
  `parent_id` bigint DEFAULT NULL COMMENT '父分类ID，空表示一级分类',
  `name` varchar(20) NOT NULL COMMENT '分类名称',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_project_category_user` (`user_id`),
  KEY `idx_project_category_user_name` (`user_id`,`name`),
  KEY `idx_project_category_parent` (`user_id`,`parent_id`)
) ENGINE=InnoDB AUTO_INCREMENT=105 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='项目分类表';

CREATE TABLE IF NOT EXISTS `work_sub_item` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '条目ID',
  `source_id` bigint NOT NULL COMMENT '订阅源ID',
  `user_id` bigint NOT NULL COMMENT '所属用户ID',
  `item_key` varchar(512) NOT NULL COMMENT 'RSS guid/link 或 MerinDocs path',
  `item_hash` char(40) NOT NULL COMMENT 'item_key SHA-1，用于唯一约束',
  `item_type` varchar(20) NOT NULL DEFAULT 'article' COMMENT 'article/doc/pdf',
  `title` varchar(500) DEFAULT NULL COMMENT '标题',
  `link` varchar(1000) DEFAULT NULL COMMENT '原文地址',
  `summary` text COMMENT '摘要',
  `content_html` longtext COMMENT '按需缓存的正文 HTML',
  `author` varchar(200) DEFAULT NULL COMMENT '作者',
  `cover_url` varchar(1000) DEFAULT NULL COMMENT '封面图',
  `category` varchar(200) DEFAULT NULL COMMENT '分类',
  `published_at` datetime DEFAULT NULL COMMENT '发布时间',
  `source_updated_at` datetime DEFAULT NULL COMMENT '来源更新时间',
  `content_hash` varchar(64) DEFAULT NULL COMMENT '内容哈希',
  `extra_json` text COMMENT 'TOC、上下篇、锁定/外链等扩展信息',
  `read_at` datetime DEFAULT NULL COMMENT '已读时间，空为未读',
  `has_update` tinyint NOT NULL DEFAULT '0' COMMENT '是否在已读后发生更新',
  `first_seen_at` datetime DEFAULT NULL COMMENT '首次发现时间',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sub_item_source_hash` (`source_id`,`item_hash`),
  KEY `idx_sub_item_source_update` (`source_id`,`source_updated_at`),
  KEY `idx_sub_item_source_read` (`source_id`,`read_at`,`source_updated_at`),
  KEY `idx_sub_item_user` (`user_id`,`read_at`)
) ENGINE=InnoDB AUTO_INCREMENT=237 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='订阅条目';

CREATE TABLE IF NOT EXISTS `work_sub_source` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '订阅源ID',
  `user_id` bigint NOT NULL COMMENT '所属用户ID',
  `source_type` tinyint NOT NULL COMMENT '1 RSS，2 MerinDocs',
  `name` varchar(100) NOT NULL COMMENT '订阅源名称',
  `url` varchar(1000) NOT NULL COMMENT '订阅地址或站点地址',
  `normalized_url` varchar(1000) NOT NULL COMMENT '规范化地址',
  `url_hash` char(40) NOT NULL COMMENT '规范化地址 SHA-1，用于唯一约束',
  `icon_url` varchar(1000) DEFAULT NULL COMMENT '图标地址',
  `meta_json` longtext COMMENT 'RSS 频道信息或 MerinDocs 站点信息',
  `catalog_json` longtext COMMENT 'MerinDocs 目录树与文档元数据',
  `etag` varchar(255) DEFAULT NULL COMMENT '上次抓取 ETag',
  `last_modified` varchar(100) DEFAULT NULL COMMENT '上次抓取 Last-Modified',
  `sync_status` tinyint NOT NULL DEFAULT '0' COMMENT '0 未同步，1 成功，2 失败',
  `last_sync_at` datetime DEFAULT NULL COMMENT '最近同步时间',
  `last_success_at` datetime DEFAULT NULL COMMENT '最近成功时间',
  `last_error` varchar(500) DEFAULT NULL COMMENT '最近失败原因',
  `sort_order` int NOT NULL DEFAULT '0' COMMENT '排序值',
  `enabled` tinyint NOT NULL DEFAULT '1' COMMENT '是否启用',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sub_source_user_url` (`user_id`,`url_hash`),
  KEY `idx_sub_source_user_type` (`user_id`,`source_type`,`sort_order`),
  KEY `idx_sub_source_sync` (`enabled`,`last_sync_at`)
) ENGINE=InnoDB AUTO_INCREMENT=6 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='订阅源';

CREATE TABLE IF NOT EXISTS `work_task` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '任务ID',
  `user_id` bigint NOT NULL COMMENT '所属用户ID',
  `title` varchar(100) NOT NULL COMMENT '任务标题',
  `description` varchar(500) DEFAULT NULL COMMENT '任务描述',
  `priority` tinyint NOT NULL DEFAULT '2' COMMENT '优先级（0：紧急，1：重要，2：普通，3：低优先级）',
  `start_time` datetime NOT NULL COMMENT '开始时间',
  `deadline` datetime NOT NULL COMMENT '截止时间',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '任务状态（0：待处理，1：进行中，2：阻塞中，3：已完成）',
  `task_kind` tinyint NOT NULL DEFAULT '0' COMMENT '任务类型：0普通任务 1项目任务',
  `project_id` bigint DEFAULT NULL COMMENT '绑定项目ID',
  `task_category_id` bigint DEFAULT NULL COMMENT '项目任务分类ID，创建后不可修改',
  `completed_at` datetime DEFAULT NULL COMMENT '实际完成时间',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_task_user_deadline` (`user_id`,`deadline`),
  KEY `idx_task_user_status` (`user_id`,`status`),
  KEY `idx_task_user_project` (`user_id`,`project_id`),
  KEY `idx_task_project_kind_status` (`user_id`,`project_id`,`task_kind`,`status`),
  KEY `idx_task_project_category` (`project_id`,`task_category_id`),
  KEY `idx_task_completed_at` (`user_id`,`completed_at`)
) ENGINE=InnoDB AUTO_INCREMENT=311 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='每日任务表';

CREATE TABLE IF NOT EXISTS `work_task_category` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '分类ID',
  `name` varchar(30) NOT NULL COMMENT '分类名称',
  `color` varchar(20) NOT NULL DEFAULT '#1677ff' COMMENT '标签颜色',
  `sort` int NOT NULL DEFAULT '0' COMMENT '排序值，越小越靠前',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_task_category_name` (`name`)
) ENGINE=InnoDB AUTO_INCREMENT=41 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='项目任务分类';

CREATE TABLE IF NOT EXISTS `work_timer` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '计时ID',
  `user_id` bigint NOT NULL COMMENT '所属用户ID',
  `name` varchar(30) NOT NULL COMMENT '计时名称',
  `mode` varchar(20) NOT NULL COMMENT '模式（countdown_day：倒数日，countup_day：正数日，precise：精准倒计时）',
  `target_time` datetime NOT NULL COMMENT '目标时间（日期模式为当天零点，精准模式精确到分钟）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_timer_user` (`user_id`)
) ENGINE=InnoDB AUTO_INCREMENT=704 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='计时表';

CREATE TABLE IF NOT EXISTS `work_weekly` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '周报记录ID',
  `user_id` bigint NOT NULL COMMENT '所属用户ID',
  `week_start` date NOT NULL COMMENT '周起始日期（周一）',
  `week_end` date NOT NULL COMMENT '周结束日期（周日）',
  `project_id` bigint DEFAULT NULL COMMENT '绑定项目ID',
  `task_title` varchar(100) DEFAULT NULL COMMENT '任务标题',
  `task_content` varchar(500) NOT NULL COMMENT '任务内容',
  `task_result` varchar(500) DEFAULT NULL COMMENT '任务结果',
  `resolved_problem` varchar(500) DEFAULT NULL COMMENT '已解决问题及解决方式',
  `problem` varchar(500) DEFAULT NULL COMMENT '存在的问题',
  `output` varchar(500) DEFAULT NULL COMMENT '产出',
  `extra` varchar(500) DEFAULT NULL COMMENT '其他补充',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_weekly_user_week` (`user_id`,`week_start`),
  KEY `idx_weekly_user_project` (`user_id`,`project_id`)
) ENGINE=InnoDB AUTO_INCREMENT=406 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='周报记录表';
-- ------------------------------------------------------------
-- 默认管理员
-- ------------------------------------------------------------
INSERT IGNORE INTO `sys_user`
(`id`, `name`, `password`, `real_name`, `phone`, `email`, `avatar`, `role`, `status`, `create_time`, `update_time`)
VALUES
(1, 'admin', '$2a$10$Y07wqL45vNXs6ZOczSdqT.FB//INbSwpsxpNBYLjajXeeV9cVa2R.', '管理员', NULL, NULL, NULL, 1, 1, NOW(), NOW());

-- ------------------------------------------------------------
-- 系统配置、角色、权限与基础字典
-- ------------------------------------------------------------
INSERT  IGNORE INTO `sys_config` (`id`, `config_key`, `config_value`, `description`, `update_time`) VALUES (1,'system_name','Wokit','系统名称，显示在工作台与系统设置左上角','2026-11-26 14:57:29');
INSERT  IGNORE INTO `sys_config` (`id`, `config_key`, `config_value`, `description`, `update_time`) VALUES (2,'system_sub_name','工作助手','系统副标题，显示在系统名称下方','2026-11-26 14:57:29');
INSERT  IGNORE INTO `sys_config` (`id`, `config_key`, `config_value`, `description`, `update_time`) VALUES (3,'browser_title','Wokit 工作助手','浏览器标题后缀','2026-11-26 14:57:29');
INSERT  IGNORE INTO `sys_config` (`id`, `config_key`, `config_value`, `description`, `update_time`) VALUES (4,'login_hint','使用平台账号进入工作台','登录页账号表单说明','2026-11-26 14:57:29');
INSERT  IGNORE INTO `sys_config` (`id`, `config_key`, `config_value`, `description`, `update_time`) VALUES (5,'task_default_start_time','09:30','新建任务默认开始时间，仅保存时分，不包含日期','2026-11-26 14:57:29');
INSERT  IGNORE INTO `sys_config` (`id`, `config_key`, `config_value`, `description`, `update_time`) VALUES (6,'task_default_end_time','18:30','新建任务默认截止时间，仅保存时分，不包含日期','2026-11-26 14:57:29');
INSERT  IGNORE INTO `sys_role` (`id`, `name`, `code`, `description`, `built_in`, `sort`, `create_time`, `update_time`) VALUES (1,'管理员','admin','拥有工作台与系统设置的全部权限',1,1,'2026-11-25 10:29:11','2026-11-25 10:29:11');
INSERT  IGNORE INTO `sys_role` (`id`, `name`, `code`, `description`, `built_in`, `sort`, `create_time`, `update_time`) VALUES (2,'普通用户','user','可使用工作台全部业务功能，不能进入系统设置',1,2,'2026-11-25 10:29:11','2026-11-25 10:29:11');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (100,0,'工作台',0,'/',NULL,'HomeFilled',10,1,'2026-11-25 10:29:11','2026-11-25 10:29:11');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (101,100,'首页',1,'/dashboard',NULL,'HomeFilled',1,1,'2026-11-25 10:29:11','2026-11-25 10:29:11');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (102,100,'每日任务',1,'/tasks',NULL,'Calendar',2,1,'2026-11-25 10:29:11','2026-11-25 10:29:11');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (103,100,'周报记录',1,'/weeklies',NULL,'DocumentChecked',3,1,'2026-11-25 10:29:11','2026-11-25 10:29:11');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (104,100,'备忘录',1,'/memos',NULL,'Memo',4,1,'2026-11-25 10:29:11','2026-11-25 10:29:11');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (105,100,'工时登记',1,'/worklogs',NULL,'Timer',5,1,'2026-11-25 10:29:11','2026-11-25 10:29:11');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (106,100,'计时',1,'/timers',NULL,'AlarmClock',6,1,'2026-11-25 10:29:11','2026-11-25 10:29:11');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (107,100,'项目管理',1,'/projects',NULL,'FolderOpened',7,1,'2026-11-25 10:29:11','2026-11-25 10:29:11');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (109,100,'订阅',1,'/subscriptions',NULL,'Reading',8,1,'2026-11-27 14:12:03','2026-11-27 14:12:03');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (200,0,'系统设置',0,'/settings',NULL,'Setting',20,1,'2026-11-25 10:29:11','2026-11-26 10:51:53');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (201,200,'系统信息',1,'/settings/general',NULL,'Setting',1,1,'2026-11-25 10:29:11','2026-11-25 10:29:11');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (202,200,'用户管理',1,'/settings/users',NULL,'User',2,1,'2026-11-25 10:29:11','2026-11-25 10:29:11');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (203,200,'角色管理',1,'/settings/roles',NULL,'Avatar',4,1,'2026-11-25 10:29:11','2026-11-26 15:09:55');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (204,200,'权限管理',1,'/settings/permissions',NULL,'Lock',5,1,'2026-11-25 10:29:11','2026-11-26 15:09:55');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (205,200,'API Key',1,'/settings/api-keys',NULL,'Key',6,1,'2026-11-26 10:20:13','2026-11-26 15:09:55');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (206,200,'接口文档',1,'/settings/api-docs',NULL,'Document',7,1,'2026-11-26 10:20:13','2026-11-26 15:09:55');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (207,200,'任务分类',1,'/settings/task-categories',NULL,'CollectionTag',3,1,'2026-11-26 14:43:17','2026-11-26 15:09:55');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (1101,102,'新增任务',2,NULL,'task:add',NULL,1,1,'2026-11-25 10:29:11','2026-11-25 10:29:11');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (1102,102,'编辑任务',2,NULL,'task:edit',NULL,2,1,'2026-11-25 10:29:11','2026-11-25 10:29:11');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (1103,102,'删除任务',2,NULL,'task:delete',NULL,3,1,'2026-11-25 10:29:11','2026-11-25 10:29:11');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (1104,102,'切换完成状态',2,NULL,'task:toggle',NULL,4,1,'2026-11-25 10:29:11','2026-11-25 10:29:11');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (1201,103,'新增周报',2,NULL,'weekly:add',NULL,1,1,'2026-11-25 10:29:11','2026-11-25 10:29:11');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (1202,103,'编辑周报',2,NULL,'weekly:edit',NULL,2,1,'2026-11-25 10:29:11','2026-11-25 10:29:11');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (1203,103,'删除周报',2,NULL,'weekly:delete',NULL,3,1,'2026-11-25 10:29:11','2026-11-25 10:29:11');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (1204,103,'导出周报',2,NULL,'weekly:export',NULL,4,1,'2026-11-25 10:29:11','2026-11-25 10:29:11');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (1301,104,'新建备忘',2,NULL,'memo:add',NULL,1,1,'2026-11-25 10:29:11','2026-11-25 10:29:11');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (1302,104,'编辑备忘',2,NULL,'memo:edit',NULL,2,1,'2026-11-25 10:29:11','2026-11-25 10:29:11');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (1303,104,'删除备忘',2,NULL,'memo:delete',NULL,3,1,'2026-11-25 10:29:11','2026-11-25 10:29:11');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (1304,104,'置顶备忘',2,NULL,'memo:pin',NULL,4,1,'2026-11-25 10:29:11','2026-11-25 10:29:11');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (1401,105,'登记工时',2,NULL,'worklog:add',NULL,1,1,'2026-11-25 10:29:11','2026-11-25 10:29:11');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (1402,105,'编辑工时',2,NULL,'worklog:edit',NULL,2,1,'2026-11-25 10:29:11','2026-11-25 10:29:11');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (1403,105,'删除工时',2,NULL,'worklog:delete',NULL,3,1,'2026-11-25 10:29:11','2026-11-25 10:29:11');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (1404,105,'查询工时',2,NULL,'worklog:search',NULL,4,1,'2026-11-25 10:29:11','2026-11-25 10:29:11');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (1501,106,'新建计时',2,NULL,'timer:add',NULL,1,1,'2026-11-25 10:29:11','2026-11-25 10:29:11');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (1502,106,'编辑计时',2,NULL,'timer:edit',NULL,2,1,'2026-11-25 10:29:11','2026-11-25 10:29:11');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (1503,106,'删除计时',2,NULL,'timer:delete',NULL,3,1,'2026-11-25 10:29:11','2026-11-25 10:29:11');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (1601,107,'新建项目',2,NULL,'project:add',NULL,1,1,'2026-11-25 10:29:11','2026-11-25 10:29:11');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (1602,107,'编辑项目',2,NULL,'project:edit',NULL,2,1,'2026-11-25 10:29:11','2026-11-25 10:29:11');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (1603,107,'删除项目',2,NULL,'project:delete',NULL,3,1,'2026-11-25 10:29:11','2026-11-25 10:29:11');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (1604,107,'新建分类',2,NULL,'project:category:add',NULL,4,1,'2026-11-25 10:29:11','2026-11-25 10:29:11');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (1605,107,'编辑分类',2,NULL,'project:category:edit',NULL,5,1,'2026-11-25 10:29:11','2026-11-25 10:29:11');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (1606,107,'删除分类',2,NULL,'project:category:delete',NULL,6,1,'2026-11-25 10:29:11','2026-11-25 10:29:11');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (1607,107,'归档项目',2,NULL,'project:archive',NULL,7,1,'2026-11-26 14:43:17','2026-11-26 15:09:55');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (1608,107,'恢复项目',2,NULL,'project:restore',NULL,8,1,'2026-11-26 14:43:17','2026-11-26 15:09:55');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (1609,107,'修改项目状态',2,NULL,'project:status',NULL,9,1,'2026-11-26 15:09:48','2026-11-26 15:09:55');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (2101,202,'添加用户',2,NULL,'user:add',NULL,1,1,'2026-11-25 10:29:11','2026-11-25 10:29:11');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (2102,202,'编辑用户',2,NULL,'user:edit',NULL,2,1,'2026-11-25 10:29:11','2026-11-25 10:29:11');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (2103,202,'删除用户',2,NULL,'user:delete',NULL,3,1,'2026-11-25 10:29:11','2026-11-25 10:29:11');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (2104,202,'启用停用用户',2,NULL,'user:status',NULL,4,1,'2026-11-25 10:29:11','2026-11-25 10:29:11');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (2201,203,'添加角色',2,NULL,'role:add',NULL,1,1,'2026-11-25 10:29:11','2026-11-25 10:29:11');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (2202,203,'编辑角色',2,NULL,'role:edit',NULL,2,1,'2026-11-25 10:29:11','2026-11-25 10:29:11');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (2203,203,'删除角色',2,NULL,'role:delete',NULL,3,1,'2026-11-25 10:29:11','2026-11-25 10:29:11');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (2204,203,'分配权限',2,NULL,'role:assign',NULL,4,1,'2026-11-25 10:29:11','2026-11-25 10:29:11');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (2301,204,'添加权限',2,NULL,'permission:add',NULL,1,1,'2026-11-25 10:29:11','2026-11-25 10:29:11');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (2302,204,'编辑权限',2,NULL,'permission:edit',NULL,2,1,'2026-11-25 10:29:11','2026-11-25 10:29:11');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (2303,204,'删除权限',2,NULL,'permission:delete',NULL,3,1,'2026-11-25 10:29:11','2026-11-25 10:29:11');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (2401,201,'保存系统信息',2,NULL,'config:save',NULL,1,1,'2026-11-25 10:29:11','2026-11-25 10:29:11');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (2501,205,'新增密钥',2,NULL,'api:key:add',NULL,1,1,'2026-11-26 10:20:13','2026-11-26 10:34:14');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (2502,205,'启用停用密钥',2,NULL,'api:key:toggle',NULL,2,1,'2026-11-26 10:20:13','2026-11-26 10:34:14');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (2503,205,'重置Secret',2,NULL,'api:key:reset',NULL,3,1,'2026-11-26 10:20:13','2026-11-26 10:34:14');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (2504,205,'删除密钥',2,NULL,'api:key:delete',NULL,4,1,'2026-11-26 10:20:13','2026-11-26 10:34:14');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (2601,206,'导出接口文档',2,NULL,'api:doc:export',NULL,1,1,'2026-11-26 10:20:13','2026-11-26 10:34:14');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (2701,207,'新增任务分类',2,NULL,'task:category:add',NULL,1,1,'2026-11-26 14:43:17','2026-11-26 15:09:55');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (2702,207,'编辑任务分类',2,NULL,'task:category:edit',NULL,2,1,'2026-11-26 14:43:17','2026-11-26 15:09:55');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (2703,207,'删除任务分类',2,NULL,'task:category:delete',NULL,3,1,'2026-11-26 14:43:17','2026-11-26 15:09:55');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (2901,109,'新增订阅',2,NULL,'subscription:add',NULL,1,1,'2026-11-27 14:12:03','2026-11-27 14:12:03');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (2902,109,'刷新订阅',2,NULL,'subscription:refresh',NULL,2,1,'2026-11-27 14:12:03','2026-11-27 14:12:03');
INSERT  IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`) VALUES (2903,109,'删除订阅',2,NULL,'subscription:delete',NULL,3,1,'2026-11-27 14:12:03','2026-11-27 14:12:03');
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (1,1,100);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (3,1,101);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (4,1,102);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (5,1,103);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (6,1,104);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (7,1,105);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (8,1,106);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (9,1,107);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (157,1,109);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (2,1,200);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (10,1,201);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (11,1,202);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (12,1,203);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (13,1,204);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (127,1,205);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (128,1,206);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (138,1,207);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (14,1,1101);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (15,1,1102);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (16,1,1103);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (17,1,1104);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (18,1,1201);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (19,1,1202);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (20,1,1203);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (21,1,1204);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (22,1,1301);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (23,1,1302);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (24,1,1303);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (25,1,1304);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (26,1,1401);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (27,1,1402);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (28,1,1403);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (29,1,1404);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (30,1,1501);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (31,1,1502);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (32,1,1503);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (33,1,1601);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (34,1,1602);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (35,1,1603);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (36,1,1604);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (37,1,1605);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (38,1,1606);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (139,1,1607);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (140,1,1608);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (152,1,1609);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (39,1,2101);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (40,1,2102);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (41,1,2103);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (42,1,2104);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (43,1,2201);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (44,1,2202);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (45,1,2203);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (46,1,2204);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (47,1,2301);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (48,1,2302);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (49,1,2303);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (50,1,2401);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (129,1,2501);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (130,1,2502);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (131,1,2503);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (132,1,2504);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (133,1,2601);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (141,1,2701);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (142,1,2702);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (143,1,2703);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (158,1,2901);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (159,1,2902);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (160,1,2903);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (64,2,100);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (65,2,101);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (66,2,102);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (67,2,103);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (68,2,104);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (69,2,105);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (70,2,106);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (71,2,107);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (164,2,109);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (72,2,1101);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (73,2,1102);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (74,2,1103);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (75,2,1104);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (76,2,1201);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (77,2,1202);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (78,2,1203);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (79,2,1204);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (80,2,1301);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (81,2,1302);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (82,2,1303);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (83,2,1304);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (84,2,1401);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (85,2,1402);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (86,2,1403);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (87,2,1404);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (88,2,1501);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (89,2,1502);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (90,2,1503);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (91,2,1601);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (92,2,1602);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (93,2,1603);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (94,2,1604);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (95,2,1605);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (96,2,1606);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (147,2,1607);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (148,2,1608);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (153,2,1609);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (165,2,2901);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (166,2,2902);
INSERT  IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES (167,2,2903);
INSERT  IGNORE INTO `work_task_category` (`id`, `name`, `color`, `sort`, `create_time`, `update_time`) VALUES (1,'新需求','#1677ff',1,'2026-11-26 14:43:16','2026-11-26 14:43:16');
INSERT  IGNORE INTO `work_task_category` (`id`, `name`, `color`, `sort`, `create_time`, `update_time`) VALUES (2,'BUG 修复','#f04438',2,'2026-11-26 14:43:16','2026-11-26 14:43:16');
INSERT  IGNORE INTO `work_task_category` (`id`, `name`, `color`, `sort`, `create_time`, `update_time`) VALUES (3,'性能优化','#f79009',3,'2026-11-26 14:43:16','2026-11-26 14:43:16');
INSERT  IGNORE INTO `work_task_category` (`id`, `name`, `color`, `sort`, `create_time`, `update_time`) VALUES (4,'技术改造','#7a5af8',4,'2026-11-26 14:43:16','2026-11-26 14:43:16');
INSERT  IGNORE INTO `work_task_category` (`id`, `name`, `color`, `sort`, `create_time`, `update_time`) VALUES (5,'联调测试','#0e9384',5,'2026-11-26 14:43:16','2026-11-26 14:43:16');
INSERT  IGNORE INTO `work_task_category` (`id`, `name`, `color`, `sort`, `create_time`, `update_time`) VALUES (6,'文档','#667085',6,'2026-11-26 14:43:16','2026-11-26 14:43:16');
INSERT  IGNORE INTO `work_task_category` (`id`, `name`, `color`, `sort`, `create_time`, `update_time`) VALUES (7,'运维支持','#067647',7,'2026-11-26 14:43:16','2026-11-26 14:43:16');
INSERT  IGNORE INTO `work_task_category` (`id`, `name`, `color`, `sort`, `create_time`, `update_time`) VALUES (8,'其他','#98a2b3',8,'2026-11-26 14:43:16','2026-11-26 14:43:16');
INSERT  IGNORE INTO `sys_user_role` (`id`, `user_id`, `role_id`) VALUES (1,1,1);

SET FOREIGN_KEY_CHECKS = 1;
