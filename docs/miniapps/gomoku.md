# 五子棋小程序（app_id: `gomoku`）

纯前端独立小游戏，无服务端接口、无数据表、无独立后台。

## 资源位置

| 资源 | 路径 |
| --- | --- |
| 前台源码 | `web/public/mini/gomoku/` |
| 前台部署 | `web/dist/mini/gomoku/` |
| 入口地址 | `https://mm.zmvip.cn/mini/gomoku/index.html` |
| 后台 | 无 |
| 数据表 | 无 |

## 功能

- 人机对战（玩家黑棋先行，AI 白棋）；
- 双人本地对战；
- 悔棋、重新开始；
- 五子连珠判胜并高亮连线；
- 人机战绩本地保存。

## 实现要点

- Canvas 绘制 15×15 棋盘，按容器宽度与 DPR 自适应；
- AI 使用启发式评分：先检查自身必胜点与对手必堵点，再按活四 / 冲四 / 活三等棋型打分；
- 落子后四方向检测连子，达到 5 子即胜；
- 原生容器内通过 `MM.invoke('toast', { text })` 提示，浏览器直接打开时忽略。

## 更新与部署

1. 修改 `web/public/mini/gomoku/` 下文件；
2. `cd web && npm run typecheck && npm run build`；
3. 同步 `web/dist` 并设置属主 `www:www`；
4. 提升 `mini_apps` 中该小程序版本号（或入口加 `?v=`），在 APP「发现」验证。

## 联机对战（1.1.0）

- 数据表：`mini_gomoku_rooms`（迁移 `015_mini_gomoku_online.sql`）；
- 接口：`/api/mini/gomoku/rooms/current|match|join|:id|:id/move|:id/leave|:id/rematch`；
- 每步限时 30 秒，由服务端判定超时（当前行棋方判负）；
- 前端通过 `MMChannel` 获取登录 Token，轮询房间状态同步棋盘与倒计时。
