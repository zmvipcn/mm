CREATE TABLE IF NOT EXISTS app_releases (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  platform ENUM('android','harmony','ios') NOT NULL,
  version VARCHAR(32) NOT NULL,
  build INT UNSIGNED NOT NULL DEFAULT 0,
  file_name VARCHAR(255) NOT NULL DEFAULT '',
  file_url VARCHAR(512) NOT NULL,
  file_size BIGINT UNSIGNED NOT NULL DEFAULT 0,
  changelog TEXT NULL,
  force_update TINYINT NOT NULL DEFAULT 0,
  target_group ENUM('test','trial','formal','all') NOT NULL DEFAULT 'test',
  status ENUM('draft','published','offline') NOT NULL DEFAULT 'draft',
  downloads INT UNSIGNED NOT NULL DEFAULT 0,
  created_by INT UNSIGNED NOT NULL DEFAULT 0,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  published_at DATETIME NULL,
  PRIMARY KEY (id),
  KEY idx_platform (platform, status, published_at),
  KEY idx_created (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

CREATE TABLE IF NOT EXISTS feedback (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  user_uid INT UNSIGNED NOT NULL,
  type ENUM('bug','feature','other') NOT NULL DEFAULT 'other',
  content TEXT NOT NULL,
  contact VARCHAR(128) NOT NULL DEFAULT '',
  status ENUM('pending','processing','done') NOT NULL DEFAULT 'pending',
  reply TEXT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_user (user_uid),
  KEY idx_status (status, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
