# MM 部署与运维手册

> 适用版本：2026-12-10 生产基线（Web + Go 后端 + Android 用户端 1.0.14 / 管理端 1.0.21）。
> 迁移到新服务器请同时阅读 [MIGRATION.md](MIGRATION.md)。
> 本文不包含任何真实密码、JWT 密钥或签名口令；所有 `<...>` 均为占位符。


> **2026-12-10 生产变更：MM 已切换为 PostgreSQL `mm_zmvip_cn`（`DB_DRIVER=postgres`），
> MySQL 库保留为回滚备份，不再作为生产写入库。** 新环境请优先按下文 PostgreSQL 段落配置；
> 手机端本地缓存使用 SQLite（Android/iOS/鸿蒙均为 `mm_cache.db` 或 `mm_cache` 本地库）。迁移/回滚细节见
> [MIGRATION.md](MIGRATION.md) 的“PostgreSQL 切换”章节。

## 1. 系统架构

```text
浏览器 / Android / 管理端
        │ HTTPS 443
        ▼
     Nginx 1.26
     ├── /                web/dist（Vue 3 SPA）
     ├── /assets/         带 hash 的静态资源
     ├── /uploads/        用户上传文件
     ├── /downloads/      APP 安装包
     └── /api/  /api/ws   反向代理
                │ HTTP 127.0.0.1:18080
                ▼
          mm-server（Go）
          ├── MySQL 8.4  mm_zmvip_cn
          └── Redis 8.0  session/在线状态/缓存
```

关键原则：

- 后端只监听 `127.0.0.1:18080`，公网只开放 80/443；`18080` 不得暴露到公网。
- 上传文件与 APP 安装包由 Nginx 直接静态返回，后端只负责写入与鉴权接口。
- 数据库迁移编译在后端二进制内，启动时自动执行；发布前必须先备份数据库。

## 2. 当前生产基线

| 项目 | 当前值 |
| --- | --- |
| 域名 | `https://mm.zmvip.cn` |
| 服务器 | AlmaLinux 9.7，2 vCPU / 3.4 GB RAM / 80 GB 磁盘 |
| 站点根 | `/www/wwwroot/mm.zmvip.cn/` |
| Nginx | 1.26.x（宝塔安装，配置在 `/www/server/panel/vhost/nginx/mm.zmvip.cn.conf`） |
| MySQL | 8.4.x，`127.0.0.1:3306`，库 `mm_zmvip_cn`，utf8mb4 |
| Redis | 8.0.x，`127.0.0.1:6379`，db 0 |
| 后端 | 静态编译二进制，systemd 服务 `mm-server`，端口 `18080` |
| TLS | Let's Encrypt 通配符 `*.zmvip.cn`，证书目录 `/www/server/panel/vhost/cert/888.zmvip.cn/` |
| Web | `web/dist`，Vite 构建，入口 `index.html` + hash 资源 |
| 用户端 | `cn.zmvip.mm`，1.0.14 / build 15 |
| 管理端 | `cn.zmvip.mm.admin`，1.0.21 / build 22 |
| 测试账号 | UID `1001`，管理员、test 分组、永不清理 |
| 超级管理员 | UID `1000`，用户名 `admin`，密码仅由部署时 `ADMIN_PASSWORD` 决定 |

## 3. 目录与权限

```text
/www/wwwroot/mm.zmvip.cn/
├── web/dist/                     Nginx root，www:www
├── server/
│   ├── bin/mm-server             后端二进制，755 www:www
│   ├── bin/mm-server.bak-*       发布前备份
│   ├── .env                      运行配置，600 www:www，禁止入库
│   └── private/admin-apps/       管理端安装包私有目录
├── uploads/                      用户上传，755 www:www
├── downloads/                    APP 下载，755 www:www
│   ├── mm-android-latest.apk     用户端静态最新包
│   └── apps/{platform}/          后台发布的历史安装包
├── keys/                         Android 签名材料，700
├── app/                          各客户端源码镜像（不含签名/构建产物）
├── deploy/                       install.sh、nginx、systemd 模板
├── docs/                         架构与 API 文档
└── logs/                         备用日志目录
```

服务器上的 `app/` 必须与仓库 `app/` 保持一致，便于在服务器直接查阅/重新构建客户端。签名文件、`local.properties`、`build/`、`.gradle/` 等不得上传，同步命令见 6.5。

## 4. 端口与网络

| 端口 | 用途 | 暴露范围 |
| --- | --- | --- |
| 22 | SSH | 仅运维 IP（建议限制来源） |
| 80 | HTTP，跳转 443 / ACME | 公网 |
| 443 | HTTPS / HTTP3 | 公网 |
| 3306 | MySQL | 仅 127.0.0.1 |
| 6379 | Redis | 仅 127.0.0.1 |
| 18080 | mm-server | 仅 127.0.0.1 |

检查：

```bash
ss -ltnp | grep -E ':(80|443|3306|6379|18080)\b'
curl -s http://127.0.0.1:18080/healthz
```

