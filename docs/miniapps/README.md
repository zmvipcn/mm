# MM 多小程序接入与部署文档

本文说明如何在 MM 中接入一个**全新的、独立的小程序**（前台 + 可选后台），以及如何部署发布。

核心原则：

- 每个小程序以 `app_id` 为唯一标识，**前台目录、接口、数据表、后台页面全部独立**。
- 管理后台分两个页面：
  - **小程序前台**：所有小程序的前台入口列表，点卡片直接打开。
  - **小程序后台**：只有“带后台的小程序”会出现在这里，每个后台相互独立、同级并列。
- **活动报名只是其中一个带后台的小程序**，不是总后台容器。新增后台不要再塞进活动报名。

---

## 1. 独立资源规范

| 资源 | 规范 |
| --- | --- |
| 前台源码 | `web/public/mini/<app_id>/` |
| 前台部署 | `web/dist/mini/<app_id>/` |
| 入口地址 | `https://mm.zmvip.cn/mini/<app_id>/index.html` |
| 用户接口 | `/api/mini/<app_id>/*` |
| 管理接口 | `/api/admin/mini/<app_id>/*` |
| 数据表 | `mini_<app_id>_*` |
| 上传文件 | `/uploads/mini/<app_id>/*` |
| 后台页面组件 | `web/src/views/admin/AdminMini<Name>.vue` |
| 后台注册表 | `web/src/views/admin/h5Backends.ts` |
| 权限 | `miniapps.<app_id>.view/edit/delete` |

服务端会校验入口地址：只要站点内入口以 `/mini/` 开头，就必须位于自己的
`/mini/<app_id>/` 目录下，指向其它小程序目录会返回 400。

---

## 2. 小程序前台

### 2.1 新建静态目录

```
web/public/mini/<app_id>/
├── index.html
├── style.css
└── app.js
```

纯静态页面，无需额外构建。浏览器直接打开时没有原生桥，请自行 Mock 降级。

### 2.2 JSBridge

APP 仅在来源为 `https://mm.zmvip.cn` 的页面注入全局对象 `window.MM`，所有调用返回 Promise：

```js
const user = await MM.invoke('getUserInfo')
const token = await MM.invoke('getToken')
await MM.invoke('toast', { text: '你好' })
await MM.invoke('storageSet', { key: 'k', value: 'v' })
await MM.invoke('openPage', { url: 'https://mm.zmvip.cn' })
await MM.invoke('close')
```

| API | 参数 | 返回 |
| --- | --- | --- |
| `getUserInfo` | 无 | `{ uid, username, nickname, avatar, bio }` |
| `getToken` | 无 | 当前登录 token |
| `getAppInfo` | 无 | `{ app_id, version }` |
| `toast` | `{ text }` | `{ shown: true }` |
| `storageSet` | `{ key, value }` | `{ saved: true }` |
| `storageGet` | `{ key }` | `{ value }` |
| `storageRemove` | `{ key }` | `{ removed: true }` |
| `openPage` | `{ url, external? }` | `{ opened: true }` |
| `close` | 无 | 关闭当前小程序容器 |

### 2.3 在管理后台登记

1. 登录管理后台 →「小程序前台」→「管理小程序」→「新建」。
2. 填写：
   - `app_id`：2–64 位字母、数字、下划线或短横线；
   - 名称、描述、图标；
   - 入口地址：必须为自己的 `/mini/<app_id>/index.html`；
   - 版本、可见分组（`all` / `test` / `formal`）、排序；
   - 原生能力权限（`getUserInfo`、`getToken`、`toast`、`storage`、`openPage`、`close`）。
3. 保存后 APP「发现」页即可看到。

---

## 3. 小程序后台（可选）

带后台的小程序才需要本节。每个后台都是独立项目，**不要复用活动报名组件作为容器**。

### 3.1 服务端接口

在 `server/internal/api/` 下新增该小程序的业务文件，例如 `mini_<app_id>.go`，并在
`server/internal/api/app.go` 中注册：

```go
// 用户侧
auth.GET("/mini/<app_id>/items", a.Mini<Name>ListItems)
auth.POST("/mini/<app_id>/items", a.Mini<Name>CreateItem)

// 管理侧
admin.GET("/mini/<app_id>/items", a.RequirePermission(Perm<Name>View), a.AdminMini<Name>List)
admin.POST("/mini/<app_id>/items", a.RequirePermission(Perm<Name>Edit), a.AdminMini<Name>Create)
```

