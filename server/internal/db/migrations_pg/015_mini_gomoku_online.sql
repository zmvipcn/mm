CREATE TABLE IF NOT EXISTS mini_gomoku_rooms (
    id BIGSERIAL PRIMARY KEY,
    code TEXT NOT NULL,
    status TEXT NOT NULL DEFAULT 'waiting',
    host_uid INT NOT NULL,
    host_name TEXT NOT NULL DEFAULT '',
    guest_uid INT NOT NULL DEFAULT 0,
    guest_name TEXT NOT NULL DEFAULT '',
    board TEXT NOT NULL DEFAULT '',
    history TEXT NOT NULL DEFAULT '',
    turn INT NOT NULL DEFAULT 1,
    winner INT NOT NULL DEFAULT 0,
    win_line TEXT NOT NULL DEFAULT '',
    move_count INT NOT NULL DEFAULT 0,
    turn_seconds INT NOT NULL DEFAULT 30,
    turn_deadline TIMESTAMPTZ,
    host_rematch BOOLEAN NOT NULL DEFAULT FALSE,
    guest_rematch BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_mini_gomoku_rooms_status ON mini_gomoku_rooms (status);
CREATE INDEX IF NOT EXISTS idx_mini_gomoku_rooms_host ON mini_gomoku_rooms (host_uid);
CREATE INDEX IF NOT EXISTS idx_mini_gomoku_rooms_guest ON mini_gomoku_rooms (guest_uid);

UPDATE mini_apps
SET description = '五子棋：人机对战、本机双人、联机对战与回合计时，支持悔棋、重新开始与本地战绩。',
    version = '1.1.0'
WHERE app_id = 'gomoku';
