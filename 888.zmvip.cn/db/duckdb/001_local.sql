-- DuckDB 端侧本地库（Android / HarmonyOS / iOS）
-- 由原生 NAPI 驱动在首次启动时执行；服务端 PostgreSQL 不执行本文件。

CREATE TABLE IF NOT EXISTS local_messages (
  id VARCHAR PRIMARY KEY,
  conversation_id VARCHAR NOT NULL,
  sender_uid BIGINT NOT NULL,
  type VARCHAR NOT NULL,
  content VARCHAR NOT NULL,
  created_at BIGINT NOT NULL,
  pending BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE INDEX IF NOT EXISTS idx_local_messages_conversation
  ON local_messages (conversation_id, created_at DESC);

CREATE TABLE IF NOT EXISTS sync_state (
  key VARCHAR PRIMARY KEY,
  value VARCHAR NOT NULL,
  updated_at TIMESTAMP NOT NULL DEFAULT current_timestamp
);
