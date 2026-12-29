-- 在 health_buddy 库执行。手机电量按账号和北京时间自然日结算。
CREATE TABLE IF NOT EXISTS chat_battery_days (
  user_id BIGINT UNSIGNED NOT NULL,
  usage_day DATE NOT NULL,
  spent TINYINT UNSIGNED NOT NULL DEFAULT 0,
  earned TINYINT UNSIGNED NOT NULL DEFAULT 0,
  transferred TINYINT UNSIGNED NOT NULL DEFAULT 0,
  request_key CHAR(36) NULL,
  busy_until DATETIME(3) NULL,
  PRIMARY KEY (user_id, usage_day),
  CONSTRAINT fk_chat_battery_user FOREIGN KEY (user_id) REFERENCES users (id),
  CONSTRAINT ck_chat_battery_limit CHECK (earned <= 20 AND transferred <= earned
    AND transferred <= spent AND spent <= 100 + transferred)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