`18080` 正确结果必须是 `127.0.0.1:18080`，不能是 `*:18080` 或 `0.0.0.0:18080`。

## 5. 首次部署

### 5.1 系统准备

```bash
# 时区、基础工具
timedatectl set-timezone Asia/Shanghai
dnf install -y curl wget tar rsync openssl

# 运行用户（宝塔环境通常已存在）
id www || useradd -r -s /sbin/nologin www

mkdir -p /www/wwwroot/mm.zmvip.cn/{web/dist,server/bin,server/private,uploads,downloads,keys,logs,app}
chown -R www:www /www/wwwroot/mm.zmvip.cn
chmod 700 /www/wwwroot/mm.zmvip.cn/keys
```

磁盘要求：当前 `downloads/` 约 739 MB、`uploads/` 约 17 MB、数据库约 1 MB。新机至少预留 5 GB，且建议单独监控磁盘使用率。

### 5.2 MySQL

使用宝塔或命令行安装 MySQL 8.0+，字符集 `utf8mb4`。创建库和最小权限账号：

```sql
CREATE DATABASE mm_zmvip_cn CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
CREATE USER 'mm_zmvip_cn'@'127.0.0.1' IDENTIFIED BY '<DB_PASSWORD>';
GRANT ALL PRIVILEGES ON mm_zmvip_cn.* TO 'mm_zmvip_cn'@'127.0.0.1';
FLUSH PRIVILEGES;
```

注意：

- 后端 DSN 使用 TCP `127.0.0.1`，账号 host 必须是 `127.0.0.1`（或同时创建 `localhost`）。
- 不要用 root 跑应用；root 只用于建库、备份和应急。
- 迁移/升级前先备份：见第 8 节。
- 表结构由后端启动时自动迁移，**不要手工改已发布的迁移文件**。

### 5.3 Redis

要求 7.0+，只监听本机并设置密码（密码可为空，但生产建议设置）：

```conf
bind 127.0.0.1
protected-mode yes
requirepass <REDIS_PASSWORD>
```

验证：

```bash
redis-cli -a '<REDIS_PASSWORD>' ping   # PONG
```

当前生产 Redis 由面板/父进程托管，没有独立 systemd 单元。若新机使用 systemd，请确保开机自启；否则重启后后端会因 Redis 连接失败而反复重启。

### 5.4 环境变量

在 `server/.env` 写入（权限 `600`，属主 `www:www`）：

```dotenv
APP_ENV=production
APP_HOST=127.0.0.1
APP_PORT=18080

MYSQL_DSN=mm_zmvip_cn:<DB_PASSWORD>@tcp(127.0.0.1:3306)/mm_zmvip_cn?charset=utf8mb4&parseTime=true&loc=Local
REDIS_ADDR=127.0.0.1:6379
REDIS_PASSWORD=<REDIS_PASSWORD>
REDIS_DB=0

JWT_SECRET=<openssl rand -hex 32 生成的长随机串>
JWT_HOURS=168

UPLOAD_DIR=/www/wwwroot/mm.zmvip.cn/uploads
DOWNLOAD_DIR=/www/wwwroot/mm.zmvip.cn/downloads
PRIVATE_DIR=/www/wwwroot/mm.zmvip.cn/server/private

PUBLIC_BASE_URL=https://mm.zmvip.cn
CORS_ORIGINS=https://mm.zmvip.cn

ADMIN_USERNAME=admin
ADMIN_PASSWORD=<至少 8 位，仅首次建库时用于创建 UID 1000>
```

说明：

- `APP_HOST` 缺省即 `127.0.0.1`；显式写入，避免误绑公网。
- `MYSQL_DSN` 缺失时后端会启动失败（已移除代码内硬编码默认库密码）。
- `ADMIN_PASSWORD` 只在 UID 1000 不存在时使用；数据库已有管理员后修改该值不会改密码，请登录后台或走重置流程。
- 修改 `JWT_SECRET` 会让所有已登录用户失效。
- `CORS_ORIGINS` 多个来源用逗号分隔；开放 API 还会校验密钥绑定的安全域名。
- 不要把 `.env`、`keys/` 提交到 Git 或放入 `web/dist`。

### 5.5 构建

开发机（推荐）或服务器执行。服务器当前未安装 Go，生产二进制在本地交叉编译后上传。

```bash
# Web
cd web
npm ci
npm run typecheck
npm run build          # 产物在 web/dist

# Go 后端（Linux amd64 静态二进制）
cd ../server
CGO_ENABLED=0 GOOS=linux GOARCH=amd64 \
  go build -trimpath -ldflags "-s -w" -o bin/mm-server ./cmd/server
```

工具链基线：

| 工具 | 版本 |
| --- | --- |
| Go | 1.25.x（`go.mod` 要求） |
| Node.js / npm | 22.x / 10.x |
| JDK | 17（Android 构建） |
| Android SDK | API 34，build-tools 34.0.0 |
| Gradle | 8.7 |

