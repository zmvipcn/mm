# MM 迁移手册

> 适用场景：把 MM 从旧服务器迁移到新服务器、同机重装、或从旧版本升级到当前版本。
> 日常部署与故障排查见 [DEPLOYMENT.md](DEPLOYMENT.md)。
> 本文不包含真实密码、JWT 密钥、签名口令；所有 `<...>` 为占位符。


> **2026-12-10 生产变更：MM 已切换为 PostgreSQL `mm_zmvip_cn`（`DB_DRIVER=postgres`），
> MySQL 库保留为回滚备份，不再作为生产写入库。** 新环境请优先按下文 PostgreSQL 段落配置；
> 手机端本地缓存使用 SQLite（Android/iOS/鸿蒙均为 `mm_cache.db` 或 `mm_cache` 本地库）。迁移/回滚细节见
> [MIGRATION.md](MIGRATION.md) 的“PostgreSQL 切换”章节。

## 1. 迁移范围

一次完整迁移必须覆盖以下内容，缺一不可：

| 类别 | 路径/对象 | 说明 |
| --- | --- | --- |
| 数据库 | MySQL `mm_zmvip_cn` | 用户、会话、消息、钱包、版本、密钥、公告等 |
| 用户上传 | `/www/wwwroot/mm.zmvip.cn/uploads/` | 聊天图片/视频/文件 |
| APP 下载 | `/www/wwwroot/mm.zmvip.cn/downloads/` | 历史安装包与 latest |
| 管理端包 | `server/private/admin-apps/` | 不公开的管理端安装包 |
| 签名材料 | `/www/wwwroot/mm.zmvip.cn/keys/` | Android 发布密钥，丢失无法覆盖升级 |
| 运行配置 | `server/.env` | 数据库/Redis/JWT/路径/域名 |
| 后端 | `server/bin/mm-server` | 建议带二进制迁移，确保版本一致 |
| Web | `web/dist/` | 或在新机重新构建 |
| 客户端源码 | `app/` | 不含签名/构建产物 |
| 部署配置 | `deploy/`、Nginx、systemd | 模板 + 线上实际配置 |
| 证书 | `*.zmvip.cn` | 可在新机重新申请或安全拷贝 |
| 计划任务 | 备份、证书续签 | 宝塔计划任务/证书续签 |

不需要迁移：

- Redis 中的在线状态、临时缓存；可以空库启动。若保留会话缓存，迁移前 `SAVE` 并复制 `dump.rdb`，但非必需。
- `build/`、`.gradle/`、`node_modules/` 等构建产物。
- 旧日志（如需审计可单独归档）。

## 2. 迁移前检查

### 2.1 信息盘点

在旧服务器执行并记录：

```bash
hostname -f
cat /etc/os-release
uname -a
nproc && free -h && df -h
nginx -v
mysql --version
redis-server --version
systemctl status mm-server --no-pager
cat /www/wwwroot/mm.zmvip.cn/server/.env | sed 's/=.*/=***/'   # 只看键名
ss -ltnp | grep -E ':(80|443|3306|6379|18080)\b'
du -sh /www/wwwroot/mm.zmvip.cn/{uploads,downloads,keys,app,web/dist,server/private}
```

记录当前 APP 最新版本、后台记录数、用户/消息数量，迁移后对比：

```sql
SELECT COUNT(*) AS users FROM users;
SELECT COUNT(*) AS conversations FROM conversations;
SELECT COUNT(*) AS messages FROM messages;
SELECT COUNT(*) AS app_releases FROM app_releases;
SELECT COUNT(*) AS api_keys FROM api_keys;
SELECT id, platform, version, build, status FROM app_releases ORDER BY id DESC LIMIT 10;
```

### 2.2 目标机要求

- AlmaLinux/RHEL 9 或同等 Linux，x86_64。
- 2 vCPU / 2 GB RAM 起步；磁盘 ≥ 5 GB 可用（当前下载包约 739 MB，且会持续增长）。
- 可安装 Nginx 1.26+、MySQL 8.0+、Redis 7+；或使用宝塔面板。
- 80/443 可开放；22 仅运维来源。
- 时区 `Asia/Shanghai`，时间同步正常（JWT、日志、证书依赖时间）。
- 不需要安装 Go/Node/JDK 即可运行；只有需要在服务器构建时才安装。

