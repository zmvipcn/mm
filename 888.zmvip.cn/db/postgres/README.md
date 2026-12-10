# PostgreSQL 云端数据库

服务端默认使用 PostgreSQL。表结构由后端启动时自动执行（`server/internal/db/migrations/*.sql`，内嵌到二进制），无需手工导入。

## 首次初始化

在 PostgreSQL 实例上创建独立库与账号（示例，密码请自行替换）：

```sql
CREATE USER "888_zmvip_cn" WITH PASSWORD '<strong-password>';
CREATE DATABASE "888_zmvip_cn" OWNER "888_zmvip_cn" ENCODING 'UTF8';
```

然后把连接串写入服务端 `.env`（权限 600）：

```env
DATABASE_URL=postgres://888_zmvip_cn:<strong-password>@127.0.0.1:5432/888_zmvip_cn?sslmode=disable
AUTO_MIGRATE=true
```

若使用云厂商托管 PostgreSQL，请把 `127.0.0.1:5432` 换成实例内网地址，并按厂商要求调整 `sslmode`（通常为 `require`），同时在白名单中加入应用服务器出口 IP。

## 表结构

`001_init.sql` 初始化以下表：

- `users`：用户，`uid` 保留旧站数字 ID，`account` 唯一。
- `conversations` / `conversation_members`：会话与成员。
- `messages`：消息，`client_id` 唯一用于端侧幂等去重，`metadata` 为 JSONB。
- `app_settings`：站点配置键值。
- `schema_migrations`：后端自动维护的迁移记录。

## 验证

```bash
curl -s http://127.0.0.1:18081/api/readyz
curl -s http://127.0.0.1:18081/api/site/config
```

`readyz` 返回 `{"code":0,...}` 表示数据库连通且迁移完成。

## 备份

```bash
PGPASSWORD='<password>' pg_dump -h 127.0.0.1 -U "888_zmvip_cn" -d "888_zmvip_cn" -Fc \
  -f /www/backup/888_zmvip_cn-$(date +%Y%m%d%H%M%S).dump
```

恢复前先停 `zmvip888-server`，恢复后重启并检查 `/api/readyz`。
