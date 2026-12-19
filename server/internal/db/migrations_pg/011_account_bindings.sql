CREATE TABLE IF NOT EXISTS account_bindings (
    user_uid INTEGER NOT NULL,
    bound_uid INTEGER NOT NULL,
    bound_username TEXT NOT NULL DEFAULT '',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (user_uid, bound_uid),
    CHECK (user_uid <> bound_uid)
);

CREATE INDEX IF NOT EXISTS idx_account_bindings_user ON account_bindings (user_uid);
