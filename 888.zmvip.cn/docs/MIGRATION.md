# 旧站迁移方案

> 旧站 `https://888.zmvip.cn` 当前是线上 ThinkPHP 站点，根目录
> `/www/wwwroot/888.zmvip.cn`，Nginx 配置
> `/www/server/panel/vhost/nginx/888.zmvip.cn.conf`。
> 新项目位于 `/www/wwwroot/mm.zmvip.cn/888.zmvip.cn`，默认不接管域名。
> **本文是执行清单，不代表已经迁移。**

## 1. 迁移原则

- 不直接改旧站目录、旧库、旧 Nginx 配置。
- 先备份，再迁移；每次写新库前保留可恢复点。
- 新旧并行一段时间，最后才切域名。
- 任何一步失败都能通过 DNS/Nginx/数据库备份回滚。
- 用户、消息、文件、配置一个都不能漏。

## 2. 现状盘点

在旧服务器执行并记录：

```bash
cd /www/wwwroot/888.zmvip.cn
cat composer.json | head -60
php think version 2>/dev/null || true
find . -maxdepth 2 -type d | sort | head -40
du -sh .
```

数据库（旧站通常为 MySQL，具体以 `.env`/`config/database.php` 为准，切勿把密码贴到聊天/仓库）：

```bash
mysql --version
# 只查看库名与表清单，不导出密码
mysql -h127.0.0.1 -u<OLD_DB_USER> -p'<OLD_DB_PASSWORD>' -e 'SHOW DATABASES;'
mysql -h127.0.0.1 -u<OLD_DB_USER> -p'<OLD_DB_PASSWORD>' <OLD_DB> -e 'SHOW TABLES;'
```

记录：

- 用户表、会话/消息表、订单/产品表、配置表、上传文件目录。
- 主键类型、外键、软删除字段、时间字段、状态枚举。
- 上传文件存储方式（本地路径/对象存储/URL）。
- 旧站是否有定时任务、支付回调、第三方登录。

建议输出表清单与行数：

```sql
SELECT table_name, table_rows
FROM information_schema.tables
WHERE table_schema = '<OLD_DB>'
ORDER BY table_name;
```

## 3. 备份旧站

### 3.1 数据库

```bash
mkdir -p /root/migrate888
STAMP=$(date +%Y%m%d-%H%M%S)
mysqldump -h127.0.0.1 -u<OLD_DB_USER> -p'<OLD_DB_PASSWORD>' \
  --single-transaction --quick --routines --triggers --events \
  --default-character-set=utf8mb4 \
  <OLD_DB> | gzip > /root/migrate888/old_db_${STAMP}.sql.gz
```

### 3.2 文件

```bash
tar -C /www/wwwroot/888.zmvip.cn -czf /root/migrate888/old_site_${STAMP}.tar.gz \
  --exclude='runtime/cache/*' --exclude='runtime/log/*' .
```

上传目录如果单独挂载/对象存储，要单独备份或记录 URL 映射。

### 3.3 配置

```bash
cp /www/server/panel/vhost/nginx/888.zmvip.cn.conf /root/migrate888/
cp -a /www/wwwroot/888.zmvip.cn/.env /root/migrate888/ 2>/dev/null || true
```

`.env` 含密码，权限 600，不要提交 Git。

## 4. 新环境准备

1. 部署新项目到独立目录（见 `deploy/README.md`），后端 `18081`。
2. 创建 PostgreSQL 库 `cn_zmvip_888` 与同名独立账号。
3. 新站先只开内测入口（可临时用 `Host` 或内网访问），不切 DNS。
4. 确认新站 `/api/healthz`、`/api/readyz`、Web 首页正常。

## 5. 数据映射

### 5.1 用户

| 旧站字段 | 新表 `users` | 说明 |
| --- | --- | --- |
| `id` | `uid` | 建议保留原 ID，便于回滚/对账 |
| `username/account` | `username` | 去重、去空格 |
| `password` | `password_hash` | 旧密码算法需兼容或强制重置 |
| `nickname` | `nickname` | 默认空串 |
| `avatar` | `avatar_url` | 转为相对/对象存储 URL |
| `status` | `status` | 0/1 映射 |
| `created_at` | `created_at` | 统一时区 |

注意：

- 旧密码若不是 bcrypt/argon2，不能直接复用；可先导入标记“需重置”，首次登录引导改密。
- UID 冲突时保留旧 ID，新用户从旧最大值继续分配。
- 管理员、测试账号单独核对。

### 5.2 会话与消息

| 旧站 | 新表 | 说明 |
| --- | --- | --- |
| 会话 ID | `conversations.id` | 保留映射 |
| 类型 | `conversations.kind` | direct/group/system |
| 成员 | `conversation_members` | 去重 |
| 消息类型 | `messages.type` | text/image/video/file/sticker/audio |
| 内容 | `messages.content` | 图片/文件存相对 URL |
| 扩展 | `messages.metadata` | JSONB，保留原字段 |
| 时间 | `created_at` | 统一 UTC/Asia/Shanghai |
| 客户端 ID | `client_id` | 旧站没有则留空 |

迁移顺序：用户 -> 会话 -> 成员 -> 消息（按时间分批）。

### 5.3 文件

