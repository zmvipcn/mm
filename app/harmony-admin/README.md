# MM HarmonyOS 管理端

纯原生 ArkTS（Stage 模型）管理后台 APP，仅允许 `admin` / `super_admin` 登录。普通用户即使输入正确密码也会被拒绝。

## 功能

- 管理员账号登录、角色校验、会话持久化
- 概览：用户、在线、消息、会话、管理员、待处理反馈、分组分布
- 用户管理：搜索、按状态筛选、启用 / 禁用、超级管理员调整角色
- 反馈管理：按状态筛选、开始处理、标记完成、删除
- 客户端版本：查看版本列表、推送 `test` 分组、下线版本
- 退出登录

## 分发方式

管理端安装包**不进入 Web 首页与公共下载页**，只上传到服务端私有目录，并通过：

`Web 管理后台 → 文件管理 → 管理端安装包（仅管理员）`

进行上传与下载。私有目录未配置为 Nginx 静态目录，下载接口需管理员 Token。

## 环境

- DevEco Studio 5.0 及以上
- HarmonyOS SDK API 12（`5.0.0(12)`）
- HarmonyOS NEXT 真机或模拟器

## 打开与构建

1. DevEco Studio 打开 `app/harmony-admin`。
2. 等待 hvigor / ohpm 同步。
3. `File > Project Structure > Signing Configs` 配置自动签名。
4. 构建 Release HAP：

```bash
hvigorw assembleHap --mode module -p product=default -p module=entry@default -p buildMode=release
```

产物位于 `entry/build/default/outputs/default/`。

当前构建机没有 DevEco Studio / HarmonyOS SDK，故本轮只提交可构建源码，HAP 需在具备工具链的机器上生成后上传。

## 配置

服务端地址在 `entry/src/main/ets/common/ApiClient.ets`：

```ts
export const ORIGIN: string = 'https://mm.zmvip.cn';
export const BASE_URL: string = `${ORIGIN}/api`;
```

应用包名：`cn.zmvip.mm.admin`，与普通客户端 `cn.zmvip.mm` 区分，可同时安装。

## 结构

```
app/harmony-admin/
├── AppScope/                        应用级配置与图标
├── entry/src/main/ets/
│   ├── entryability/EntryAbility    入口 Ability
│   ├── common/Models.ets            管理端数据模型
│   ├── common/ApiClient.ets         管理员 API 封装
│   └── pages/Index.ets              登录、概览、用户、反馈、版本、我的
└── build-profile.json5              产品配置
```
