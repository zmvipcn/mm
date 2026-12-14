DO $$
DECLARE
  rec RECORD;
  member_uid INT;
  target_conv BIGINT;
  acct_type VARCHAR(16);
  acct_name VARCHAR(64);
  acct_avatar TEXT;
BEGIN
  UPDATE conversations c
  SET name = a.name, avatar = a.avatar, updated_at = NOW()
  FROM subscription_accounts a
  WHERE c.subscription_id = a.id AND (c.name <> a.name OR c.avatar <> a.avatar);

  FOR rec IN
    SELECT m.id AS msg_id, t.account_id AS account_id
    FROM messages m
    JOIN conversations c ON c.id = m.conversation_id
    JOIN system_push_tasks t ON t.id = NULLIF(m.extra->>'task_id', '')::BIGINT
    WHERE t.account_id > 0 AND COALESCE(c.subscription_id, 0) <> t.account_id
  LOOP
    SELECT cm.user_uid INTO member_uid
    FROM messages m
    JOIN conversation_members cm ON cm.conversation_id = m.conversation_id
    WHERE m.id = rec.msg_id
    ORDER BY cm.user_uid
    LIMIT 1;
    IF member_uid IS NULL THEN
      CONTINUE;
    END IF;

    SELECT c.id INTO target_conv
    FROM conversations c
    JOIN conversation_members cm ON cm.conversation_id = c.id
    WHERE c.subscription_id = rec.account_id AND cm.user_uid = member_uid
    ORDER BY c.id
    LIMIT 1;

    IF target_conv IS NULL THEN
      SELECT type, name, avatar INTO acct_type, acct_name, acct_avatar
      FROM subscription_accounts WHERE id = rec.account_id;
      IF NOT FOUND THEN
        CONTINUE;
      END IF;
      INSERT INTO conversations (type, name, avatar, owner_uid, subscription_id)
      VALUES (CASE WHEN acct_type = 'system' THEN 'system' ELSE 'subscription' END,
              acct_name, acct_avatar, 0, rec.account_id)
      RETURNING id INTO target_conv;
      INSERT INTO conversation_members (conversation_id, user_uid, role)
      VALUES (target_conv, member_uid, 'member');
    END IF;

    UPDATE messages SET conversation_id = target_conv WHERE id = rec.msg_id;
  END LOOP;
END $$;
