ALTER TABLE conversation_members ADD COLUMN IF NOT EXISTS cleared_before_id BIGINT NOT NULL DEFAULT 0;