### 2.3 变更窗口与回滚准备

- 提前 24 小时把 DNS TTL 降到 300 秒。
- 选择低峰窗口，通知用户短暂维护。
- 旧服务器**不要销毁**，至少保留到新服务器稳定运行 3～7 天。
- 准备回滚：DNS 改回、旧服务重启、必要时恢复旧库备份。
- 先做一次全量备份并验证可解压/可导入。

## 3. 备份旧环境

### 3.1 数据库

```bash
mkdir -p /root/migrate
STAMP=$(date +%Y%m%d-%H%M%S)
mysqldump -h127.0.0.1 -u<DB_USER> -p'<DB_PASSWORD>' \
  --single-transaction --quick --no-tablespaces \
  --routines --triggers --events \
  --default-character-set=utf8mb4 \
  mm_zmvip_cn | gzip > /root/migrate/mm_db_${STAMP}.sql.gz
```

校验：

```bash
ls -lh /root/migrate/mm_db_${STAMP}.sql.gz
zgrep -c 'CREATE TABLE' /root/migrate/mm_db_${STAMP}.sql.gz
zgrep -m1 'CREATE TABLE `users`' /root/migrate/mm_db_${STAMP}.sql.gz
```

建议再做一次一致性校验（可选）：

```sql
CHECKSUM TABLE users, conversations, messages, app_releases, api_keys;
```

### 3.2 文件

优先 `rsync`（可续传、保留权限）：

```bash
rsync -aH --numeric-ids --info=progress2 \
  /www/wwwroot/mm.zmvip.cn/uploads/ \
  root@<NEW_SERVER>:/www/wwwroot/mm.zmvip.cn/uploads/

rsync -aH --numeric-ids --info=progress2 \
  /www/wwwroot/mm.zmvip.cn/downloads/ \
  root@<NEW_SERVER>:/www/wwwroot/mm.zmvip.cn/downloads/
```

其他目录：

```bash
rsync -aH --numeric-ids \
  /www/wwwroot/mm.zmvip.cn/keys/ \
  root@<NEW_SERVER>:/www/wwwroot/mm.zmvip.cn/keys/

rsync -aH --numeric-ids \
  /www/wwwroot/mm.zmvip.cn/server/private/ \
  root@<NEW_SERVER>:/www/wwwroot/mm.zmvip.cn/server/private/

rsync -aH --numeric-ids \
  /www/wwwroot/mm.zmvip.cn/app/ \
  root@<NEW_SERVER>:/www/wwwroot/mm.zmvip.cn/app/

rsync -aH --numeric-ids \
  /www/wwwroot/mm.zmvip.cn/web/dist/ \
  root@<NEW_SERVER>:/www/wwwroot/mm.zmvip.cn/web/dist/

rsync -aH --numeric-ids \
  /www/wwwroot/mm.zmvip.cn/server/bin/ \
  root@<NEW_SERVER>:/www/wwwroot/mm.zmvip.cn/server/bin/
```

配置与敏感文件单独传（不要经过公共临时目录）：

```bash
scp /www/wwwroot/mm.zmvip.cn/server/.env \
  root@<NEW_SERVER>:/www/wwwroot/mm.zmvip.cn/server/.env
```

大文件多时先跑一次 rsync，切流前再跑一次增量，最后停旧服务再跑最终增量。

### 3.3 敏感材料校验

```bash
sha256sum /www/wwwroot/mm.zmvip.cn/keys/android-release.jks
sha256sum /www/wwwroot/mm.zmvip.cn/server/.env
ls -l /www/wwwroot/mm.zmvip.cn/keys/
```

**Android 签名密钥必须原样迁移。** 换密钥会导致所有已安装用户无法覆盖升级，只能卸载重装并丢本地数据。至少保留三份离线副本。

### 3.4 旧环境配置留档

```bash
cp /www/server/panel/vhost/nginx/mm.zmvip.cn.conf /root/migrate/
cp /etc/systemd/system/mm-server.service /root/migrate/
crontab -l > /root/migrate/crontab.txt 2>/dev/null || true
```