- 旧站上传目录整体复制到新站 `uploads/`，保持相对路径。
- 如果旧站用对象存储，先保留原 URL 或做 CDN 回源。
- 消息内容中的绝对域名替换为相对路径或新域名。
- 校验文件数量、总大小、抽样可访问。

### 5.4 配置/产品/订单

旧站业务表（产品、订单、支付、公告等）需要逐表确认：

- 是否继续使用；
- 字段如何映射到新 PostgreSQL；
- 是否只做只读归档。

不要假设所有表都要迁；先列清单，再决定。

## 6. 迁移执行

建议写一次性脚本（可重复执行、带断点），而不是手工 SQL：

```text
scripts/migrate/
├── 01_users
├── 02_conversations
├── 03_messages
├── 04_files
└── 05_verify
```

原则：

- 每批固定条数（如 500/1000），记录最后 ID/时间。
- 写 PostgreSQL 用事务，失败可重试。
- 用 `client_id`/旧 ID 唯一键保证幂等。
- 迁移日志单独保存，记录成功/跳过/失败数量。
- 不在业务高峰期跑全量。

## 7. 切换步骤

### 7.1 预切换

- [ ] 旧库/旧文件最新备份完成并校验。
- [ ] 新站内测通过：登录、列表、消息、图片、管理功能。
- [ ] 数据行数对账：用户、会话、消息、文件。
- [ ] Nginx 新配置已准备，`nginx -t` 通过。
- [ ] 回滚命令已写在纸上/终端里。
- [ ] DNS TTL 提前降低（如 300 秒）。

### 7.2 冻结旧站写入

```bash
# 低峰执行；先确认没有正在处理的支付/回调
systemctl stop <旧站 PHP-FPM 或维护模式>
# 或把旧站 Nginx 切到维护页
```

### 7.3 最终增量

- 再跑一次增量迁移，补齐冻结前的新数据。
- 对账行数与最新消息时间。
- 复制最终上传文件。

### 7.4 切换

```bash
cd /www/wwwroot/mm.zmvip.cn/888.zmvip.cn
CUTOVER=1 bash deploy/install.sh
```

脚本会：

1. 备份旧 Nginx 配置到 `888.zmvip.cn.conf.bak-<时间>`。
2. 安装新配置，`nginx -t`，reload。
3. 旧站目录与数据库保持不动。

如果 DNS 指向同一台服务器，不需要改 DNS；如果换服务器，切换 A 记录。

### 7.5 切换后验证

- `https://888.zmvip.cn/`、`/api/healthz`、`/api/readyz`。
- 旧账号登录（或重置密码流程）。
- 会话/消息/文件抽查。
- 旧站管理后台是否还需要保留只读入口。
- 日志无 5xx、数据库连接正常、磁盘正常。

## 8. 回滚

### 8.1 快速回滚（Nginx）

```bash
cp -a /www/server/panel/vhost/nginx/888.zmvip.cn.conf.bak-<时间> \
  /www/server/panel/vhost/nginx/888.zmvip.cn.conf
nginx -t && systemctl reload nginx
systemctl stop zmvip888-server
```

旧站目录未动，旧库未动，恢复 Nginx 即可。

### 8.2 数据回滚

如果新站已写入新数据，先保存新库：

```bash
pg_dump ... cn_zmvip_888 > /root/migrate888/new_before_rollback.sql
```

再决定：

- 新数据可丢弃：直接回旧站（旧库未被修改）。
- 新数据需保留：把新库增量导回旧库（需字段兼容），或人工合并。

### 8.3 文件回滚

旧站 `uploads/` 未覆盖，回滚 Nginx 后继续可用。不要把新站文件直接覆盖旧站目录。

## 9. 迁移后

- 旧站保留 7～30 天，确认无回滚需求后再清理。
- 旧库做最终归档，至少保留 90 天。
- 新站配置 PostgreSQL 每日备份 + 异地备份。
- 更新监控、证书续签、日志轮转。
- 更新 APP/Web 的 API 地址（若域名变化）。
- 轮换迁移过程中暴露的临时密码/Token。

## 10. 风险与注意事项

| 风险 | 处理 |
| --- | --- |
| 旧密码算法不兼容 | 标记需重置，首次登录改密；不要明文存密码 |
| 文件路径/域名写死 | 迁移前全局搜索旧域名，替换为相对路径 |
| 消息时间/时区错乱 | 统一转换为 Asia/Shanghai 或 UTC，前后端一致 |
| UID/主键冲突 | 保留旧 ID，建立映射表 |
| 重复迁移 | 用唯一键 + 幂等脚本，记录断点 |
| 旧站仍有写入 | 最终增量前冻结；否则会丢消息 |
| Nginx 配置混用 | 旧站整份备份，新配置整份替换；不要手工拼接 PHP 规则 |
| 云 PostgreSQL 白名单 | 切换前确认新服务器出口 IP 已放行 |
| DuckDB 本地数据 | 切换后 APP 需清本地缓存/重新同步，避免旧游标 |
| 回滚丢新数据 | 回滚前先 `pg_dump` 新库 |

## 11. 待办

- [ ] 确认旧站数据库类型、库名、表清单。
- [ ] 确认旧站上传文件存储方式与总量。
- [ ] 确认产品/订单/支付等业务是否继续。
- [ ] 确认新站域名、证书、云 PostgreSQL 供应商。
- [ ] 编写并演练迁移脚本。
- [ ] 准备内测账号与验收清单。
