ALTER TABLE conversations MODIFY COLUMN type ENUM('direct','group','system') NOT NULL DEFAULT 'direct';

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'api_keys' AND COLUMN_NAME = 'allow_notice');
SET @s := IF(@c = 0, 'ALTER TABLE api_keys ADD COLUMN allow_notice TINYINT NOT NULL DEFAULT 0 AFTER domains', 'SELECT 1');
PREPARE st FROM @s;
EXECUTE st;
DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'api_keys' AND COLUMN_NAME = 'allow_app');
SET @s := IF(@c = 0, 'ALTER TABLE api_keys ADD COLUMN allow_app TINYINT NOT NULL DEFAULT 0 AFTER allow_notice', 'SELECT 1');
PREPARE st FROM @s;
EXECUTE st;
DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'app_releases' AND COLUMN_NAME = 'target_site');
SET @s := IF(@c = 0, 'ALTER TABLE app_releases ADD COLUMN target_site BIGINT UNSIGNED NOT NULL DEFAULT 0 AFTER target_group', 'SELECT 1');
PREPARE st FROM @s;
EXECUTE st;
DEALLOCATE PREPARE st;

CREATE TABLE IF NOT EXISTS notices (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  title VARCHAR(120) NOT NULL,
  content TEXT NOT NULL,
  target_group ENUM('test','trial','formal','all') NOT NULL DEFAULT 'all',
  user_count INT UNSIGNED NOT NULL DEFAULT 0,
  created_by INT UNSIGNED NOT NULL DEFAULT 0,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_created (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

CREATE TABLE IF NOT EXISTS notice_sites (
  notice_id BIGINT UNSIGNED NOT NULL,
  api_key_id BIGINT UNSIGNED NOT NULL,
  PRIMARY KEY (notice_id, api_key_id),
  KEY idx_site (api_key_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
