INSERT INTO subscription_accounts (name, avatar, description, type, status, sort)
SELECT '逐梦记工天', '', '逐梦记工天项目系统通知', 'system', 1, 20
WHERE NOT EXISTS (
  SELECT 1 FROM subscription_accounts WHERE type = 'system' AND name = '逐梦记工天'
);

INSERT INTO system_push_endpoints (account_id, name, slug, description)
SELECT a.id, '逐梦记工天', 'zmjg', '接收逐梦记工天项目的消息与提醒'
FROM subscription_accounts a
WHERE a.type = 'system' AND a.name = '逐梦记工天'
  AND NOT EXISTS (SELECT 1 FROM system_push_endpoints e WHERE e.slug = 'zmjg');

INSERT INTO system_push_rules
  (account_id, endpoint_id, name, event_key, enabled, mode, title_template, content_template, link, target_scope)
SELECT e.account_id, e.id, '基金经理每日盈亏提醒（30分钟后）', 'fund.daily.notice', 1, 'immediate',
  '{{title}}', '{{content}}', '', 'request'
FROM system_push_endpoints e
WHERE e.slug = '888'
  AND NOT EXISTS (
    SELECT 1 FROM system_push_rules r
    WHERE r.account_id = e.account_id AND r.event_key = 'fund.daily.notice'
  );
