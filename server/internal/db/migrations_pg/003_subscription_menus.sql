ALTER TABLE subscription_accounts ADD COLUMN IF NOT EXISTS menus JSONB NOT NULL DEFAULT '[]'::jsonb;
