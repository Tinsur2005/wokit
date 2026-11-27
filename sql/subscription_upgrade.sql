-- Wokit 线上版本升级到当前版本脚本（2026-11-27）
-- 适用范围：线上已包含工作台 107 项目管理、RBAC、任务/周报/工时/计时的版本
-- 本次仅包含订阅功能新增内容：两张订阅表、订阅页面权限、三个按钮权限及角色授权
-- 本脚本可重复执行；执行前请先备份线上数据库

SET NAMES utf8mb4;

-- ---------------------------------------------------------------------------
-- 1. 订阅源表
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `work_sub_source` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '订阅源ID',
  `user_id` BIGINT NOT NULL COMMENT '所属用户ID',
  `source_type` TINYINT NOT NULL COMMENT '1 RSS，2 MerinDocs',
  `name` VARCHAR(100) NOT NULL COMMENT '订阅源名称',
  `url` VARCHAR(1000) NOT NULL COMMENT '订阅地址或站点地址',
  `normalized_url` VARCHAR(1000) NOT NULL COMMENT '规范化地址',
  `url_hash` CHAR(40) NOT NULL COMMENT '规范化地址 SHA-1，用于唯一约束',
  `icon_url` VARCHAR(1000) NULL COMMENT '图标地址',
  `meta_json` LONGTEXT NULL COMMENT 'RSS 频道信息或 MerinDocs 站点信息',
  `catalog_json` LONGTEXT NULL COMMENT 'MerinDocs 目录树与文档元数据',
  `etag` VARCHAR(255) NULL COMMENT '上次抓取 ETag',
  `last_modified` VARCHAR(100) NULL COMMENT '上次抓取 Last-Modified',
  `sync_status` TINYINT NOT NULL DEFAULT 0 COMMENT '0 未同步，1 成功，2 失败',
  `last_sync_at` DATETIME NULL COMMENT '最近同步时间',
  `last_success_at` DATETIME NULL COMMENT '最近成功时间',
  `last_error` VARCHAR(500) NULL COMMENT '最近失败原因',
  `sort_order` INT NOT NULL DEFAULT 0 COMMENT '排序值',
  `enabled` TINYINT NOT NULL DEFAULT 1 COMMENT '是否启用',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sub_source_user_url` (`user_id`, `url_hash`),
  KEY `idx_sub_source_user_type` (`user_id`, `source_type`, `sort_order`),
  KEY `idx_sub_source_sync` (`enabled`, `last_sync_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订阅源';

-- ---------------------------------------------------------------------------
-- 2. 订阅条目表
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `work_sub_item` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '条目ID',
  `source_id` BIGINT NOT NULL COMMENT '订阅源ID',
  `user_id` BIGINT NOT NULL COMMENT '所属用户ID',
  `item_key` VARCHAR(512) NOT NULL COMMENT 'RSS guid/link 或 MerinDocs path',
  `item_hash` CHAR(40) NOT NULL COMMENT 'item_key SHA-1，用于唯一约束',
  `item_type` VARCHAR(20) NOT NULL DEFAULT 'article' COMMENT 'article/doc/pdf',
  `title` VARCHAR(500) NULL COMMENT '标题',
  `link` VARCHAR(1000) NULL COMMENT '原文地址',
  `summary` TEXT NULL COMMENT '摘要',
  `content_html` LONGTEXT NULL COMMENT '按需缓存的正文 HTML',
  `author` VARCHAR(200) NULL COMMENT '作者',
  `cover_url` VARCHAR(1000) NULL COMMENT '封面图',
  `category` VARCHAR(200) NULL COMMENT '分类',
  `published_at` DATETIME NULL COMMENT '发布时间',
  `source_updated_at` DATETIME NULL COMMENT '来源更新时间',
  `content_hash` VARCHAR(64) NULL COMMENT '内容哈希',
  `extra_json` TEXT NULL COMMENT 'TOC、上下篇、锁定/外链等扩展信息',
  `read_at` DATETIME NULL COMMENT '已读时间，空为未读',
  `has_update` TINYINT NOT NULL DEFAULT 0 COMMENT '是否在已读后发生更新',
  `first_seen_at` DATETIME NULL COMMENT '首次发现时间',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sub_item_source_hash` (`source_id`, `item_hash`),
  KEY `idx_sub_item_source_update` (`source_id`, `source_updated_at`),
  KEY `idx_sub_item_source_read` (`source_id`, `read_at`, `source_updated_at`),
  KEY `idx_sub_item_user` (`user_id`, `read_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订阅条目';

-- ---------------------------------------------------------------------------
-- 3. 工作台订阅入口与按钮权限
-- 109 订阅页面；2901 新增订阅，2902 刷新订阅，2903 删除订阅
-- ---------------------------------------------------------------------------
INSERT INTO `sys_permission`
(`id`, `parent_id`, `name`, `type`, `path`, `permission_value`, `icon`, `sort`, `status`, `create_time`, `update_time`)
VALUES
(109, 100, '订阅', 1, '/subscriptions', NULL, 'Reading', 8, 1, NOW(), NOW()),
(2901, 109, '新增订阅', 2, NULL, 'subscription:add', NULL, 1, 1, NOW(), NOW()),
(2902, 109, '刷新订阅', 2, NULL, 'subscription:refresh', NULL, 2, 1, NOW(), NOW()),
(2903, 109, '删除订阅', 2, NULL, 'subscription:delete', NULL, 3, 1, NOW(), NOW())
ON DUPLICATE KEY UPDATE
  `parent_id` = VALUES(`parent_id`),
  `name` = VALUES(`name`),
  `type` = VALUES(`type`),
  `path` = VALUES(`path`),
  `permission_value` = VALUES(`permission_value`),
  `icon` = VALUES(`icon`),
  `sort` = VALUES(`sort`),
  `status` = 1,
  `update_time` = NOW();

-- 订阅是个人数据，普通用户默认拥有页面和按钮权限
INSERT IGNORE INTO `sys_role_permission` (`role_id`, `permission_id`)
SELECT 1, `id` FROM `sys_permission` WHERE `id` IN (109, 2901, 2902, 2903);
INSERT IGNORE INTO `sys_role_permission` (`role_id`, `permission_id`)
SELECT 2, `id` FROM `sys_permission` WHERE `id` IN (109, 2901, 2902, 2903);

-- ---------------------------------------------------------------------------
-- 4. 结果核对
-- ---------------------------------------------------------------------------
SELECT
  (SELECT COUNT(*) FROM `work_sub_source`) AS sub_source_count,
  (SELECT COUNT(*) FROM `work_sub_item`) AS sub_item_count,
  (SELECT COUNT(*) FROM `sys_permission` WHERE `id` IN (109, 2901, 2902, 2903)) AS permission_count,
  (SELECT COUNT(*) FROM `sys_role_permission` WHERE `role_id` = 1 AND `permission_id` IN (109, 2901, 2902, 2903)) AS admin_grant_count,
  (SELECT COUNT(*) FROM `sys_role_permission` WHERE `role_id` = 2 AND `permission_id` IN (109, 2901, 2902, 2903)) AS user_grant_count;