### 5.6 安装脚本

```bash
cd /www/wwwroot/mm.zmvip.cn
DB_PASS='<DB_PASSWORD>' \
REDIS_PASSWORD='<REDIS_PASSWORD>' \
ADMIN_PASSWORD='<管理员密码>' \
bash deploy/install.sh
```

脚本行为（务必了解）：

1. 若 `server/.env` 不存在则生成（已存在不覆盖）；`JWT_SECRET` 随机生成。
2. 创建 `uploads/`、`downloads/`、`server/bin/`、`server/private/`、`logs/`。
3. 删除宝塔默认的 `.user.ini`、`.htaccess`、`404.html`、`index.html`（会先 `chattr -i`）。
4. 对站点根执行 `chown -R www:www`。
5. 安装 systemd 服务并 `enable`。
6. **覆盖**宝塔站点配置 `/www/server/panel/vhost/nginx/mm.zmvip.cn.conf`。
7. `nginx -t`、重启后端、reload Nginx。

如果站点有自定义 Nginx 配置，先备份；脚本会直接覆盖。`.env` 已存在时，脚本不会更新其中的密码/端口，改配置请直接编辑并重启。

### 5.7 Nginx

模板：`deploy/nginx/mm.zmvip.cn.conf`。核心点：

```nginx
server {
    listen 80;
    listen 443 ssl;
    http2 on;
    server_name mm.zmvip.cn;
    root /www/wwwroot/mm.zmvip.cn/web/dist;
    index index.html;
    client_max_body_size 310m;   # 后端单文件上限 200MB，留余量

    ssl_certificate     /www/server/panel/vhost/cert/888.zmvip.cn/fullchain.pem;
    ssl_certificate_key /www/server/panel/vhost/cert/888.zmvip.cn/privkey.pem;

    location = /api/ws {
        proxy_pass http://127.0.0.1:18080;
        proxy_http_version 1.1;
        proxy_set_header Upgrade $http_upgrade;
        proxy_set_header Connection "upgrade";
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
        proxy_read_timeout 3600s;
        proxy_send_timeout 3600s;
    }

    location /api/ {
        proxy_pass http://127.0.0.1:18080;
        proxy_http_version 1.1;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
        proxy_read_timeout 120s;
        proxy_send_timeout 300s;
    }

    location /uploads/ {
        alias /www/wwwroot/mm.zmvip.cn/uploads/;
        expires 7d;
        try_files $uri =404;
    }

    location /downloads/ {
        alias /www/wwwroot/mm.zmvip.cn/downloads/;
        expires 1h;
        try_files $uri =404;
    }

    location /assets/ {
        try_files $uri =404;
        expires 30d;
        add_header Cache-Control "public, immutable";
    }

    location / {
        try_files $uri $uri/ /index.html;
    }
}
```

注意：

- `/api/ws` 必须保留 `Upgrade`/`Connection` 头与长超时，否则聊天消息不实时。
- SPA 路由必须回退到 `/index.html`，否则刷新 `/admin` 等路径 404。
- `/uploads/`、`/downloads/` 的 `alias` 末尾斜杠不能省；目录属主必须 `www:www` 且可读。
- `client_max_body_size` 必须大于后端 200MB 限制；当前 310m。
- 修改后先 `nginx -t`，再 `systemctl reload nginx`（或宝塔重载）。
- 宝塔会在站点配置中插入 `CERT-APPLY-CHECK`、`REWRITE`、`extension` 等 include；删除可能导致面板续签/伪静态失效。

### 5.8 systemd

模板：`deploy/systemd/mm-server.service`。

```ini
[Unit]
Description=MM Instant Messaging Server
After=network-online.target mysqld.service redis.service
Wants=network-online.target

[Service]
Type=simple
User=www
Group=www
WorkingDirectory=/www/wwwroot/mm.zmvip.cn/server
EnvironmentFile=/www/wwwroot/mm.zmvip.cn/server/.env
ExecStart=/www/wwwroot/mm.zmvip.cn/server/bin/mm-server
Restart=always
RestartSec=3
LimitNOFILE=65535
NoNewPrivileges=true
PrivateTmp=true

[Install]
WantedBy=multi-user.target
```

注意：

- `EnvironmentFile` 必须是绝对路径，文件权限 `600`。
- 若 Redis/MySQL 的 unit 名不是 `redis.service`/`mysqld.service`，`After` 不会阻塞启动；后端自身会重试/退出，必要时调整 unit 名。
- 日志用 `journalctl -u mm-server`，不要只依赖文件日志。

### 5.9 TLS

当前使用通配符 `*.zmvip.cn` 证书，路径为 `888.zmvip.cn` 证书目录。新服务器可：

1. 在宝塔重新申请 `*.zmvip.cn`（DNS-01），或
2. 从旧服务器安全拷贝证书（私钥敏感，仅 root，传输后清理临时文件）。

检查：