如果使用宝塔，记录：

- 站点配置、证书路径/续签方式。
- MySQL/Redis 版本与启动方式。
- 防火墙/安全组规则。
- 计划任务（数据库备份、证书续签）。

## 4. 新服务器初始化

### 4.1 基础环境

参考 `DEPLOYMENT.md` 第 5 节。最少执行：

```bash
timedatectl set-timezone Asia/Shanghai
id www || useradd -r -s /sbin/nologin www
mkdir -p /www/wwwroot/mm.zmvip.cn/{web/dist,server/bin,server/private,uploads,downloads,keys,logs,app}
```

安装 Nginx/MySQL/Redis（宝塔或 dnf）。确认版本满足要求。

### 4.2 创建数据库并导入

```sql
CREATE DATABASE mm_zmvip_cn CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
CREATE USER 'mm_zmvip_cn'@'127.0.0.1' IDENTIFIED BY '<DB_PASSWORD>';
GRANT ALL PRIVILEGES ON mm_zmvip_cn.* TO 'mm_zmvip_cn'@'127.0.0.1';
FLUSH PRIVILEGES;
```

导入：

```bash
gunzip -c /root/migrate/mm_db_<STAMP>.sql.gz | \
  mysql -h127.0.0.1 -u<DB_USER> -p'<DB_PASSWORD>' \
  --default-character-set=utf8mb4 mm_zmvip_cn
```

校验：

```sql
USE mm_zmvip_cn;
SHOW TABLES;
SELECT COUNT(*) FROM users;
SELECT COUNT(*) FROM conversations;
SELECT COUNT(*) FROM messages;
SELECT COUNT(*) FROM app_releases;
SELECT COUNT(*) FROM api_keys;
```

表数量应与旧库一致（当前基线 16 张表）。若使用旧版本备份，表可能较少，后端启动时会自动补齐迁移。

### 4.3 恢复文件与配置

把第 3 节传输的文件放到新机对应路径，然后统一权限：

```bash
chown -R www:www /www/wwwroot/mm.zmvip.cn
chmod 600 /www/wwwroot/mm.zmvip.cn/server/.env
chmod 700 /www/wwwroot/mm.zmvip.cn/keys
find /www/wwwroot/mm.zmvip.cn/uploads /www/wwwroot/mm.zmvip.cn/downloads -type d -exec chmod 755 {} \;
find /www/wwwroot/mm.zmvip.cn/uploads /www/wwwroot/mm.zmvip.cn/downloads -type f -exec chmod 644 {} \;
chmod 755 /www/wwwroot/mm.zmvip.cn/server/bin/mm-server
```

检查 `.env`：

- `APP_HOST=127.0.0.1`、`APP_PORT=18080`。
- `MYSQL_DSN` 指向新库/新密码。
- `REDIS_ADDR`、`REDIS_PASSWORD` 正确。
- `UPLOAD_DIR`、`DOWNLOAD_DIR`、`PRIVATE_DIR` 为绝对路径，且目录存在。
- `PUBLIC_BASE_URL`、`CORS_ORIGINS` 与新域名一致。
- **保留旧 `JWT_SECRET`** 可让已登录用户继续有效；更换会强制全体重新登录。
- `ADMIN_PASSWORD` 不影响已导入的 UID 1000；仅在库中没有 1000 时用于初始化。

### 4.4 Nginx 与 systemd

```bash
# 复制或重新生成配置
install -m 644 /root/migrate/mm.zmvip.cn.conf \
  /www/server/panel/vhost/nginx/mm.zmvip.cn.conf
install -m 644 /www/wwwroot/mm.zmvip.cn/deploy/systemd/mm-server.service \
  /etc/systemd/system/mm-server.service

systemctl daemon-reload
systemctl enable mm-server
nginx -t
```

如果域名/IP 改变，修改：

- Nginx `server_name`。
- 证书路径/证书域名。
- `.env` 的 `PUBLIC_BASE_URL`、`CORS_ORIGINS`。
- 客户端内置 API base URL（重新构建客户端时）。
- 开放 API 密钥绑定的安全域名、公告站点配置。

### 4.5 证书

两种方式：

