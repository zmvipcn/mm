# AGENTS.md

本文件给后续 AI / 开发者使用：在本仓库完成**任何代码改动**后，必须走完下面的发布流程，不能只改本地。

## 固定发布流程（每次改动都必须执行）

1. **本地验证**
   - Web：`cd web && npm run typecheck && npm run build`
   - Server：`cd server && CGO_ENABLED=0 GOOS=linux GOARCH=amd64 go build -trimpath -ldflags "-s -w" -o bin/mm-server ./cmd/server`
   - 只改文档/资源时可跳过构建，但仍需部署对应静态资源。
2. **部署到服务器**（见下方路径）
   - 同步 `web/dist`，必要时同步 `server/bin/mm-server` 并重启 `mm-server`。
   - 改动 nginx 配置时：先 `nginx -t`，再 `systemctl reload nginx`。
3. **推送 GitHub**
   - 提交信息简洁、符合现有风格；推送时如遇 GnuTLS 错误使用：
     `LD_PRELOAD=/usr/lib/x86_64-linux-gnu/libcurl.so.4 git push`
4. **线上验证**
   - `https://mm.zmvip.cn/`、`/api/healthz`、`/download` 返回正常。
   - 改动相关接口用测试账号实际登录验证。

> 服务器凭据、数据库密码、JWT 密钥等只放在服务器 `.env` 或本地密钥文件，**禁止**写入仓库。

## 线上路径

- 站点根目录：`/www/wwwroot/mm.zmvip.cn/`
- Web 静态文件：`/www/wwwroot/mm.zmvip.cn/web/dist/`（nginx root）
- 后端二进制：`/www/wwwroot/mm.zmvip.cn/server/bin/mm-server`
- 后端配置：`/www/wwwroot/mm.zmvip.cn/server/.env`
- 上传文件：`/www/wwwroot/mm.zmvip.cn/uploads/`
- APP 下载：`/www/wwwroot/mm.zmvip.cn/downloads/`，对外 `https://mm.zmvip.cn/downloads/`
- nginx 站点配置：`/www/server/panel/vhost/nginx/mm.zmvip.cn.conf`
- systemd 服务：`mm-server`

## 部署约定

- 覆盖 `web/dist`、`server/bin/mm-server` 前先保留带时间戳的备份（如 `dist.bak-<stamp>`、`mm-server.bak-<stamp>`）。
- 部署后属主统一为 `www:www`。
- 后端重启：`systemctl restart mm-server`。
- Android 产物发布为 `downloads/mm-android-latest.apk`，下载页引用 `/downloads/mm-android-latest.apk`。
- Android 一律构建**生产签名 Release APK**，禁止再发布 debug 包；`versionName` 按 `1.0.1`、`1.0.2` 递增，`versionCode` 同步 `+1`。
- 签名材料只放在 `keys/android-release.jks` 与 `keys/android-signing.env`（均已忽略入库），服务器备份到 `/www/wwwroot/mm.zmvip.cn/keys/`，权限 `600`。
- Android 上传管理后台后必须自动推送到 `test` 分组，同时替换静态包 `downloads/mm-android-latest.apk`。

## 关键约定

- 登录字段为 `account`（用户名或 UID），测试账号 `1001 / zmvip1001`（管理员、测试分组、永不清理）。
- 管理后台即 Web 的 `/admin`，管理员登录后在侧栏/底部「管理」进入。
- 管理后台地址：`https://mm.zmvip.cn/admin`；APP 下载页：`https://mm.zmvip.cn/download`。
- UID 从 1000 递增且可复用，1000 为超级管理员。
- 原生客户端源码在 `app/android`、`app/harmony`、`app/ios`。
