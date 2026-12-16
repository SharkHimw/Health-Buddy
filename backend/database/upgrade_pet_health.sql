-- 每行记录宠物在北京时间当天开始时的状态、计划快照和照料事件。
USE health_buddy;
CREATE TABLE IF NOT EXISTS pet_health_days (
  pet_id BIGINT UNSIGNED NOT NULL,
  user_id BIGINT UNSIGNED NOT NULL,
  care_day DATE NOT NULL,
  status ENUM('healthy','sick','recovering') NOT NULL,
  baseline JSON NOT NULL,
  care JSON NOT NULL,
  updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (pet_id, care_day),
  KEY ix_health_owner_day (user_id, care_day, status),
  CONSTRAINT fk_health_pet_owner FOREIGN KEY (pet_id, user_id) REFERENCES user_pets (id, user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