```bash
openssl x509 -in /www/server/panel/vhost/cert/888.zmvip.cn/fullchain.pem -noout -dates -subject
nginx -t
systemctl reload nginx
curl -sI https://mm.zmvip.cn/ | head
```

### 5.10 首次验收

```bash
systemctl status mm-server --no-pager
journalctl -u mm-server -n 50 --no-pager

curl -s http://127.0.0.1:18080/healthz
curl -s http://127.0.0.1:18080/api/healthz
curl -sI https://mm.zmvip.cn/
curl -sI https://mm.zmvip.cn/admin
curl -sI https://mm.zmvip.cn/download

# 登录（使用测试账号或管理员）
curl -s -X POST https://mm.zmvip.cn/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"account":"1001","password":"<测试账号密码>"}'
```

浏览器/客户端还需要实际验证：登录、发文本、发图片/视频/文件、WebSocket 实时消息、后台用户列表、APP 版本检查。

## 6. 日常发布

### 6.1 只发布 Web

```bash
cd /workspace/web
npm ci
npm run typecheck
npm run build

STAMP=$(date +%Y%m%d-%H%M%S)
ssh root@<SERVER> "cd /www/wwwroot/mm.zmvip.cn && cp -a web/dist web/dist.bak-$STAMP"
rsync -a --delete /workspace/web/dist/ root@<SERVER>:/www/wwwroot/mm.zmvip.cn/web/dist/
ssh root@<SERVER> "chown -R www:www /www/wwwroot/mm.zmvip.cn/web/dist"
```

- 不要删除旧的 `dist.bak-*`，回滚直接换回目录并 reload。
- 资源文件名带 hash，`index.html` 可能被浏览器/CDN 缓存；发布后强制刷新验证。
- Web 改动不需要重启后端；后端接口变更才需要。

### 6.2 发布后端

```bash
cd /workspace/server
CGO_ENABLED=0 GOOS=linux GOARCH=amd64 \
  go build -trimpath -ldflags "-s -w" -o bin/mm-server ./cmd/server

STAMP=$(date +%Y%m%d%H%M%S)
scp bin/mm-server root@<SERVER>:/tmp/mm-server-new
ssh root@<SERVER> "
  set -e
  cd /www/wwwroot/mm.zmvip.cn/server
  cp -a bin/mm-server bin/mm-server.bak-$STAMP
  install -m 755 -o www -g www /tmp/mm-server-new bin/mm-server
  systemctl restart mm-server
  sleep 2
  systemctl is-active mm-server
  ss -ltnp | grep 18080
  curl -sS http://127.0.0.1:18080/healthz
"
```

回滚：

```bash
cd /www/wwwroot/mm.zmvip.cn/server
install -m 755 -o www -g www bin/mm-server.bak-<STAMP> bin/mm-server
systemctl restart mm-server
```

注意：

- 后端启动会执行数据库迁移；**先备份数据库**。
- 发布后确认监听为 `127.0.0.1:18080`，以及 Nginx 的 `/api`、`/api/ws` 正常。
- 如果启动失败，先看 `journalctl -u mm-server -n 100`，不要盲目重复重启。
- 旧二进制至少保留最近 5 份；磁盘紧张时再按时间清理。

### 6.3 数据库迁移

- 迁移文件在 `server/internal/db/migrations/`，通过 `//go:embed` 编入二进制，启动时按文件名顺序执行。
- 新增变更：新建 `011_xxx.sql`、`012_xxx.sql`……**不要修改已执行过的文件**。
- 迁移执行器按 `;` 简单切分，**不要写含分号的存储过程/触发器**；复杂逻辑拆成多条幂等 SQL。
- 先在生产库备份，再发布二进制；失败时用备份恢复，不要手工“补一半”。
- DDL 会锁表/耗时；当前表很小，但仍建议低峰发布。
- 当前 `010_message_types.sql` 将 `messages.type` 扩展为 `text,image,video,file,sticker,audio,system`；老客户端收到新类型需降级处理。

备份命令见第 8 节。

### 6.4 Android 发布

#### 版本与签名

每次发布必须：

1. `versionName` 递增（如 `1.0.14` → `1.0.15`）。
2. `versionCode` 同步 `+1`（如 `15` → `16`）。
3. 只构建生产签名 Release APK，禁止发布 debug 包。
4. 使用同一把发布密钥；换签名会导致已安装用户无法覆盖升级。

签名材料：

- 本地：`/workspace/keys/android-release.jks`、`/workspace/keys/android-signing.env`
- 服务器：`/www/wwwroot/mm.zmvip.cn/keys/android-release.jks`、`/www/wwwroot/mm.zmvip.cn/keys/android-signing.env`
- 构建引用：`app/android/keystore.properties`（从 `.example` 复制，禁止入库）
- 本机 SDK 路径：`app/android/local.properties`（禁止入库）

#### 构建

```bash
export JAVA_HOME=/opt/jdk17
export PATH=$JAVA_HOME/bin:$PATH
export ANDROID_SDK_ROOT=/opt/android-sdk
export ANDROID_HOME=/opt/android-sdk

cd /workspace/app/android
/opt/gradle-8.7/bin/gradle assembleRelease --no-daemon
# 或：./gradlew assembleRelease
```

