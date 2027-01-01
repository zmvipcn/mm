INSERT INTO subscription_accounts (name, avatar, description, type, status, sort)
SELECT '888项目', '', '888 项目系统通知', 'system', 1, 10
WHERE NOT EXISTS (SELECT 1 FROM system_push_endpoints WHERE slug = '888')
  AND NOT EXISTS (
    SELECT 1 FROM subscription_accounts WHERE type = 'system' AND name = '888项目'
  );

INSERT INTO system_push_endpoints (account_id, name, slug, description)
SELECT a.id, '888 项目', '888', '接收 888 项目的系统消息推送'
FROM subscription_accounts a
WHERE a.type = 'system' AND a.name = '888项目'
  AND NOT EXISTS (SELECT 1 FROM system_push_endpoints e WHERE e.slug = '888');

UPDATE system_push_rules r
SET account_id = e.account_id
FROM system_push_endpoints e
WHERE r.endpoint_id = e.id AND e.slug = '888' AND r.account_id <> e.account_id;

UPDATE system_push_tasks t
SET account_id = e.account_id
FROM system_push_endpoints e
WHERE t.endpoint_id = e.id AND e.slug = '888' AND t.account_id <> e.account_id;