1. **新申请**（推荐）：在宝塔用 DNS-01 申请 `*.zmvip.cn`，把证书放到相同路径，或修改 Nginx 路径。
2. **拷贝旧证书**：仅 root 可读，传输后删除临时文件；确认私钥未泄露。

检查：

```bash
openssl x509 -in /www/server/panel/vhost/cert/888.zmvip.cn/fullchain.pem -noout -dates -subject
nginx -t
```

## 5. 切换步骤

### 5.1 最终增量与停写

低峰执行：

```bash
# 1) 旧库再备份一次
mysqldump ... > /root/migrate/mm_db_final.sql.gz

# 2) 停旧后端，防止继续写入
systemctl stop mm-server

# 3) 最终文件增量
rsync -aH --numeric-ids /www/wwwroot/mm.zmvip.cn/uploads/ New:/.../uploads/
rsync -aH --numeric-ids /www/wwwroot/mm.zmvip.cn/downloads/ New:/.../downloads/
```

如果停机窗口内无法完成大文件同步，可让旧服务继续只读/短暂维护页；本次数据量较小，通常几分钟内可完成。

### 5.2 启动新服务

```bash
systemctl start mm-server
systemctl status mm-server --no-pager
journalctl -u mm-server -n 100 --no-pager
ss -ltnp | grep 18080
curl -s http://127.0.0.1:18080/healthz
```

首次启动会执行内嵌迁移。确认无 `migration ...` 报错；如失败，按第 8 节回滚。

### 5.3 DNS 切换

- 把 `mm.zmvip.cn` A 记录指向新服务器 IP。
- TTL 已提前降低，通常几分钟生效。
- 用 `dig`/在线工具确认解析：

```bash
dig +short mm.zmvip.cn
curl -sI https://mm.zmvip.cn/
```

- 旧服务器保持在线（可停后端或返回维护页）至少 24～72 小时，便于回滚。
- 确认新服务器安全组/防火墙开放 80/443，且 18080/3306/6379 未对公网开放。

### 5.4 应用配置

如果域名不变：客户端无需改配置。若域名变化，需要：

- 重新构建 Web（`PUBLIC_BASE_URL`/接口地址）。
- 重新构建 Android/Harmony/iOS 客户端（base URL）。
- 更新管理后台开放 API 密钥的安全域名。
- 更新公告站点、APP 推送 `target_site` 绑定。
- 检查数据库中是否存有旧域名绝对地址：

```sql
SELECT id, file_url FROM app_releases WHERE file_url LIKE '%<OLD_DOMAIN>%';
SELECT id, content FROM messages WHERE content LIKE '%<OLD_DOMAIN>%' LIMIT 20;
```

上传资源通常存相对路径 `/uploads/...`，域名变化一般无需改库；仍需抽查。

## 6. 迁移后验证

### 6.1 服务与页面

```bash
systemctl is-active mm-server
curl -s http://127.0.0.1:18080/healthz
curl -s https://mm.zmvip.cn/api/healthz
curl -sI https://mm.zmvip.cn/
curl -sI https://mm.zmvip.cn/admin
curl -sI https://mm.zmvip.cn/download
```

### 6.2 业务

用测试账号 `1001` 和管理员实际验证：

- 登录、退出、修改资料。
- 好友列表、会话列表、未读数。
- 文本、图片、视频、文件、贴纸消息。
- WebSocket 实时收发、正在输入、断线重连。
- 上传文件可通过 `/uploads/...` 访问。
- 管理后台：用户、文件、客户端版本、系统信息、公告、API 密钥、反馈。
- 钱包余额/交易记录与旧库一致（如有使用）。
- APP 版本检查：`/api/app/latest?platform=android&group=all` 返回正确版本。
- 公共下载 latest 与后台上传包 SHA256 一致。
- 管理端安装包私有下载正常，未出现在公共下载页。

### 6.3 数据对比

```sql
SELECT COUNT(*) FROM users;
SELECT COUNT(*) FROM conversations;
SELECT COUNT(*) FROM messages;
SELECT COUNT(*) FROM app_releases;
SELECT COUNT(*) FROM api_keys;
```

与旧库记录对比；抽样检查最近消息、最新 APP 版本、上传文件路径。

