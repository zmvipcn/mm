# MM HarmonyOS 客户端

纯原生 ArkTS（Stage 模型）客户端，使用 `@ohos.net.http`、`@ohos.net.webSocket` 与 PersistentStorage。

## 功能

- 用户名 / UID 登录、注册、会话持久化
- 好友列表、在线状态、未读数
- 单聊：文本、图片（相册选择后上传并发送）
- 消息发送状态、对方正在输入、断线 3 秒自动重连、30 秒心跳
- 个人资料：昵称、简介、头像 URL 或从相册上传头像
- 修改密码、退出登录

## 环境

- DevEco Studio 5.0 及以上
- HarmonyOS SDK API 12（`5.0.0(12)`）
- 一台 HarmonyOS NEXT 真机或模拟器

## 打开与运行

1. DevEco Studio 打开 `app/harmony`。
2. 首次打开等待 hvigor / ohpm 依赖同步完成。
3. `File > Project Structure > Signing Configs` 勾选自动签名并登录华为账号。
4. 选择 `entry` 模块与设备，点击 Run。

工程未提交任何签名材料；`build-profile.json5` 中不绑定固定签名配置，便于在不同开发者机器上自动签名。

命令行构建（在 DevEco 终端或已配置 hvigor 的环境）：

```bash
hvigorw assembleHap --mode module -p product=default -p module=entry@default -p buildMode=debug
```

产物位于 `entry/build/default/outputs/default/`。

## 结构

```
app/harmony/
├── AppScope/                       应用级配置与图标
├── entry/src/main/ets/
│   ├── entryability/EntryAbility   入口 Ability
│   ├── common/Models.ets           数据模型
│   ├── common/ApiClient.ets        HTTP / WebSocket / 上传封装
│   └── pages/Index.ets             登录、会话列表、聊天、资料等界面
├── entry/src/main/resources/       字符串、颜色、图标
├── build-profile.json5             产品与模块配置
└── hvigorfile.ts                   构建脚本
```

## 配置

服务端地址在 `entry/src/main/ets/common/ApiClient.ets` 顶部：

```ts
const ORIGIN = 'https://mm.zmvip.cn'
const BASE_URL = ORIGIN + '/api'
const WS_URL = 'wss://mm.zmvip.cn/api/ws'
```

图片上传大小限制 20 MB，格式为服务端允许的图片类型。
