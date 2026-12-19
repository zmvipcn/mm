CREATE TABLE IF NOT EXISTS mini_apps (
    id SERIAL PRIMARY KEY,
    app_id VARCHAR(64) NOT NULL UNIQUE,
    name VARCHAR(64) NOT NULL,
    description TEXT NOT NULL DEFAULT '',
    icon VARCHAR(512) NOT NULL DEFAULT '',
    entry_url VARCHAR(1024) NOT NULL,
    version VARCHAR(32) NOT NULL DEFAULT '1.0.0',
    permissions TEXT NOT NULL DEFAULT '',
    target_group VARCHAR(20) NOT NULL DEFAULT 'all',
    sort INTEGER NOT NULL DEFAULT 0,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_mini_apps_enabled ON mini_apps (enabled, sort);

INSERT INTO mini_apps (app_id, name, description, icon, entry_url, version, permissions, target_group, sort, enabled)
VALUES (
    'demo',
    '示例小程序',
    '演示 H5/WebView 小程序能力：获取用户信息、Toast、本地存储、打开页面、关闭容器。',
    '',
    'https://mm.zmvip.cn/mini/demo/index.html',
    '1.0.0',
    'getUserInfo,getToken,toast,storage,openPage,close',
    'all',
    100,
    TRUE
)
ON CONFLICT (app_id) DO NOTHING;
