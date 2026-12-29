-- Run after upgrade_onboarding.sql and upgrade_health_records.sql in the application database.
-- The membership id, rather than the account id, identifies a partner in a single circle.
CREATE TABLE IF NOT EXISTS buddy_circles (
  id CHAR(36) PRIMARY KEY,
  owner_id BIGINT UNSIGNED NOT NULL,
  name VARCHAR(24) NOT NULL,
  kind VARCHAR(12) NOT NULL,
  goal INT UNSIGNED NOT NULL,
  metric VARCHAR(8) NOT NULL,
  intro VARCHAR(80) NOT NULL DEFAULT '',
  listed BOOLEAN NOT NULL DEFAULT FALSE,
  invite CHAR(10) CHARACTER SET ascii COLLATE ascii_bin NOT NULL UNIQUE,
  created_at DATETIME(3) NOT NULL,
  FOREIGN KEY(owner_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS circle_members (
  id CHAR(36) PRIMARY KEY,
  circle_id CHAR(36) NOT NULL,
  user_id BIGINT UNSIGNED NOT NULL,
  joined_at DATETIME(3) NOT NULL,
  selected_at DATETIME(3) NOT NULL,
  share_days BOOLEAN NOT NULL DEFAULT FALSE,
  share_km BOOLEAN NOT NULL DEFAULT FALSE,
  seen_at DATETIME(3) NOT NULL,
  UNIQUE KEY member_once (circle_id,user_id),
  FOREIGN KEY(circle_id) REFERENCES buddy_circles(id) ON DELETE CASCADE,
  FOREIGN KEY(user_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS circle_requests (
  id CHAR(36) PRIMARY KEY,
  circle_id CHAR(36) NOT NULL,
  user_id BIGINT UNSIGNED NOT NULL,
  sent_at DATETIME(3) NOT NULL,
  UNIQUE KEY request_once (circle_id,user_id),
  FOREIGN KEY(circle_id) REFERENCES buddy_circles(id) ON DELETE CASCADE,
  FOREIGN KEY(user_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS circle_reactions (
  sender CHAR(36) NOT NULL,
  recipient CHAR(36) NOT NULL,
  kind VARCHAR(8) NOT NULL,
  day_key DATE NOT NULL,
  sent_at DATETIME(3) NOT NULL,
  PRIMARY KEY (sender,recipient,kind,day_key),
  KEY inbox (recipient,sent_at),
  FOREIGN KEY(sender) REFERENCES circle_members(id) ON DELETE CASCADE,
  FOREIGN KEY(recipient) REFERENCES circle_members(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS circle_events (
  id CHAR(36) PRIMARY KEY,
  host CHAR(36) NOT NULL,
  starts_at DATETIME NOT NULL,
  workout VARCHAR(8) NOT NULL,
  minutes INT UNSIGNED NOT NULL,
  UNIQUE KEY host_slot(host,starts_at),
  FOREIGN KEY(host) REFERENCES circle_members(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS circle_signups (
  event_id CHAR(36) NOT NULL,
  member_id CHAR(36) NOT NULL,
  signed_at DATETIME(3) NOT NULL,
  PRIMARY KEY(event_id,member_id),
  FOREIGN KEY(event_id) REFERENCES circle_events(id) ON DELETE CASCADE,
  FOREIGN KEY(member_id) REFERENCES circle_members(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
