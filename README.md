# mm.zmvip.cn 即时通讯

一套完整的即时通讯系统：Vue 3 Web 前端、Go 后端、Redis、MySQL，以及 Android / HarmonyOS / iOS 纯原生客户端；另含 Android / HarmonyOS 管理端 APP 与 Windows 客户端规划目录。

## 目录结构

```
mm/
├── web/                 Vue 3 + Vite 前端
├── server/              Go 后端（Gin + WebSocket）
├── app/
│   ├── android/         Android 纯原生（Kotlin）
│   ├── harmony/         HarmonyOS 纯原生（ArkTS）
│   ├── android-admin/   Android 管理端（仅管理员，支持应用内更新）
│   ├── harmony-admin/   HarmonyOS 管理端（仅管理员）
│   ├── ios/             iOS 纯原生（SwiftUI）
│   └── windows/         Windows 客户端（规划中）
├── deploy/              部署配置（Nginx / systemd / 脚本）
├── keys/                各平台签名密钥与口令（不入库敏感文件）
└── docs/                架构与 API 文档
```

- 部署与运维：[DEPLOYMENT.md](DEPLOYMENT.md)
- 迁移手册：[MIGRATION.md](MIGRATION.md)
- 快速部署：[deploy/README.md](deploy/README.md)
- 架构：[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)
- 接口：[docs/API.md](docs/API.md)

## 服务器

- 站点目录：`/www/wwwroot/mm.zmvip.cn/`
- 访问地址：<https://mm.zmvip.cn>
- 管理后台：登录后从「我的 → 管理后台」进入（仅 `admin` / `super_admin`），直达地址 <https://mm.zmvip.cn/admin>
- APP 下载：<https://mm.zmvip.cn/download>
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

后端默认只监听 `127.0.0.1:18080`（`APP_HOST`），Nginx 负责 HTTPS、静态资源与 `/api` 反向代理；详情见 [DEPLOYMENT.md](DEPLOYMENT.md)。

## 原生客户端

| 平台 | 技术栈 | 构建环境 | 说明 |
| --- | --- | --- | --- |
| Android | Kotlin + Jetpack Compose | JDK 17、Android SDK 34、Gradle 8.7 | `cd app/android && ./gradlew assembleRelease`（生产签名） |
| Android 管理端 | Kotlin + Jetpack Compose | JDK 17、Android SDK 34、Gradle 8.7 | `cd app/android-admin && ./gradlew assembleRelease`（生产签名，仅管理员可登录） |
| HarmonyOS | ArkTS Stage 模型 | DevEco Studio 5.0+、HarmonyOS SDK API 12 | 打开 `app/harmony` 自动签名后运行 |
| HarmonyOS 管理端 | ArkTS Stage 模型 | DevEco Studio 5.0+、HarmonyOS SDK API 12 | 打开 `app/harmony-admin`，仅管理员可登录 |
| iOS | SwiftUI | Xcode 15+、iOS 16+ | 打开 `app/ios/MM.xcodeproj`，选择 Team 后运行 |
| Windows | .NET 8 + WinUI 3（规划） | Windows 11、Visual Studio 2022 | 当前仅准备目录，暂未开发 |

三端均支持登录 / 注册、好友与在线状态、单聊文本与图片、未读数、正在输入、断线重连、资料与头像修改、修改密码。

Web 与 Android 端均有独立的「我的 / 设置 / 关于」页面：多账号保存与切换、退出登录、软件更新检查、常见问题与意见反馈。Android 支持应用内断点续传下载并直接安装 APK，并本地缓存最近会话、好友与聊天记录，断网时仍可查看。管理后台上线首页统计、用户、文件、客户端版本、系统配置、帮助中心与反馈处理，测试分组可直接推送 APK 安装包。Android / HarmonyOS 管理端 APP 仅管理员可登录，安装包只存放在管理后台「文件管理 → 管理端安装包」私有目录，不展示在 Web 首页或公共下载页；Android 管理端支持与用户端一致的应用内检查、断点续传与安装更新。
Android 生产签名 Release 包已在 JDK 17 + Android SDK 34 环境构建通过；HarmonyOS / HarmonyOS 管理端需 DevEco Studio，iOS 需 macOS + Xcode，Windows 端待后续开发。
签名材料说明见 [keys/README.md](keys/README.md)。

## 测试账号

开发环境保留 UID `1001` 作为测试账号（管理员角色、`test` 分组，不会被清理）。密码由部署方单独交付，不写入仓库。

## 默认账号

- 超级管理员 UID：`1000`，用户名 `admin`
- 密码由部署时的 `ADMIN_PASSWORD` 决定
- 首次登录后请立即修改密码