管理端同理：`cd /workspace/app/android-admin`，包名 `cn.zmvip.mm.admin`。

#### 校验

```bash
APK=/workspace/app/android/app/build/outputs/apk/release/app-release.apk
$ANDROID_SDK_ROOT/build-tools/34.0.0/apksigner verify --print-certs "$APK"
$ANDROID_SDK_ROOT/build-tools/34.0.0/aapt dump badging "$APK" | head
sha256sum "$APK"
```

确认 `package: name='cn.zmvip.mm' versionCode='<新>' versionName='<新>'`，且签名证书与线上一致。

#### 发布到后台

1. 管理员登录 `https://mm.zmvip.cn/admin`。
2. 进入客户端版本/APP 管理，上传 APK，填写平台、版本、build、更新说明。
3. 推送分组：
   - 用户端通常推 `all`（或先 `test` 验证再 `all`）。
   - 管理端支持管理员直接检测最新构建；仍建议测试后推 `all`。
4. 替换静态最新包：

```bash
cd /www/wwwroot/mm.zmvip.cn/downloads
STAMP=$(date +%Y%m%d-%H%M%S)
[ -f mm-android-latest.apk ] && cp -a mm-android-latest.apk mm-android-latest.apk.bak-$STAMP
install -m 644 /tmp/mm-android-<version>.apk mm-android-latest.apk
chown www:www mm-android-latest.apk
sha256sum mm-android-latest.apk
```

管理端静态包 `downloads/mm-android-admin-latest.apk` 仅用于管理端应用内更新，不要在公共下载页展示；管理端安装包原始文件应放在 `server/private/admin-apps/`。

#### 发布后验证

```bash
curl -s 'https://mm.zmvip.cn/api/app/latest?platform=android&group=all' | python3 -m json.tool
curl -sI https://mm.zmvip.cn/downloads/mm-android-latest.apk
curl -s -o /tmp/dl.apk https://mm.zmvip.cn/downloads/mm-android-latest.apk
sha256sum /tmp/dl.apk
```

`/api/app/latest` 的 `version`/`build`/`file_size` 必须与后台记录一致；下载文件 SHA256 必须与构建产物一致。

### 6.5 客户端源码同步到服务器 `app/`

服务器 `/www/wwwroot/mm.zmvip.cn/app/` 保存客户端源码镜像，用于查阅和应急重建。同步时排除签名、本机配置和构建产物：

```bash
cd /workspace
tar -czf /tmp/mm-app-src.tgz \
  --exclude='*/build' --exclude='*/.gradle' --exclude='*/.idea' --exclude='*/.git' \
  --exclude='*/node_modules' --exclude='*/oh_modules' --exclude='*/.hvigor' \
  --exclude='*/Pods' --exclude='*/DerivedData' --exclude='*/xcuserdata' \
  --exclude='*/keystore.properties' --exclude='*/local.properties' \
  --exclude='*.jks' --exclude='*.keystore' --exclude='*.p12' \
  --exclude='*.apk' --exclude='*.aab' --exclude='*.hap' --exclude='*.har' \
  app

scp /tmp/mm-app-src.tgz root@<SERVER>:/tmp/
ssh root@<SERVER> "
  set -e
  cd /www/wwwroot/mm.zmvip.cn
  STAMP=\$(date +%Y%m%d%H%M%S)
  [ -d app ] && mv app app.bak-\$STAMP
  tar -xzf /tmp/mm-app-src.tgz
  chown -R www:www app
  chmod -R u+rwX,go+rX app
"
```

验证：

```bash
ssh root@<SERVER> "test ! -e /www/wwwroot/mm.zmvip.cn/app/android/local.properties && \
  test ! -e /www/wwwroot/mm.zmvip.cn/app/android/keystore.properties && echo OK"
```

### 6.6 推送 GitHub

仓库：`https://github.com/zmvipcn/mm`，分支 `main`。

```bash
cd /workspace
git status
git add <files>
git commit -m "<简洁说明>"
git push origin main
```

若出现 `GnuTLS recv error (-110)`：

```bash
LD_PRELOAD=/usr/lib/x86_64-linux-gnu/libcurl.so.4 git push
```

仍失败时使用 GitHub API 推送脚本（避免在命令行明文暴露 token）：

```bash
python3 /tmp/opencode/api_push2.py
```

推送前确认 `.env`、`keys/`、`keystore.properties`、`local.properties`、APK/JKS 未被 staged。

## 7. 关键配置与限制

