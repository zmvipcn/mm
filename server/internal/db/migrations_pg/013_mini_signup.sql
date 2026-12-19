CREATE TABLE IF NOT EXISTS mini_signup_events (
    id SERIAL PRIMARY KEY,
    title VARCHAR(120) NOT NULL,
    description TEXT NOT NULL DEFAULT '',
    location VARCHAR(200) NOT NULL DEFAULT '',
    start_at TIMESTAMPTZ,
    end_at TIMESTAMPTZ,
    capacity INTEGER NOT NULL DEFAULT 0,
    status VARCHAR(20) NOT NULL DEFAULT 'published',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS mini_signup_registrations (
    id SERIAL PRIMARY KEY,
    event_id INTEGER NOT NULL REFERENCES mini_signup_events(id) ON DELETE CASCADE,
    uid INTEGER NOT NULL,
    name VARCHAR(64) NOT NULL DEFAULT '',
    phone VARCHAR(32) NOT NULL DEFAULT '',
    remark VARCHAR(255) NOT NULL DEFAULT '',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (event_id, uid)
);

CREATE INDEX IF NOT EXISTS idx_mini_signup_reg_uid ON mini_signup_registrations (uid);
CREATE INDEX IF NOT EXISTS idx_mini_signup_reg_event ON mini_signup_registrations (event_id);

INSERT INTO mini_apps (app_id, name, description, icon, entry_url, version, permissions, target_group, sort, enabled)
VALUES (
    'signup',
    '活动报名',
    '示例业务小程序：查看活动、报名/取消报名、查看我的报名；管理后台可维护活动与报名名单。',
    '',
    'https://mm.zmvip.cn/mini/signup/index.html',
    '1.0.0',
    'getUserInfo,getToken,toast',
    'all',
    90,
    TRUE
)
ON CONFLICT (app_id) DO NOTHING;

INSERT INTO mini_signup_events (title, description, location, start_at, end_at, capacity, status)
SELECT
    '示例活动：产品交流会',
    '介绍 MM 最新能力与 H5 小程序接入方式，欢迎报名参加。',
    '线上会议室',
    NOW() + INTERVAL '7 days',
    NOW() + INTERVAL '7 days 2 hours',
    50,
    'published'
WHERE NOT EXISTS (SELECT 1 FROM mini_signup_events);
