# 五子棋（app_id: gomoku）

五子棋小游戏，支持人机、本机双人、联机对战（房间号匹配）与每步 30 秒倒计时。
联机数据表 `mini_gomoku_rooms`，接口 `/api/mini/gomoku/*`，无独立管理后台。

## 功能

- 人机对战：玩家执黑先行，AI 执白；
- 双人对战：同一设备轮流落子；
- 联机对战：快速匹配或输入 6 位房间号加入，每步 30 秒倒计时，超时判负，支持再来一局；
- 悔棋、重新开始；
- 五子连珠自动判胜并高亮连线；
- 本地记录人机战绩（胜 / 负 / 平）。

## 资源

| 资源 | 路径 |
| --- | --- |
| 前台源码 | `web/public/mini/gomoku/` |
| 入口地址 | `https://mm.zmvip.cn/mini/gomoku/index.html` |
| 数据表 | `mini_gomoku_rooms` |
| 接口 | `/api/mini/gomoku/rooms/*` |
| 后台 | 无 |

## 说明

- 使用 Canvas 绘制 15×15 棋盘，适配手机与桌面；
- 通过 `MM.invoke('toast')` 在原生容器内提示结果，浏览器中自动忽略；
- 战绩保存在浏览器 `localStorage`，不影响其它小程序。

完整接入规范见 `web/public/mini/README.md` 与仓库 `docs/miniapps/README.md`。