### 6.4 客户端

- Android 用户端/管理端登录、聊天、上传、视频播放、应用内更新。
- 若换域名，确认客户端 base URL、证书、WebView 不拦截。
- 若换签名（不应该发生），覆盖安装会失败，需立即排查。

## 7. 迁移后收尾

- 在新服务器配置数据库每日备份 + 异地备份。
- 配置证书自动续签。
- 配置监控（磁盘、5xx、后端存活、证书到期）。
- 确认 Nginx/系统日志轮转。
- 旧服务器保留 3～7 天后下线；下线前再做一次最终备份。
- 更新文档中的服务器 IP、路径、版本。
- 轮换迁移过程中暴露过的临时密码/token。
- 若迁移期间更换了 `JWT_SECRET`，通知用户重新登录。

## 8. 回滚方案

### 8.1 快速回滚（推荐）

DNS 未稳定或刚切换：

1. DNS 改回旧服务器 IP（TTL 已降低，恢复较快）。
2. 启动旧后端：`systemctl start mm-server`。
3. 确认旧站点 `/api/healthz` 正常。
4. 新服务器停止写入，保留现场用于排查。

### 8.2 数据回滚

如果新服务器已经接受写入，直接回旧库会丢新数据：

```bash
# 先保存新库，避免二次丢失
mysqldump ... mm_zmvip_cn | gzip > /root/migrate/mm_db_new_before_rollback.sql.gz
```

然后二选一：

- 把新库导回旧服务器（需要旧代码兼容新表结构；通常可以，因为迁移是向后兼容的）。
- 或接受切换后的数据丢失，使用切换前备份恢复旧库。

**注意：数据库迁移是向前的，不能靠执行 SQL 回退。** 回滚版本必须同时回滚二进制/数据库备份。

### 8.3 文件回滚

`uploads/`、`downloads/` 以旧服务器为准；新服务器新增文件如需保留，先单独打包。签名文件不要覆盖错版本。

## 9. 常见迁移问题

### 9.1 导入后中文乱码

- 导入/导出都加 `--default-character-set=utf8mb4`。
- 库/表/连接使用 `utf8mb4`；DSN 带 `charset=utf8mb4`。
- 不要用 `latin1` 客户端导入。

### 9.2 `Access denied` / 账号 host 不匹配

- DSN 用 `127.0.0.1` 时，账号需存在 `'user'@'127.0.0.1'`。
- 可同时创建 `'user'@'localhost'`，或把 DSN 改成 socket。
- 确认密码特殊字符已正确转义/编码。

### 9.3 启动时迁移报错

- 先恢复数据库备份，保留日志。
- 检查 MySQL 版本、字符集、列是否已存在、ENUM 值是否兼容。
- 迁移器按 `;` 切分，不支持含分号的存储过程；把复杂 SQL 拆成多条。
- DDL 不可回滚，不要手工“补一半”；修复后重新走发布流程。

### 9.4 页面 502 / 后端反复重启

- `journalctl -u mm-server -n 100` 看是 DB、Redis、端口还是权限。
- 确认 `.env` 路径、权限、属主。
- 确认 `APP_HOST=127.0.0.1`，Nginx 代理到同一端口。
- Redis 无 systemd 时重启机器不会自启，需手动启动或配置 unit。

### 9.5 上传文件 404 / 权限拒绝

- `/uploads/` alias 末尾斜杠、目录存在、属主 `www:www`。
- 上传文件是否随迁移完整复制（`rsync -aH`）。
- SELinux 是否阻止 Nginx 读取（`ausearch`/`setenforce 0` 仅用于排查）。
- 不要只迁数据库不迁 `uploads/`。

### 9.6 图片/视频打不开

- 数据库存的是相对 `/uploads/...`；确认文件存在且 Nginx 可读。
- 视频格式/编码不被客户端支持；上传扩展名白名单不等于编码兼容。
- WebView 明文 HTTP 会被拦截；必须 HTTPS。

### 9.7 APP 检测不到更新

