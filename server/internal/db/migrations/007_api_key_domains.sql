SET @col := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'api_keys' AND COLUMN_NAME = 'domains'
);
SET @ddl := IF(@col = 0,
  'ALTER TABLE api_keys ADD COLUMN domains VARCHAR(1000) NOT NULL DEFAULT '''' AFTER scopes',
  'SELECT 1');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
