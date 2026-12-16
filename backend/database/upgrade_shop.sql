-- Run after create_users.sql. Reapplying preserves existing shop data and stock levels.
SET NAMES utf8mb4;
USE health_buddy;

CREATE TABLE IF NOT EXISTS products (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  code VARCHAR(48) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  name VARCHAR(120) NOT NULL,
  description VARCHAR(500) NOT NULL,
  price_cents INT NOT NULL,
  stock INT NOT NULL,
  reserved_stock INT NOT NULL DEFAULT 0,
  coin_deductible BOOLEAN NOT NULL DEFAULT TRUE,
  status ENUM('ACTIVE','INACTIVE') NOT NULL DEFAULT 'ACTIVE',
  PRIMARY KEY (id),
  UNIQUE KEY uk_shop_product_code (code),
  CONSTRAINT ck_shop_product_price CHECK (price_cents > 0),
  CONSTRAINT ck_shop_product_stock CHECK (stock >= reserved_stock AND reserved_stock >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='实物商品及库存';

CREATE TABLE IF NOT EXISTS cart_items (
  user_id BIGINT UNSIGNED NOT NULL,
  product_id BIGINT UNSIGNED NOT NULL,
  quantity INT NOT NULL,
  PRIMARY KEY (user_id, product_id),
  CONSTRAINT fk_shop_cart_user FOREIGN KEY (user_id) REFERENCES users (id),
  CONSTRAINT fk_shop_cart_product FOREIGN KEY (product_id) REFERENCES products (id),
  CONSTRAINT ck_shop_cart_quantity CHECK (quantity > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='账号购物车';

CREATE TABLE IF NOT EXISTS coin_accounts (
  user_id BIGINT UNSIGNED NOT NULL,
  available INT NOT NULL DEFAULT 128,
  frozen INT NOT NULL DEFAULT 0,
  PRIMARY KEY (user_id),
  CONSTRAINT fk_shop_coin_user FOREIGN KEY (user_id) REFERENCES users (id),
  CONSTRAINT ck_shop_coin_balances CHECK (available >= 0 AND frozen >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='账号演示健康币余额';

CREATE TABLE IF NOT EXISTS orders (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  order_no VARCHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  user_id BIGINT UNSIGNED NOT NULL,
  request_key VARCHAR(100) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  quote_key CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  use_coins BOOLEAN NOT NULL,
  status ENUM('PENDING_PAYMENT','PENDING_SHIPMENT','SHIPPED','COMPLETED','CANCELED') NOT NULL,
  subtotal_cents BIGINT NOT NULL,
  discount_cents BIGINT NOT NULL,
  total_cents BIGINT NOT NULL,
  coins_used INT NOT NULL,
  delivery_label VARCHAR(120) NOT NULL,
  created_at DATETIME(3) NOT NULL,
  expires_at DATETIME(3) NOT NULL,
  paid_at DATETIME(3) NULL,
  shipped_at DATETIME(3) NULL,
  completed_at DATETIME(3) NULL,
  canceled_at DATETIME(3) NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_shop_order_number (order_no),
  UNIQUE KEY uk_shop_order_request (user_id, request_key),
  KEY idx_shop_order_history (user_id, id),
  KEY idx_shop_order_expiry (status, expires_at, user_id),
  CONSTRAINT fk_shop_order_user FOREIGN KEY (user_id) REFERENCES users (id),
  CONSTRAINT ck_shop_order_totals CHECK (
    subtotal_cents > 0 AND discount_cents >= 0 AND total_cents >= 0
    AND total_cents = subtotal_cents - discount_cents AND coins_used = discount_cents
  )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='演示订单及结算快照，时间为 UTC';

CREATE TABLE IF NOT EXISTS order_items (
  order_id BIGINT UNSIGNED NOT NULL,
  product_id BIGINT UNSIGNED NOT NULL,
  product_name VARCHAR(120) NOT NULL,
  unit_price_cents INT NOT NULL,
  quantity INT NOT NULL,
  PRIMARY KEY (order_id, product_id),
  CONSTRAINT fk_shop_item_order FOREIGN KEY (order_id) REFERENCES orders (id),
  CONSTRAINT fk_shop_item_product FOREIGN KEY (product_id) REFERENCES products (id),
  CONSTRAINT ck_shop_item_amounts CHECK (unit_price_cents > 0 AND quantity > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='演示订单商品快照';

INSERT INTO products (code, name, description, price_cents, stock, coin_deductible)
VALUES ('SPORT-BOTTLE', '运动水壶', '轻便运动水壶，适合跑步、训练和日常补水。', 2990, 40, TRUE)
ON DUPLICATE KEY UPDATE id = id;
