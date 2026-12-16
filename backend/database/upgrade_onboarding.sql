-- 四页引导所需升级；保留现有用户，不覆盖宠物配置。
SET NAMES utf8mb4;
SET SESSION time_zone = '+00:00';
USE health_buddy;
SET @needs_email_width = (SELECT CHARACTER_MAXIMUM_LENGTH < 254 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'users' AND COLUMN_NAME = 'username');
SET @upgrade_username = IF(@needs_email_width, 'ALTER TABLE users DROP CHECK ck_users_1, MODIFY COLUMN username VARCHAR(254) NOT NULL COMMENT ''邮箱、手机号或旧版账号；统一小写去首尾空格'', ADD CONSTRAINT ck_users_1 CHECK (CHAR_LENGTH(TRIM(username)) BETWEEN 3 AND 254)', 'DO 0');
PREPARE upgrade_stmt FROM @upgrade_username;
EXECUTE upgrade_stmt;
DEALLOCATE PREPARE upgrade_stmt;
CREATE TABLE IF NOT EXISTS `pet_species` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '自增主键',
  `code` VARCHAR(32) NOT NULL COMMENT '种类编码，如 CAT、DOG、RABBIT、GOOSE、HAMSTER',
  `name` VARCHAR(30) NOT NULL COMMENT '展示名称',
  `cover_url` VARCHAR(500) NULL COMMENT '选择宠物时的封面地址',
  `animation_urls` JSON NULL COMMENT '待机、开心、进食等动画地址映射',
  `unlock_rule` JSON NOT NULL COMMENT '领养/解锁条件，首批可选种类也须明确配置',
  `enabled` BOOLEAN NOT NULL DEFAULT TRUE COMMENT '是否开放',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间（UTC）',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间（UTC）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_pet_species_code` (`code`),
  CONSTRAINT `ck_pet_species_1` CHECK (enabled IN (0,1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='宠物种类表';
CREATE TABLE IF NOT EXISTS `user_pets` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '自增主键',
  `user_id` BIGINT UNSIGNED NOT NULL COMMENT '所属用户ID',
  `species_id` BIGINT UNSIGNED NOT NULL COMMENT '种类ID',
  `nickname` VARCHAR(40) NOT NULL COMMENT '宠物昵称',
  `state` ENUM('ACTIVE','RESTING','AWAY') NOT NULL DEFAULT 'RESTING' COMMENT '当前陪伴、休息或外出状态',
  `level` INT UNSIGNED NOT NULL DEFAULT 1 COMMENT '等级',
  `growth_value` BIGINT NOT NULL DEFAULT 0 COMMENT '累计成长值',
  `satiety` TINYINT UNSIGNED NOT NULL DEFAULT 100 COMMENT '饱食度，0—100',
  `mood` TINYINT UNSIGNED NOT NULL DEFAULT 100 COMMENT '心情值，0—100',
  `state_settled_at` DATETIME(3) NOT NULL COMMENT '时间衰减结算到哪个时刻',
  `last_cared_at` DATETIME(3) NULL COMMENT '最近一次有效照料时间',
  `away_since` DATETIME(3) NULL COMMENT '外出开始时间，仅AWAY有值',
  `full_until` DATETIME(3) NULL COMMENT '用户反馈偏撑时的临时动画截止时间，不是用户健康诊断',
  `active_owner_id` BIGINT UNSIGNED GENERATED ALWAYS AS (CASE WHEN state IN ('ACTIVE','AWAY') THEN user_id ELSE NULL END) STORED COMMENT '生成列：ACTIVE/AWAY时等于user_id，RESTING时NULL；配合唯一索引保证至多一只当前宠物',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间（UTC）',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间（UTC）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_pets_owner` (`id`, `user_id`),
  UNIQUE KEY `uk_user_pets_active` (`active_owner_id`),
  KEY `idx_user_pets_user` (`user_id`, `created_at`),
  KEY `idx_user_pets_fk2` (`species_id`),
  CONSTRAINT `fk_user_pets_1` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_user_pets_2` FOREIGN KEY (`species_id`) REFERENCES `pet_species` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ck_user_pets_1` CHECK (level >= 1),
  CONSTRAINT `ck_user_pets_2` CHECK (growth_value >= 0),
  CONSTRAINT `ck_user_pets_3` CHECK (satiety BETWEEN 0 AND 100),
  CONSTRAINT `ck_user_pets_4` CHECK (mood BETWEEN 0 AND 100),
  CONSTRAINT `ck_user_pets_5` CHECK ((state = 'AWAY' AND away_since IS NOT NULL) OR (state <> 'AWAY' AND away_since IS NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户宠物表';
INSERT INTO pet_species (code, name, unlock_rule)
SELECT 'GOOSE', '小鹅', JSON_OBJECT('type', 'STARTER') WHERE NOT EXISTS (SELECT 1 FROM pet_species WHERE code = 'GOOSE');
INSERT INTO pet_species (code, name, unlock_rule)
SELECT 'CAT', '小猫', JSON_OBJECT('type', 'STARTER') WHERE NOT EXISTS (SELECT 1 FROM pet_species WHERE code = 'CAT');
INSERT INTO pet_species (code, name, unlock_rule)
SELECT 'RABBIT', '兔子', JSON_OBJECT('type', 'STARTER') WHERE NOT EXISTS (SELECT 1 FROM pet_species WHERE code = 'RABBIT');
