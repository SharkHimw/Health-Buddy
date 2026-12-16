-- 基于原数据字典的 users 定义；账号容量扩为 254 以支持邮箱。
-- 领养所需两张表由 upgrade_onboarding.sql 创建。
-- 本次仅创建业务库和用户表，不创建其他表、不插入账号。
SET NAMES utf8mb4;
SET SESSION time_zone = '+00:00';
CREATE DATABASE IF NOT EXISTS `health_buddy`
  CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE `health_buddy`;

CREATE TABLE `users` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '自增主键',
  `username` VARCHAR(254) NOT NULL COMMENT '邮箱、手机号或旧版账号；统一小写去首尾空格；唯一',
  `password_hash` VARCHAR(255) NOT NULL COMMENT 'Argon2id/bcrypt等安全哈希，禁止明文密码',
  `nickname` VARCHAR(40) NOT NULL COMMENT '展示昵称',
  `avatar_url` VARCHAR(500) NULL COMMENT '头像文件地址，不存图片二进制',
  `status` ENUM('ACTIVE','DISABLED') NOT NULL DEFAULT 'ACTIVE' COMMENT '账号状态',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间（UTC）',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间（UTC）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_users_username` (`username`),
  CONSTRAINT `ck_users_1` CHECK (CHAR_LENGTH(TRIM(username)) BETWEEN 3 AND 254),
  CONSTRAINT `ck_users_2` CHECK (CHAR_LENGTH(TRIM(nickname)) BETWEEN 1 AND 40)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户表';
