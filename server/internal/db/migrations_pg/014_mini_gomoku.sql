INSERT INTO mini_apps (app_id, name, description, icon, entry_url, version, permissions, target_group, sort, enabled)
VALUES (
    'gomoku',
    '五子棋',
    '单机五子棋：人机对战与双人对战，支持悔棋、重新开始与本地战绩。',
    '',
    'https://mm.zmvip.cn/mini/gomoku/index.html',
    '1.0.0',
    'toast',
    'all',
    80,
    TRUE
)
ON CONFLICT (app_id) DO NOTHING;