| 项目 | 值/位置 | 说明 |
| --- | --- | --- |
| 后端监听 | `APP_HOST=127.0.0.1` + `APP_PORT=18080` | 仅本机，Nginx 反代 |
| 上传单文件 | 200 MB（`server/internal/api/upload.go`） | 图片/视频/音频/文档/压缩包 |
| Nginx 请求体 | 310 MB | 必须大于后台上限 |
| APP 包 | 300 MB（`maxAppPackageSize`） | 仅 apk/hap/zip/ipa 等白名单 |
| JWT 有效期 | `JWT_HOURS=168`（7 天） | 改 `JWT_SECRET` 全体下线 |
| WebSocket | `/api/ws` | 必须保留 Upgrade 头 |
| 下载计数 | `/api/app/download/:id` | 静态 latest 下载不计数 |
| 管理端安装包 | `server/private/admin-apps/` | 不公开，后台鉴权下载 |
| 公共下载页 | `/download` | 只展示用户端 |
| 测试账号 | UID `1001` | test 分组，永不清理 |
| UID 规则 | 从 1000 递增，可复用 | 1000 为超级管理员 |

## 8. 备份与恢复

### 8.1 数据库

```bash
mkdir -p /root/backup
STAMP=$(date +%Y%m%d-%H%M%S)
mysqldump -h127.0.0.1 -u<DB_USER> -p'<DB_PASSWORD>' \
  --single-transaction --quick --no-tablespaces \
  --routines --triggers --events \
  --default-character-set=utf8mb4 \
  mm_zmvip_cn | gzip > /root/backup/mm_${STAMP}.sql.gz
```

检查：

```bash
ls -lh /root/backup/mm_*.sql.gz | tail
zgrep -c 'CREATE TABLE' /root/backup/mm_${STAMP}.sql.gz
```

当前宝塔每天 01:30 自动备份到 `/www/backup/database/mysql/crontab_backup/mm_zmvip_cn/`，但**与生产同盘、无异地**。必须额外做：

- 每日备份复制到对象存储/另一台机器。
- 每周做一次恢复演练（导入临时库并校验表数量/行数）。
- 保留至少 30 天；重大发布前手动再备份一次。

### 8.2 文件

```bash
tar -C /www/wwwroot/mm.zmvip.cn -czf /root/backup/files_${STAMP}.tar.gz \
  uploads downloads keys server/private web/dist app server/.env
```

`keys/` 与 `.env` 是敏感文件：备份加密存放，权限 `600`，不要放公共目录。

### 8.3 恢复

```bash
# 停服务，避免写入
systemctl stop mm-server

gunzip -c /root/backup/mm_<STAMP>.sql.gz | \
  mysql -h127.0.0.1 -u<DB_USER> -p'<DB_PASSWORD>' --default-character-set=utf8mb4 mm_zmvip_cn

tar -C /www/wwwroot/mm.zmvip.cn -xzf /root/backup/files_<STAMP>.tar.gz
chown -R www:www /www/wwwroot/mm.zmvip.cn
chmod 600 /www/wwwroot/mm.zmvip.cn/server/.env
chmod 700 /www/wwwroot/mm.zmvip.cn/keys

systemctl start mm-server
curl -s http://127.0.0.1:18080/healthz
```

恢复后验证用户数、会话数、消息数、最新 APP 版本，以及上传文件可访问。

## 9. 监控与日常检查

每日/每周：

```bash
systemctl is-active mm-server
journalctl -u mm-server --since '24 hours ago' | grep -iE 'error|panic|failed' || true
curl -s https://mm.zmvip.cn/api/healthz
df -h /www
ss -ltnp | grep 18080
mysql -h127.0.0.1 -u<DB_USER> -p'<DB_PASSWORD>' -e 'SELECT COUNT(*) FROM mm_zmvip_cn.users;'
redis-cli -a '<REDIS_PASSWORD>' ping
tail -n 100 /www/wwwlogs/mm.zmvip.cn.error.log
```

重点关注：

- 磁盘使用率（当前基线已较高，下载包与备份是主要增长源）。
- 5xx 比例、WebSocket 断连、上传失败、登录失败。
- MySQL 连接数/慢查询、Redis 内存。
- 证书到期（通配符证书当前至 2027-01-15，提前续签）。
- 备份是否成功、是否可恢复。

## 10. 故障排查

### 10.1 502 Bad Gateway

**现象**：Nginx 返回 502，页面/API 不可用。

```bash
systemctl status mm-server --no-pager
journalctl -u mm-server -n 100 --no-pager
ss -ltnp | grep 18080
curl -v http://127.0.0.1:18080/healthz
```

常见原因：

- 后端未启动：看日志中的 DB/Redis 连接、迁移、端口占用。
- 端口不一致：`.env` 的 `APP_PORT` 与 Nginx `proxy_pass` 不一致。
- 后端绑定了错误地址：必须是 `127.0.0.1`；若绑到容器/内网地址，Nginx 连不上。
- 磁盘满导致二进制/日志写入失败：`df -h`。

### 10.2 后端启动失败：数据库

**现象**：`connect mysql`、`Access denied`、`Unknown database`。

```bash
mysql -h127.0.0.1 -u<DB_USER> -p'<DB_PASSWORD>' -e 'SELECT 1' mm_zmvip_cn
```

检查：