- 后台版本状态必须 `published`，分组匹配（`all` 最稳）。
- `build` 必须大于客户端；同版本号按 build 比较。
- `target_site` 非 0 只对绑定站点开放；主站最新接口只查 `target_site=0`。
- 确认 `/api/app/latest` 返回的是新记录，且 latest 静态包已替换。
- 客户端缓存/旧域名/代理也可能导致。

### 9.8 覆盖安装失败

- 签名必须一致；检查 `apksigner verify --print-certs`。
- `versionCode` 必须递增。
- 不能发 debug 包；不能使用另一台机器生成的 keystore。
- 密钥丢失只能卸载重装，提前多副本备份。

### 9.9 证书/域名问题

- 证书必须覆盖新域名；通配符证书只覆盖一级子域。
- 换域名后检查 `.env`、Nginx、客户端 base URL。
- 证书私钥权限 600，目录 700；不要放 web 根目录。

### 9.10 磁盘空间不足

- 迁移前 `df -h`，至少预留 2 倍下载目录空间用于临时包。
- 导入数据库、解压文件、旧备份同时存在容易打满。
- 清理旧 `dist.bak-*`、`mm-server.bak-*`、旧 APK 前先确认可回滚。
- 数据库备份不要只留在同一块盘。

### 9.11 时间不同步

- 证书校验、JWT、日志排序都依赖时间。
- `timedatectl` 确认 NTP 同步；容器/云主机注意宿主机时间。

### 9.12 迁移后管理端白屏/高度异常

- 确认使用 HTTPS；WebView 会拦截明文 HTTP。
- 检查 `--app-height` 是否被正确写入；管理端有原生高度兜底。
- 用 `chrome://inspect` 查看控制台与资源加载。
- 清 WebView 缓存/重启 APP 再试。

## 10. 迁移检查清单

### 迁移前

- [ ] 记录旧版本、表数量、关键表行数、最新 APP 版本。
- [ ] 数据库全量备份并校验可解压。
- [ ] `uploads/`、`downloads/`、`keys/`、`server/private/`、`app/`、`web/dist/` 已备份/同步。
- [ ] `.env` 与签名材料安全传输并校验 SHA256。
- [ ] 新服务器依赖、目录、用户、时区、防火墙就绪。
- [ ] DNS TTL 已降低，回滚方案明确。

### 切换时

- [ ] 旧服务停止写入，最终增量完成。
- [ ] 新库导入并校验行数。
- [ ] 新服务启动无迁移错误，监听 `127.0.0.1:18080`。
- [ ] Nginx `-t` 通过，证书正确。
- [ ] DNS 切换并确认解析。

### 切换后

- [ ] `/`、`/admin`、`/download`、`/api/healthz` 正常。
- [ ] 测试账号登录、聊天、上传、WebSocket 正常。
- [ ] 管理后台用户/文件/版本/系统信息正常。
- [ ] APP latest 与静态包 SHA256 一致。
- [ ] 数据库备份、证书续签、监控已配置。
- [ ] 旧服务器保留，未销毁。
- [ ] 文档中的 IP/路径/版本已更新。

## PostgreSQL 切换（2026-12-10）

生产已从 MySQL 切到本机 PostgreSQL 18.7，源码现仅支持 PostgreSQL。`server/.env` 关键配置：

```bash
DATABASE_URL=postgres://mm_zmvip_cn:<PASSWORD>@127.0.0.1:5432/mm_zmvip_cn?sslmode=disable
```

切换要点：

1. PG 角色/库 `mm_zmvip_cn`，密码只写在服务器 `server/.env`（600），不入库。
2. 后端启动时自动执行 `server/internal/db/migrations_pg/001_schema.sql`；数据由 `cmd/migrate-pg` 从 MySQL 一次性复制。
3. `mm-server.service` 的 `After=` 已加入 `postgresql.service`。
4. 切换前备份在 `/root/migrate-mm/`（MySQL dump、旧 `.env`、旧二进制）；旧 MySQL 库未删除，可回滚。
5. 回滚：恢复 cutover 前的旧二进制与对应 `.env`，重启 `mm-server`；当前源码已不再编译 MySQL 驱动。
6. 手机端本地缓存改为 SQLite：Android/iOS 使用 `mm_cache.db`、鸿蒙使用 `mm_cache` 关系库（`cache_entries` 表），不再写 JSON 文件。
