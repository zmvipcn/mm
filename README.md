# mm.zmvip.cn 即时通讯

一套完整的即时通讯系统：Vue 3 Web 前端、Go 后端、Redis、MySQL，以及 Android / HarmonyOS / iOS 纯原生客户端。

## 目录结构

```
mm/
├── web/                 Vue 3 + Vite 前端
├── server/              Go 后端（Gin + WebSocket）
├── app/
│   ├── android/         Android 纯原生（Kotlin）
│   ├── harmony/         HarmonyOS 纯原生（ArkTS）
│   └── ios/             iOS 纯原生（SwiftUI）
├── deploy/              部署配置（Nginx / systemd / 脚本）
├── keys/                各平台签名密钥与口令（不入库敏感文件）
└── docs/                架构与 API 文档
```

- 部署：[deploy/README.md](deploy/README.md)
- 架构：[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)
- 接口：[docs/API.md](docs/API.md)

## 服务器

- 站点目录：`/www/wwwroot/mm.zmvip.cn/`
- 访问地址：<https://mm.zmvip.cn>
- 宝塔面板管理：Nginx / MySQL / Redis / SSL

## 本地开发

后端：

```bash
cd server
cp .env.example .env
go run ./cmd/server
```

前端：

```bash
cd web
npm install
npm run dev
```

## 部署

```bash
cd web && npm ci && npm run build && cd ../server
CGO_ENABLED=0 GOOS=linux GOARCH=amd64 \
  go build -trimpath -ldflags "-s -w" -o bin/mm-server ./cmd/server
cd ..
DB_PASS='MySQL密码' REDIS_PASSWORD='Redis密码' \
  ADMIN_PASSWORD='管理员密码' bash deploy/install.sh
```

后端默认监听 `18080`，Nginx 负责 HTTPS、静态资源与 `/api` 反向代理。

## 默认账号

- 超级管理员 UID：`1000`，用户名 `admin`
- 密码由部署时的 `ADMIN_PASSWORD` 决定
- 首次登录后请立即修改密码