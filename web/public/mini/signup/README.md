# 活动报名（app_id: signup）

本目录只放活动报名自己的前台静态文件，与其它小程序互不影响。

- 入口：`https://mm.zmvip.cn/mini/signup/index.html`
- 用户接口：`/api/mini/signup/events`、`/events/:id/register`、`/events/:id/cancel`、`/my`
- 管理接口：`/api/admin/mini/signup/*`
- 数据表：`mini_signup_events`、`mini_signup_registrations`
- 后台页面：管理端「小程序后台 → 活动报名后台」

活动报名是其中一个带后台的小程序，不是总后台容器。新增其它小程序请新建
`web/public/mini/<app_id>/` 目录，不要放进本目录。

完整说明见仓库 `docs/miniapps/signup.md`。
