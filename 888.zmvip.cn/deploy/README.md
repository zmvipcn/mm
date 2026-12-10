# 部署说明

## 域名状态（已切换）

`888.zmvip.cn` 已切换为新站（2026-12-11）。旧 ThinkPHP 站仍保留在
`888x.zmvip.cn`，根目录 `/www/wwwroot/888.zmvip.cn` 只读、不要改动。

新站部署位置：

- 站点目录：`/www/wwwroot/mm.zmvip.cn/888.zmvip.cn`
- Nginx root：`/www/wwwroot/mm.zmvip.cn/888.zmvip.cn/web/dist`
- 后端服务：`zmvip888-server`，监听 `127.0.0.1:18081`
- Nginx 配置：`/www/server/panel/vhost/nginx/888.zmvip.cn.conf`
- 配置模板：`deploy/nginx/888.zmvip.cn.new.conf`（与线上一致）

## 当前状态

- 域名：`https://888.zmvip.cn/` → 新站；`https://888x.zmvip.cn/` → 旧站（未改）
- 数据库：本机 PostgreSQL 18，库/角色 `cn_zmvip_888`，连接串仅在 `server/.env`（600）
- 已验证：`/api/healthz`、登录 `1001/zmvip1001`、`/api/overview`、`/api/admin/overview`
- 日常发布只需同步 `web/dist` 与 `server/bin/zmvip888-server` 并重启服务，不要重复执行 `CUTOVER=1`

## 目录

```text
/www/wwwroot/mm.zmvip.cn/888.zmvip.cn/
├── web/dist/                         Nginx root
├── server/bin/zmvip888-server        Go 二进制
├── server/.env                       PostgreSQL 连接串等，600
├── server/private/
├── uploads/
├── downloads/
└── logs/
```

## 依赖

- Nginx 1.26+（宝塔）
- PostgreSQL 14+（云端或本机）
- 现有通配符证书 `/www/server/panel/vhost/cert/888.zmvip.cn/`
- 服务器不需要 Go/Node；可在开发机构建后上传

## 首次部署

### 1. 准备 PostgreSQL

```sql
CREATE USER cn_zmvip_888 WITH PASSWORD '<DB_PASSWORD>';
CREATE DATABASE cn_zmvip_888 OWNER cn_zmvip_888 ENCODING 'UTF8';
```

如果是云数据库，确认服务器出口 IP 已加入白名单，并启用 TLS：

```text
postgres://cn_zmvip_888:<PASSWORD>@<PG_HOST>:5432/cn_zmvip_888?sslmode=require
```

### 2. 构建

```bash
cd web
npm ci
npm run build

cd ../server
CGO_ENABLED=0 GOOS=linux GOARCH=amd64 \
  go build -trimpath -ldflags "-s -w" -o bin/zmvip888-server ./cmd/server
```

### 3. 上传到独立目录

```bash
rsync -a web/dist/ root@<SERVER>:/www/wwwroot/mm.zmvip.cn/888.zmvip.cn/web/dist/
rsync -a server/bin/zmvip888-server root@<SERVER>:/www/wwwroot/mm.zmvip.cn/888.zmvip.cn/server/bin/
rsync -a deploy/ root@<SERVER>:/www/wwwroot/mm.zmvip.cn/888.zmvip.cn/deploy/
```

### 4. 安装（不切换域名）

```bash
ssh root@<SERVER>
cd /www/wwwroot/mm.zmvip.cn/888.zmvip.cn
DATABASE_URL='postgres://cn_zmvip_888:<PASSWORD>@127.0.0.1:5432/cn_zmvip_888?sslmode=disable' \
  bash deploy/install.sh
```

脚本会：

1. 创建目录，生成 `server/.env`（已存在不覆盖）。
2. 安装并启动 `zmvip888-server`。
3. 本机健康检查 `127.0.0.1:18081/api/healthz`。
4. 默认**不修改** Nginx，不接管 `888.zmvip.cn`。

此时后端仅本机可达；对外仍需 Nginx 切换。

### 5. 切换前验证

```bash
systemctl status zmvip888-server --no-pager
journalctl -u zmvip888-server -n 80 --no-pager
curl -s http://127.0.0.1:18081/api/healthz
curl -s http://127.0.0.1:18081/api/readyz
curl -s http://127.0.0.1:18081/api/site/config
```

### 6. 切换 Nginx

确认旧站已完整备份、数据迁移已验收后：

```bash
cd /www/wwwroot/mm.zmvip.cn/888.zmvip.cn
CUTOVER=1 bash deploy/install.sh
```

脚本会先备份旧 Nginx 配置为
`/www/server/panel/vhost/nginx/888.zmvip.cn.conf.bak-<时间>`，再安装新配置，
`nginx -t` 通过后 reload。

回滚：

```bash
cp -a /www/server/panel/vhost/nginx/888.zmvip.cn.conf.bak-<时间> \
  /www/server/panel/vhost/nginx/888.zmvip.cn.conf
nginx -t && systemctl reload nginx
systemctl stop zmvip888-server
```

## 环境变量

`server/.env`：

```dotenv
APP_ENV=production
APP_ADDR=127.0.0.1:18081
DATABASE_URL=postgres://cn_zmvip_888:<PASSWORD>@<PG_HOST>:5432/cn_zmvip_888?sslmode=require
AUTO_MIGRATE=true
PUBLIC_URL=https://888.zmvip.cn
CORS_ORIGINS=https://888.zmvip.cn
READ_TIMEOUT_SECONDS=15
WRITE_TIMEOUT_SECONDS=30
```

- `AUTO_MIGRATE=true`：后端启动时执行 `server/internal/db/migrations`。
- 修改数据库结构：新增 `002_xxx.sql`，不要改已执行文件。
- 生产建议 `AUTO_MIGRATE=false`，由发布流程单独执行迁移（当前表少，可保持 true）。
- `DATABASE_URL` 含密码，文件权限必须 `600`，属主 `www:www`。

## Nginx 要点

- `server_name 888.zmvip.cn;`
- `root /www/wwwroot/mm.zmvip.cn/888.zmvip.cn/web/dist;`
- `/api/` 代理到 `127.0.0.1:18081`
- SPA 回退 `try_files $uri $uri/ /index.html;`
- 证书复用 `888.zmvip.cn` 目录
- 旧站配置含 PHP/ThinkPHP 规则；切换时整体替换，不要混用

## 常见问题

| 现象 | 处理 |
| --- | --- |
| 服务启动失败 | `journalctl -u zmvip888-server -n 100`，先看数据库连接 |
| `DATABASE_URL is required` | 检查 `.env` 与 `EnvironmentFile` 路径 |
| 503 readyz | PostgreSQL 未启动/白名单/密码错误 |
| 502 | 后端未启动或端口不是 18081 |
| 页面 404 | Nginx root 不是 `web/dist`，或未加 SPA 回退 |
| 旧站被覆盖 | 用 `nginx.conf.bak-*` 立即回滚；旧站目录未被修改 |
| 证书错误 | 确认 `fullchain.pem`/`privkey.pem` 路径与域名 |
| 构建立即失败 | 依赖未安装；`npm ci`、Go 1.25、PostgreSQL 驱动 |
