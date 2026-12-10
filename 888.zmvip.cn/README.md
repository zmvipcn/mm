# 888.zmvip.cn

原网站 `888.zmvip.cn` 的新一代迁移项目骨架。

- **Web**：Vue 3 + Vite + TypeScript
- **后端**：Go + REST
- **客户端**：ArkUI-X + ArkTS（Android / HarmonyOS / iOS 一套代码，待按新接口重建）
- **云端数据库**：PostgreSQL（独立库 `888_zmvip_cn`，与 MM 库 `mm_zmvip_cn` 分离）
- **用户体系**：MM Open API（888 不建用户表、不做用户/手机/邮箱管理）
- **业务范围**：资产、净值、股票、转让、产品、通知、交易笔记、反馈；**无聊天**
- **反向代理**：Nginx，后端只监听 `127.0.0.1:18081`

> 当前是独立新项目：旧站 `https://888.zmvip.cn`（ThinkPHP）仍在线上运行，
> 新项目部署到 `/www/wwwroot/mm.zmvip.cn/888.zmvip.cn`，不会覆盖旧站。
> 正式切换必须单独执行备份、数据迁移、验收与回滚流程，见 `docs/MIGRATION.md`。

## 当前状态

- 代码、Web 构建、Go 二进制、PostgreSQL 迁移均已完成并通过本地验证。
- 预发布环境已部署到 `/www/wwwroot/mm.zmvip.cn/888.zmvip.cn`，服务 `zmvip888-server`
  监听 `127.0.0.1:18081`，使用本机 PostgreSQL 18（库/角色 `888_zmvip_cn`）。
- `/api/healthz`、`/api/readyz`、`/api/site/config`、`/api/stats` 均返回正常。
- MM Open API 登录已打通；888 自有 JWT 会话，用户资料实时取 MM。
- 旧站业务数据已迁移到 `888_zmvip_cn`：会员 15、资产 505、净值 1612、转让 118、
  通知 424、股票 5、持仓 3、产品 11、指数 479、版本 32、文件 89、反馈 23；
  聊天/好友及操作日志按要求不迁移，旧库未删除。
- **尚未切换 Nginx**：`https://888.zmvip.cn` 仍是旧 ThinkPHP 站点；新站仍在
  `/www/wwwroot/mm.zmvip.cn/888.zmvip.cn`、`127.0.0.1:18081`。
- Web 业务页与 APP 仍待重建；当前 Web 为项目状态页。
- ArkUI-X 客户端源码完整，但当前开发机无 ArkUI-X SDK，尚未产出 APK/IPA/HAP。

## 目录

```text
888.zmvip.cn/
├── web/                 Vue 3 前端
├── server/              Go 后端（PostgreSQL）
├── app/                 ArkUI-X + ArkTS 跨端客户端
├── db/
│   ├── postgres/        云端 PostgreSQL 迁移
│   └── duckdb/          手机端 DuckDB 本地库
├── deploy/              Nginx / systemd / 安装脚本
├── docs/                架构与迁移文档
└── README.md
```

## 本地开发

### Web

```bash
cd web
npm install
npm run dev          # http://127.0.0.1:5173，/api 代理到 18081
npm run typecheck
npm run build
```

### 后端

先准备 PostgreSQL，并创建库/用户：

```sql
CREATE USER "888_zmvip_cn" WITH PASSWORD '<DB_PASSWORD>';
CREATE DATABASE "888_zmvip_cn" OWNER "888_zmvip_cn" ENCODING 'UTF8';
```

```bash
cd server
cp .env.example .env
# 修改 .env 中的 DATABASE_URL
go run ./cmd/server   # 127.0.0.1:18081
```

接口：

- `GET /api/healthz`：存活检查
- `GET /api/readyz`：PostgreSQL 就绪检查
- `GET /api/site/config`：站点配置
- `GET /api/stats`：会员/资产/通知统计
- `POST /api/auth/login`：MM Open API 登录并签发 888 JWT
- `GET /api/auth/me`：MM 用户资料 + 888 会员档案
- `GET /api/overview`：资产/净值/指数/通知/持仓聚合
- `GET /api/assets/daily`、`GET /api/net-values`：资产与净值曲线
- `GET /api/transfers`、`POST /api/transfers`、`POST /api/transfers/:id/confirm`
- `GET /api/stocks`、`GET /api/my/stocks`、`GET /api/stocks/indices`
- `GET /api/products`、`GET /api/notifications`、`GET /api/trading-notes`
- `GET /api/app/latest`
- `GET /api/admin/*`：总览、会员、转让、通知、行情、版本、反馈（需 MM 管理员）

### 客户端

用 DevEco Studio 打开 `app/`，按 IDE 提示配置 ArkUI-X SDK 与签名。
详见 `app/README.md`。当前环境未安装 ArkUI-X SDK，未在本机产出 APK/IPA。

## 部署

```bash
# 1) 构建
cd web && npm ci && npm run build && cd ..
cd server && CGO_ENABLED=0 GOOS=linux GOARCH=amd64 \
  go build -trimpath -ldflags "-s -w" -o bin/zmvip888-server ./cmd/server && cd ..

# 2) 部署到独立目录（不会改线上旧站）
DATABASE_URL='postgres://888_zmvip_cn:<PASSWORD>@127.0.0.1:5432/888_zmvip_cn?sslmode=disable' \
  bash deploy/install.sh

# 3) 旧站验收完成后，才执行切换
# CUTOVER=1 bash deploy/install.sh
```

详见 `deploy/README.md` 与 `docs/MIGRATION.md`。

## 安全

- `.env`、数据库密码、签名材料不入库。
- 后端默认仅监听 `127.0.0.1`，公网只开 80/443。
- 旧站 `888.zmvip.cn` 的数据库、上传文件和配置在切换前必须完整备份。
