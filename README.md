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
└── docs/                设计文档
```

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

## 默认账号

- 超级管理员：`1000` / 用户名 `admin`
- 首次登录后请立即修改密码