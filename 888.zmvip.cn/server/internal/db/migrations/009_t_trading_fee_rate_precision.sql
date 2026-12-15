ALTER TABLE t_trading_plans ADD COLUMN IF NOT EXISTS fee_rate_unit VARCHAR(16) NOT NULL DEFAULT 'percent';
ALTER TABLE t_trading_plans ALTER COLUMN fee_rate TYPE NUMERIC(12,5) USING fee_rate::numeric(12,5);
