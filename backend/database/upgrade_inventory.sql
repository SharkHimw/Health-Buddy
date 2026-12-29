-- 在 health_buddy 中执行。依赖 upgrade_shop、upgrade_onboarding 和 upgrade_pet_health。
CREATE TABLE IF NOT EXISTS item_definitions (
  code VARCHAR(32) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY,
  name VARCHAR(32) NOT NULL,
  category ENUM('outfit','food','other') NOT NULL,
  slot_key VARCHAR(16),
  price INT UNSIGNED NOT NULL,
  gain INT UNSIGNED NOT NULL DEFAULT 0,
  sort_order INT NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT INTO item_definitions(code,name,category,slot_key,price,gain,sort_order) VALUES
 ('scarf','爪印围巾','outfit','neck',35,0,1),
 ('hat','渔夫帽','outfit','head',28,0,2),
 ('bow','蝴蝶结','outfit','neck',18,0,3),
 ('meal','莓果餐','food',NULL,10,12,4),
 ('oats','燕麦团','food',NULL,5,6,5),
 ('pumpkin','南瓜小饼','food',NULL,6,8,6),
 ('berries','蓝莓粒','food',NULL,3,4,7),
 ('star','星星贴纸','other','scene',8,0,8)
ON DUPLICATE KEY UPDATE code=code;

CREATE TABLE IF NOT EXISTS user_inventory (
  user_id BIGINT UNSIGNED NOT NULL,
  item VARCHAR(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  quantity INT UNSIGNED NOT NULL,
  is_new BOOLEAN NOT NULL DEFAULT TRUE,
  PRIMARY KEY(user_id,item),
  FOREIGN KEY(user_id) REFERENCES users(id),
  FOREIGN KEY(item) REFERENCES item_definitions(code)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS pet_equipment (
  pet_id BIGINT UNSIGNED NOT NULL,
  slot_key VARCHAR(16) NOT NULL,
  item VARCHAR(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  PRIMARY KEY(pet_id,slot_key),
  FOREIGN KEY(pet_id) REFERENCES user_pets(id),
  FOREIGN KEY(item) REFERENCES item_definitions(code)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS inventory_transactions (
  user_id BIGINT UNSIGNED NOT NULL,
  request_key VARCHAR(80) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  pet_id BIGINT UNSIGNED NOT NULL,
  item VARCHAR(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  action VARCHAR(12) NOT NULL,
  care_day DATE NOT NULL,
  coins_spent INT UNSIGNED NOT NULL,
  amount INT NOT NULL,
  gain INT NOT NULL,
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY(user_id,request_key),
  INDEX daily_items (pet_id,care_day,action),
  FOREIGN KEY(user_id) REFERENCES users(id),
  FOREIGN KEY(pet_id) REFERENCES user_pets(id),
  FOREIGN KEY(item) REFERENCES item_definitions(code)
) ENGINE=InnoDB;
