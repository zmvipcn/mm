ALTER TABLE t_trading_plans ALTER COLUMN fee_rate SET DEFAULT 0.025;
UPDATE t_trading_plans SET fee_rate = 0.025 WHERE fee_rate = 0.03;
