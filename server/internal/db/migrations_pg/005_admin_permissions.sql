CREATE TABLE IF NOT EXISTS admin_permissions (
  uid INTEGER NOT NULL,
  permission VARCHAR(64) NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  PRIMARY KEY (uid, permission)
);
CREATE INDEX IF NOT EXISTS idx_admin_permissions_uid ON admin_permissions (uid);
