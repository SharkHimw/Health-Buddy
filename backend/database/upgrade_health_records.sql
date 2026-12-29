-- Run after create_users.sql and upgrade_onboarding.sql. Existing rows are preserved.
USE health_buddy;

CREATE TABLE IF NOT EXISTS exercise_records (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  user_id BIGINT UNSIGNED NOT NULL,
  client_record_key VARCHAR(200) COLLATE utf8mb4_bin NOT NULL,
  exercise_type ENUM('WALK','RUN') NOT NULL,
  started_at DATETIME(3) NOT NULL,
  recorded_at DATETIME(3) NOT NULL,
  duration_seconds INT UNSIGNED NOT NULL,
  steps INT UNSIGNED NULL COMMENT '本次运动步数，未测量时为空',
  route_json JSON NULL,
  distance_km DOUBLE NULL,
  estimated_calories DOUBLE NULL,
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  deleted_at DATETIME(3) NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_exercise_client (user_id, client_record_key),
  KEY idx_exercise_history (user_id, deleted_at, started_at),
  CONSTRAINT fk_exercise_user FOREIGN KEY (user_id) REFERENCES users (id),
  CONSTRAINT ck_exercise_duration CHECK (duration_seconds > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='运动记录';

-- 兼容已经建表的项目，保留以前没有步数的运动记录。
SET @upgrade_steps = IF(
  EXISTS(SELECT 1 FROM information_schema.columns
         WHERE table_schema = DATABASE() AND table_name = 'exercise_records' AND column_name = 'steps'),
  'SELECT 1',
  'ALTER TABLE exercise_records ADD COLUMN steps INT UNSIGNED NULL COMMENT ''本次运动步数，未测量时为空'''
);
PREPARE add_steps FROM @upgrade_steps;
EXECUTE add_steps;
DEALLOCATE PREPARE add_steps;

-- 未记录路线的旧数据保持 NULL，重复升级不会改动已保存的路线。
SET @upgrade_route = IF(
  EXISTS(SELECT 1 FROM information_schema.columns
         WHERE table_schema = DATABASE() AND table_name = 'exercise_records' AND column_name = 'route_json'),
  'SELECT 1',
  'ALTER TABLE exercise_records ADD COLUMN route_json JSON NULL'
);
PREPARE add_route FROM @upgrade_route;
EXECUTE add_route;
DEALLOCATE PREPARE add_route;

CREATE TABLE IF NOT EXISTS diet_records (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  user_id BIGINT UNSIGNED NOT NULL,
  client_record_key VARCHAR(200) COLLATE utf8mb4_bin NOT NULL,
  eaten_at DATETIME(3) NOT NULL,
  confirmed_foods JSON NOT NULL,
  estimated_calories DOUBLE NULL,
  recognition_source VARCHAR(16) NOT NULL,
  shared_with_pet BOOLEAN NOT NULL,
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  deleted_at DATETIME(3) NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_diet_client (user_id, client_record_key),
  KEY idx_diet_history (user_id, deleted_at, eaten_at),
  CONSTRAINT fk_diet_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='已确认饮食记录';

CREATE TABLE IF NOT EXISTS task_plans (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  user_id BIGINT UNSIGNED NOT NULL,
  client_plan_key VARCHAR(80) COLLATE utf8mb4_bin NOT NULL,
  period_type ENUM('day','week','stage') NOT NULL,
  title VARCHAR(32) NOT NULL,
  period_start DATE NOT NULL,
  period_end DATE NOT NULL,
  details JSON NOT NULL COMMENT '每项安排的目标、星期、用餐时段及打卡进度',
  revision INT UNSIGNED NOT NULL DEFAULT 1,
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  deleted_at DATETIME(3) NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_plan_client (user_id, client_plan_key),
  KEY idx_plan_owner (user_id, deleted_at, id),
  CONSTRAINT fk_plan_user FOREIGN KEY (user_id) REFERENCES users (id),
  CONSTRAINT ck_plan_dates CHECK (period_end >= period_start)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户任务计划';
