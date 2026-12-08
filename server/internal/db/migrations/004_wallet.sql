CREATE TABLE IF NOT EXISTS wallets (
  uid INT UNSIGNED NOT NULL,
  balance BIGINT NOT NULL DEFAULT 0,
  trade_password_hash VARCHAR(255) NOT NULL DEFAULT '',
  trade_password_set_at DATETIME NULL,
  trade_fail_count INT NOT NULL DEFAULT 0,
  trade_locked_until DATETIME NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (uid)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

CREATE TABLE IF NOT EXISTS wallet_transactions (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  trade_no VARCHAR(64) NOT NULL,
  uid INT UNSIGNED NOT NULL,
  type ENUM('welcome','transfer','admin_adjust') NOT NULL,
  amount BIGINT NOT NULL,
  balance_after BIGINT NOT NULL,
  counterparty_uid INT UNSIGNED NOT NULL DEFAULT 0,
  remark VARCHAR(255) NOT NULL DEFAULT '',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_trade_uid (trade_no, uid),
  KEY idx_uid (uid, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;