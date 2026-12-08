SET @col := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'feedback' AND COLUMN_NAME = 'source_type'
);
SET @ddl := IF(@col = 0,
  'ALTER TABLE feedback ADD COLUMN source_type VARCHAR(20) NOT NULL DEFAULT ''app'' AFTER contact',
  'SELECT 1');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @col := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'feedback' AND COLUMN_NAME = 'source_name'
);
SET @ddl := IF(@col = 0,
  'ALTER TABLE feedback ADD COLUMN source_name VARCHAR(100) NOT NULL DEFAULT '''' AFTER source_type',
  'SELECT 1');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @col := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'feedback' AND COLUMN_NAME = 'source_domain'
);
SET @ddl := IF(@col = 0,
  'ALTER TABLE feedback ADD COLUMN source_domain VARCHAR(255) NOT NULL DEFAULT '''' AFTER source_name',
  'SELECT 1');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
