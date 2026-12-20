# 活动报名小程序（app_id: `signup`）

活动报名是其中一个**带后台的小程序**，与其它小程序平级，不是总后台容器。

## 1. 资源位置

| 资源 | 路径 |
| --- | --- |
| 前台源码 | `web/public/mini/signup/` |
| 前台部署 | `web/dist/mini/signup/` |
| 入口地址 | `https://mm.zmvip.cn/mini/signup/index.html` |
| 后台组件 | `web/src/views/admin/AdminMiniSignup.vue` |
| 后台注册 | `web/src/views/admin/h5Backends.ts` |
| 服务端业务 | `server/internal/api/mini_signup.go` |
| 数据表 | `mini_signup_events`、`mini_signup_registrations` |
| 权限 | `miniapps.signup.view/edit/delete` |

## 2. 前台功能

- 查看已发布活动列表、活动详情；
- 报名、取消报名；
- 查看「我的报名」。

前台通过 `window.MM` 获取用户与 token；浏览器直接打开时为本地演示模式，不写服务器。

## 3. 接口

用户侧（需登录）：

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/mini/signup/events` | 活动列表 |
| GET | `/api/mini/signup/events/:id` | 活动详情 |
| POST | `/api/mini/signup/events/:id/register` | 报名 |
| POST | `/api/mini/signup/events/:id/cancel` | 取消报名 |
| GET | `/api/mini/signup/my` | 我的报名 |

管理侧（需 `miniapps.signup.*`）：

| 方法 | 路径 | 权限 |
| --- | --- | --- |
| GET | `/api/admin/mini/signup/events` | view |
| POST | `/api/admin/mini/signup/events` | edit |
| PUT | `/api/admin/mini/signup/events/:id` | edit |
| DELETE | `/api/admin/mini/signup/events/:id` | delete |
| GET | `/api/admin/mini/signup/events/:id/registrations` | view |
| DELETE | `/api/admin/mini/signup/registrations/:id` | edit |

## 4. 数据表

```
mini_signup_events         活动（标题、地点、时间、人数上限、状态）
mini_signup_registrations  报名记录（event_id + uid 唯一）
```

## 5. 管理后台

- 入口：管理后台 →「小程序后台」→「活动报名后台」。
- 能力：新建/编辑/删除活动，查看与移除报名名单。
- 页面顶部「新建活动」只属于活动报名后台，不会出现在小程序总列表里。

## 6. 更新与部署

1. 修改 `web/public/mini/signup/` 或 `AdminMiniSignup.vue`；
2. `cd web && npm run typecheck && npm run build`；
3. 同步 `web/dist` 并设置属主 `www:www`；
4. 若改了接口或表，重新构建并部署 `server/bin/mm-server`，重启 `mm-server`；
5. 提升小程序版本号（或在入口加 `?v=`），验证报名/取消与后台名单。
