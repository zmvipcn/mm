# 部署说明

> 完整部署/运维手册见 [../DEPLOYMENT.md](../DEPLOYMENT.md)，迁移见 [../MIGRATION.md](../MIGRATION.md)。


> **2026-12-10 生产变更：MM 已切换为 PostgreSQL `mm_zmvip_cn`（`DB_DRIVER=postgres`），
> MySQL 库保留为回滚备份，不再作为生产写入库。** 新环境请优先按下文 PostgreSQL 段落配置；
> 手机端本地缓存使用 SQLite（Android/iOS/鸿蒙均为 `mm_cache.db` 或 `mm_cache` 本地库）。迁移/回滚细节见
> [MIGRATION.md](MIGRATION.md) 的“PostgreSQL 切换”章节。

生产环境：AlmaLinux 9 + 宝塔面板（Nginx / MySQL / Redis），站点目录
`/www/wwwroot/mm.zmvip.cn/`，域名 <https://mm.zmvip.cn>。

## 1. 目录约定

```
/www/wwwroot/mm.zmvip.cn/
├── web/dist/              前端构建产物（Nginx root）
├── server/bin/mm-server   Go 后端二进制
├── server/.env            运行时环境变量（600，www:www）
├── uploads/               上传文件（Nginx /uploads/ 别名）
├── deploy/                本目录
├── keys/                  各平台签名密钥（不入库）
└── logs/                  备用日志目录
```

## 2. 依赖

- Nginx 1.26+、MySQL 8.0+、Redis 7+（宝塔安装）
- 站点已在宝塔创建，且已申请 `*.zmvip.cn` 通配符证书
- 默认复用 `888.zmvip.cn` 的证书：
  `/www/server/panel/vhost/cert/888.zmvip.cn/{fullchain.pem,privkey.pem}`
  若证书路径不同，修改 `deploy/nginx/mm.zmvip.cn.conf` 后重新部署。
- 后端默认只监听 `127.0.0.1:18080`（`APP_HOST=127.0.0.1`，服务器 `8080` 已被其他站点占用，勿混用）。

## 3. 构建

在开发机或服务器上执行（服务器无 Go 时请在本地交叉编译）：

```bash
# 前端
cd web
npm ci
npm run build

# 后端（Linux amd64）
cd ../server
CGO_ENABLED=0 GOOS=linux GOARCH=amd64 \
  go build -trimpath -ldflags "-s -w" -o bin/mm-server ./cmd/server
```

将整个项目同步到 `/www/wwwroot/mm.zmvip.cn/`（`web/dist`、`server/bin` 必须存在）。

## 4. 首次安装

```bash
cd /www/wwwroot/mm.zmvip.cn
DB_PASS='MySQL密码' \
REDIS_PASSWORD='Redis密码' \
ADMIN_PASSWORD='至少8位的管理员密码' \
bash deploy/install.sh
```

脚本会：

1. 首次运行生成 `server/.env`（JWT_SECRET 随机 32 字节；已存在则不覆盖）。
2. 创建 `uploads/`、`logs/`、`server/bin/`，并修正 `www:www` 属主。
   会先 `chattr -i` 并删除宝塔默认的 `.user.ini`、`.htaccess`、`404.html`、`index.html`。
3. 安装并启用 `systemd` 服务 `mm-server`。
4. 覆盖宝塔站点配置 `/www/server/panel/vhost/nginx/mm.zmvip.cn.conf`。
5. `nginx -t` -> 重启后端 -> reload Nginx。

可选环境变量：`APP_HOST`（默认 127.0.0.1）、`APP_PORT`（默认 18080）、`JWT_SECRET`、`REDIS_DB`。
已有 `.env` 时，上述变量不会再生效，请直接编辑 `server/.env` 并重启服务。

## 5. 验证

```bash
systemctl status mm-server
journalctl -u mm-server -f
curl -s http://127.0.0.1:18080/healthz          # {"status":"ok"}
curl -sI https://mm.zmvip.cn/                   # HTTP/2 200
curl -s -X POST https://mm.zmvip.cn/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"account":"admin","password":"你的管理员密码"}'
```

浏览器打开 <https://mm.zmvip.cn>，超级管理员 UID 为 `1000`。

## 6. 升级发布

```bash
cd /www/wwwroot/mm.zmvip.cn
# 更新源码后重新构建前端与后端
cd web && npm ci && npm run build && cd ..
cd server && CGO_ENABLED=0 GOOS=linux GOARCH=amd64 \
  go build -trimpath -ldflags "-s -w" -o bin/mm-server ./cmd/server && cd ..
bash deploy/install.sh     # 保留已有 .env
```

仅改后端时可手动重启：`systemctl restart mm-server`。

## 7. 备份

```bash
mysqldump -uroot -p mm_zmvip_cn > /root/backup/mm_$(date +%F).sql
tar -czf /root/backup/uploads_$(date +%F).tar.gz -C /www/wwwroot/mm.zmvip.cn uploads
```

`server/.env` 与 `keys/` 单独备份，禁止提交到 Git。

## 8. 排查

| 现象 | 处理 |
| --- | --- |
| `Unit mm-server.service not found` | 重新执行 `bash deploy/install.sh`，确认脚本未被 `chown` 中断 |
| 后端起不来 / 端口占用 | `ss -ltnp | grep 18080`；修改 `.env` 的 `APP_PORT` 与 Nginx 反代端口 |
| 502 Bad Gateway | `journalctl -u mm-server -n 100`；确认 MySQL/Redis 密码与 `.env` 一致 |
| Nginx 配置报错 | 检查证书路径、`include` 目录是否存在；`/www/server/nginx/sbin/nginx -t` |
| WebSocket 无法连接 | Nginx 必须保留 `/api/ws` 的 `Upgrade`/`Connection` 头与长超时 |
| 上传 404 | `/uploads/` alias 指向真实目录，且目录属主为 `www:www` |
| 修改表结构后 | 后端启动时会执行内嵌迁移（`server/internal/db/migrations`） |