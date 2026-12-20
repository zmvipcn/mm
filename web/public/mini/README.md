# MM 小程序目录规范

多小程序按 `app_id` 完全独立。一个 `app_id` 一个目录，禁止把新小程序放进其它小程序目录。

```
web/public/mini/
├── demo/         示例小程序（仅前台）
├── gomoku/       五子棋（仅前台）
├── signup/       活动报名（带独立后台）
└── <app_id>/     以后新增的小程序
```

每个小程序目录：

```
<app_id>/
├── index.html
├── style.css
├── app.js
└── README.md
```

约定：

- 入口地址必须是自己的目录：`https://mm.zmvip.cn/mini/<app_id>/index.html`；
- 服务端会校验入口路径，指向其它小程序目录会被拒绝；
- 用户接口：`/api/mini/<app_id>/*`；
- 管理接口：`/api/admin/mini/<app_id>/*`；
- 数据表：`mini_<app_id>_*`；
- 上传文件：`/uploads/mini/<app_id>/*`；
- 带后台的小程序才在管理端「小程序后台」显示，后台通过
  `web/src/views/admin/h5Backends.ts` 注册，与活动报名同级。

完整接入与部署文档见仓库 `docs/miniapps/README.md`，或在管理端
「小程序前台 / 小程序后台 → 接入文档」中查看。

JSBridge 摘要（仅同源页面注入，调用返回 Promise）：

```js
await MM.invoke('getUserInfo')
await MM.invoke('getToken')
await MM.invoke('toast', { text: '你好' })
await MM.invoke('storageSet', { key: 'k', value: 'v' })
await MM.invoke('openPage', { url: 'https://mm.zmvip.cn' })
await MM.invoke('close')
```