- 账号 host 是否为 `127.0.0.1`；DSN 是否与账号匹配。
- 密码是否含 `@`、`:`、`/` 等特殊字符。DSN 中需 URL 编码，或改用简单强密码。
- MySQL 是否只监听本机、是否启动。
- 迁移失败会打印具体文件名和 SQL；先恢复备份，再修复迁移。

### 10.3 后端启动失败：Redis

**现象**：`connect redis`、`NOAUTH`、`WRONGPASS`。

```bash
redis-cli -h127.0.0.1 -p6379 -a '<REDIS_PASSWORD>' ping
```

检查 `.env` 的 `REDIS_ADDR`、`REDIS_PASSWORD`、`REDIS_DB`；Redis 重启后密码是否仍一致。Redis 不可用时后端会退出并由 systemd 重启，表现为反复重启。

### 10.4 数据库迁移失败

**现象**：启动日志出现 `migration 010_message_types.sql: ...`。

处理：

1. 立即停止发布，保留日志。
2. 用发布前备份恢复数据库。
3. 检查迁移 SQL 是否与当前 MySQL 版本兼容（如 ENUM 值、字符集、列是否存在）。
4. 修复后重新构建发布；不要手工改一半表结构。

注意迁移器按 `;` 切分，且 DDL 不可回滚；复杂变更拆成多个幂等文件。

### 10.5 上传失败 / 413 / 200MB 限制

**现象**：上传大视频返回 413，或后端提示“文件大小不能超过 200MB”。

检查：

- Nginx `client_max_body_size` 是否 ≥ 310m，修改后 `nginx -t && systemctl reload nginx`。
- 后端 `server/internal/api/upload.go` 的 200MB 限制与扩展名白名单。
- 反向代理/CDN 是否有更小的请求体限制。
- `uploads/` 权限与磁盘空间；SELinux 是否阻止 Nginx 读取。
- 上传成功但图片 404：检查 `/uploads/` alias 路径、末尾斜杠、属主。

### 10.6 聊天不实时 / WebSocket 失败

**现象**：消息要刷新才出现，控制台 WebSocket 握手失败。

检查 Nginx `/api/ws`：

- 必须 `proxy_http_version 1.1`。
- 必须透传 `Upgrade` 与 `Connection "upgrade"`。
- `proxy_read_timeout` 足够长（当前 3600s）。
- 不要在 CDN 层关闭 WebSocket。
- 后端 Redis 正常（多实例广播依赖 Redis）。

### 10.7 Android WebView 白屏 / 高度异常

已处理过的真实问题：

- 管理端内嵌 WebView 曾出现页面高度为 0/白屏：Web 端用 JS 实测写入 CSS 变量 `--app-height`，管理端再加原生像素兜底。
- 若再次白屏，先用 Chrome `chrome://inspect` 看控制台；确认 HTTPS、证书有效、资源 200。
- 明文 HTTP 预览会被 WebView 拦截（`ERR_CLEARTEXT_NOT_PERMITTED`）；调试页面必须用 HTTPS 或配置网络安全策略，不要在生产放开明文。
- 页面内容被状态栏/导航栏遮挡时，检查 `viewport-fit=cover`、安全区变量和 `--app-height` 更新。

### 10.8 APP 检测不到更新

检查：

```bash
curl -s 'https://mm.zmvip.cn/api/app/latest?platform=android&group=all'
```

- 后台版本是否为 `published`，`target_group` 是否匹配客户端分组（`all` 对所有人可见）。
- `build` 是否大于客户端当前 build；同版本号时按 build 比较。
- 管理端检测使用 `group=all` 绕过分组限制；用户端默认 `formal`，test 分组用户需传 `group=test`。
- `target_site` 不为 0 的版本只对绑定网站开放，不会出现在主站最新版本里。
- 客户端缓存的检查结果、网络代理、旧 base URL 也会影响。

### 10.9 APK 无法覆盖安装

**现象**：`INSTALL_FAILED_UPDATE_INCOMPATIBLE`、签名不一致。

- 必须使用同一把 `android-release.jks` 和同一 alias。
- 确认没有误发 debug 包或另一台机器生成的密钥。
- 确认 `versionCode` 已递增。
- 签名丢失无法恢复：只能卸载重装（会丢本地数据），因此 `keys/` 必须多副本离线备份。

### 10.10 Nginx / 证书问题

- `nginx -t` 报证书路径不存在：确认 `888.zmvip.cn` 目录与文件名。
- 浏览器证书域名不匹配：确认访问 `mm.zmvip.cn` 且证书为 `*.zmvip.cn`。
- 续签失败：检查 DNS-01、`well-known` include、80 端口是否可达。
- 修改配置后必须 reload；只 restart 后端不会加载 Nginx 变更。

### 10.11 权限 / 属主问题

统一修复：

