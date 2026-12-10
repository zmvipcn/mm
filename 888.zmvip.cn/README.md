# 888.zmvip.cn

原网站 `888.zmvip.cn` 的新一代迁移项目骨架。

- **Web**：Vue 3 + Vite + TypeScript
- **后端**：Go + REST
- **客户端**：ArkUI-X + ArkTS（Android / HarmonyOS / iOS 一套代码）
- **云端数据库**：PostgreSQL
- **手机端数据库**：DuckDB（本地缓存/离线）
- **反向代理**：Nginx，后端只监听 `127.0.0.1:18081`

> 当前是独立新项目：旧站 `https://888.zmvip.cn`（ThinkPHP）仍在线上运行，
> 新项目部署到 `/www/wwwroot/888.zmvip.cn-new`，不会覆盖旧站。
> 正式切换必须单独执行备份、数据迁移、验收与回滚流程，见 `docs/MIGRATION.md`。

## 当前状态

- 代码、Web 构建、Go 二进制、PostgreSQL 迁移均已完成并通过本地验证。
- 预发布环境已部署到 `/www/wwwroot/888.zmvip.cn-new`，服务 `zmvip888-server`
  监听 `127.0.0.1:18081`，使用本机 PostgreSQL 18（库/角色 `zmvip888`）。
- `/api/healthz`、`/api/readyz`、`/api/site/config`、`/api/stats` 均返回正常。
- **尚未切换 Nginx**：`https://888.zmvip.cn` 仍是旧 ThinkPHP 站点。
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
CREATE DATABASE zmvip888;
CREATE USER zmvip888 WITH PASSWORD '<DB_PASSWORD>';
GRANT ALL PRIVILEGES ON DATABASE zmvip888 TO zmvip888;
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
- `GET /api/stats`：用户/会话/消息统计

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
DATABASE_URL='postgres://zmvip888:<PASSWORD>@127.0.0.1:5432/zmvip888?sslmode=disable' \
  bash deploy/install.sh

# 3) 旧站验收完成后，才执行切换
# CUTOVER=1 bash deploy/install.sh
```

详见 `deploy/README.md` 与 `docs/MIGRATION.md`。

## 安全

- `.env`、数据库密码、签名材料不入库。
- 后端默认仅监听 `127.0.0.1`，公网只开 80/443。
- 旧站 `888.zmvip.cn` 的数据库、上传文件和配置在切换前必须完整备份。
