INSERT INTO subscription_accounts (name, avatar, description, type, status, sort)
SELECT '888项目', '', '888 项目系统通知', 'system', 1, 10
WHERE NOT EXISTS (
  SELECT 1 FROM subscription_accounts WHERE type = 'system' AND name = '888项目'
);

UPDATE system_push_endpoints e
SET account_id = (
  SELECT id FROM subscription_accounts
  WHERE type = 'system' AND name = '888项目'
  ORDER BY id ASC LIMIT 1
)
WHERE e.slug = '888';

UPDATE system_push_rules r
SET account_id = e.account_id
FROM system_push_endpoints e
WHERE r.endpoint_id = e.id AND e.slug = '888' AND r.account_id <> e.account_id;

UPDATE system_push_tasks t
SET account_id = e.account_id
FROM system_push_endpoints e
WHERE t.endpoint_id = e.id AND e.slug = '888' AND t.account_id <> e.account_id;