```bash
chown -R www:www /www/wwwroot/mm.zmvip.cn
chmod 600 /www/wwwroot/mm.zmvip.cn/server/.env
chmod 700 /www/wwwroot/mm.zmvip.cn/keys
find /www/wwwroot/mm.zmvip.cn/uploads /www/wwwroot/mm.zmvip.cn/downloads -type d -exec chmod 755 {} \;
find /www/wwwroot/mm.zmvip.cn/uploads /www/wwwroot/mm.zmvip.cn/downloads -type f -exec chmod 644 {} \;
```

宝塔的 `.user.ini` 可能带 immutable 属性，导致安装脚本删除失败：`chattr -i .user.ini`。

### 10.12 磁盘满

**现象**：上传失败、MySQL 写入失败、后端 panic、Nginx 500。

```bash
df -h
du -sh /www/wwwroot/mm.zmvip.cn/* | sort -h
du -sh /www/backup/database/mysql/crontab_backup/mm_zmvip_cn
```

优先清理：

- `downloads/` 中过旧的历史 APK 与 `.bak-*`（保留最新和必要回滚版本）。
- `server/private/admin-apps/` 旧管理端包。
- 旧的 `web/dist.bak-*`、`server/bin/mm-server.bak-*`。
- 旧数据库备份（先确认异地备份成功）。

不要直接删除 `uploads/` 中仍被消息引用的文件；先确认无引用或已备份。

### 10.13 端口被占用

```bash
ss -ltnp | grep -E '18080|3306|6379|443'
```

当前生产 `8080` 被其他站点占用，所以选 `18080`。若改端口，必须同时改 `.env` 的 `APP_PORT` 与 Nginx 的 `proxy_pass`，再重启后端、reload Nginx。

### 10.14 GitHub 推送失败

`GnuTLS recv error (-110)` 是网络/TLS 问题，可尝试：

```bash
LD_PRELOAD=/usr/lib/x86_64-linux-gnu/libcurl.so.4 git push
```

仍失败时使用 API 推送脚本；不要把 token 写进命令行历史或仓库。

## 11. 安全检查清单

- [ ] `18080`、`3306`、`6379` 只监听 `127.0.0.1`，公网不可达。
- [ ] `.env` 权限 `600`，`keys/` 权限 `700`，均不在 Git 中。
- [ ] 代码中无硬编码数据库密码、管理员密码、JWT 密钥。
- [ ] 管理员使用强密码；首次登录后修改默认密码；敏感操作需交易密码。
- [ ] 测试账号 `1001` 仅用于测试，正式环境不要赋予超管。
- [ ] 开放 API 密钥绑定安全域名，最小 scopes，定期轮换。
- [ ] TLS 配置无过期证书，启用 HSTS；HTTP 自动跳转 HTTPS。
- [ ] 上传目录禁止执行脚本；Nginx 只做静态返回。
- [ ] 数据库/文件/密钥有异地备份，且做过恢复演练。
- [ ] 服务器 SSH 限制来源，禁用密码登录（至少使用密钥 + 防火墙）。
- [ ] 及时更新 Nginx/MySQL/Redis/系统安全补丁。

## 12. 常用命令速查

```bash
# 服务
systemctl status mm-server
systemctl restart mm-server
journalctl -u mm-server -f

# 健康
curl -s http://127.0.0.1:18080/healthz
curl -s https://mm.zmvip.cn/api/healthz

# 监听
ss -ltnp | grep -E ':(80|443|3306|6379|18080)\b'

# Nginx
nginx -t
systemctl reload nginx
tail -f /www/wwwlogs/mm.zmvip.cn.error.log

# MySQL
mysql -h127.0.0.1 -u<DB_USER> -p'<DB_PASSWORD>' mm_zmvip_cn

# Redis
redis-cli -h127.0.0.1 -a '<REDIS_PASSWORD>' ping

# 构建
cd /workspace/web && npm run typecheck && npm run build
cd /workspace/server && CGO_ENABLED=0 GOOS=linux GOARCH=amd64 go build -trimpath -ldflags "-s -w" -o bin/mm-server ./cmd/server

# Android
export JAVA_HOME=/opt/jdk17
export ANDROID_SDK_ROOT=/opt/android-sdk
cd /workspace/app/android && /opt/gradle-8.7/bin/gradle assembleRelease --no-daemon
```

## PostgreSQL 生产配置（2026-12-10 起）

- 源码仅支持 PostgreSQL：`DATABASE_URL=postgres://mm_zmvip_cn:<PASSWORD>@127.0.0.1:5432/mm_zmvip_cn?sslmode=disable`。
- PostgreSQL 18.7，客户端 `/www/server/pgsql/bin/psql`（默认不在 `PATH`）。
- 建库示例：`CREATE ROLE mm_zmvip_cn LOGIN PASSWORD '<PASSWORD>'; CREATE DATABASE mm_zmvip_cn OWNER mm_zmvip_cn;`
- 后端首次启动自动建表；systemd 需 `After=network-online.target postgresql.service redis.service`。
- 旧 MySQL 库仅作为历史备份保留，源码不再支持 MySQL；备份见 `/root/migrate-mm/`。
