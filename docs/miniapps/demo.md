# 示例小程序（app_id: `demo`）

用于演示 H5 小程序如何接入原生桥与后台配置，没有独立业务后台。

## 资源位置

| 资源 | 路径 |
| --- | --- |
| 前台源码 | `web/public/mini/demo/` |
| 前台部署 | `web/dist/mini/demo/` |
| 入口地址 | `https://mm.zmvip.cn/mini/demo/index.html` |
| 数据表 | 无 |
| 后台 | 无（不会出现在「小程序后台」页） |

## 演示内容

- `MM.invoke('getUserInfo')`、`getToken`、`getAppInfo`；
- `toast`、`storageSet/Get/Remove`、`openPage`、`close`；
- 浏览器直接打开时使用 Mock 数据降级。

## 新增同类“仅前台”小程序

1. 复制 `web/public/mini/demo/` 为 `web/public/mini/<新 app_id>/`；
2. 修改页面内容与 `app.js`；
3. 管理后台 →「小程序前台」→「管理小程序」新建，入口填自己的 `/mini/<新 app_id>/index.html`；
4. 构建部署并在 APP「发现」验证。