### 3.2 数据表

在 `server/internal/db/migrations_pg/` 追加迁移，表名使用 `mini_<app_id>_*` 前缀：

```sql
CREATE TABLE IF NOT EXISTS mini_<app_id>_items (
  id BIGSERIAL PRIMARY KEY,
  title TEXT NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
```

### 3.3 权限

在 `server/internal/api/permissions.go` 增加：

```go
Perm<Name>View   = "miniapps.<app_id>.view"
Perm<Name>Edit   = "miniapps.<app_id>.edit"
Perm<Name>Delete = "miniapps.<app_id>.delete"
```

并在权限分组中登记，便于在「权限管理」中分配。

### 3.4 后台页面组件

新增 `web/src/views/admin/AdminMini<Name>.vue`，只负责该小程序自己的数据。

### 3.5 注册到后台列表

编辑 `web/src/views/admin/h5Backends.ts`：

```ts
import AdminMiniSignup from './AdminMiniSignup.vue'
import AdminMiniYourApp from './AdminMiniYourApp.vue'

export const h5BackendModules: H5BackendModule[] = [
  {
    key: 'signup',
    appId: 'signup',
    name: '活动报名',
    description: '活动创建、报名名单与数据管理',
    component: markRaw(AdminMiniSignup)
  },
  {
    key: 'your-app',
    appId: 'your-app',
    name: '你的小程序',
    description: '这个后台只管理你的小程序数据',
    component: markRaw(AdminMiniYourApp)
  }
]
```

保存后，「小程序后台」页会出现新的独立卡片，与活动报名同级。

---

## 4. 构建与部署

### 4.1 Web（含小程序前台静态文件）

```bash
cd web
npm run typecheck
npm run build
```

同步 `web/dist` 到服务器站点 Web 根目录；覆盖前先备份，完成后属主设为 `www:www`：

```bash
STAMP=$(date +%Y%m%d-%H%M%S)
# 服务器：
# cp -a /www/wwwroot/mm.zmvip.cn/web/dist /www/wwwroot/mm.zmvip.cn/web/dist.bak-$STAMP
# tar -xzf /tmp/web-dist.tar.gz -C /www/wwwroot/mm.zmvip.cn/web/dist
# chown -R www:www /www/wwwroot/mm.zmvip.cn/web/dist
```

### 4.2 Server（有接口 / 数据表变更时）

```bash
cd server
CGO_ENABLED=0 GOOS=linux GOARCH=amd64 \
  go build -trimpath -ldflags "-s -w" -o bin/mm-server ./cmd/server
```

部署：

```bash
# 服务器：
# cp -a /www/wwwroot/mm.zmvip.cn/server/bin/mm-server \
#      /www/wwwroot/mm.zmvip.cn/server/bin/mm-server.bak-$(date +%Y%m%d-%H%M%S)
# install -m 755 /tmp/mm-server /www/wwwroot/mm.zmvip.cn/server/bin/mm-server
# chown www:www /www/wwwroot/mm.zmvip.cn/server/bin/mm-server
# systemctl restart mm-server
```

数据表迁移按现有迁移执行方式处理（启动或运维脚本），确认迁移已应用。

### 4.3 发布检查

- [ ] 前台：`https://mm.zmvip.cn/mini/<app_id>/index.html` 可打开。
- [ ] 入口校验：把入口改到其它目录应返回 400。
- [ ] 后台：对应卡片可进入，只展示该小程序数据。
- [ ] APP：底部「发现」和管理端「更多 → 小程序」均能看到。
- [ ] 旧版本升级：提升 `version`，入口可加 `?v=` 参数。

---

## 5. 常见问题

| 现象 | 处理 |
| --- | --- |
| 入口地址报 400 | 入口不在自己的 `/mini/<app_id>/` 下，改为独立目录 |
| 打开一直刷新 | 后台内置浏览器对非 Vue 页面（无 `#app`）已跳过渲染校验；确认用的是最新管理端 |
| 小程序列表解析失败 | `permissions` 必须按数组返回 |
| 更新后未生效 | 提升版本号，入口 URL 加 `?v=` |
| 新后台不显示 | 检查 `h5BackendModules` 是否注册、账号是否有对应权限 |
| 其它小程序目录 | 禁止共用一个目录；按 `app_id` 各建各的 |
