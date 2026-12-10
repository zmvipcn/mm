# 888.zmvip.cn 客户端（ArkUI-X + ArkTS）

一套 ArkTS 代码面向 Android、HarmonyOS、iOS，基于 ArkUI-X 跨平台工程。

## 目录

```text
app/
├── AppScope/                         应用级配置与资源
├── entry/
│   ├── src/main/ets/
│   │   ├── entryability/             应用入口
│   │   ├── pages/Index.ets           首页（API 状态、本地 DuckDB 演示）
│   │   └── common/
│   │       ├── ApiClient.ets         云端 Go API 客户端
│   │       ├── DuckDB.ets            端侧数据访问层（默认内存驱动）
│   │       └── Models.ets            数据模型
│   ├── native/duckdb/                DuckDB NAPI 桥接示例（需手动启用）
│   └── src/main/resources/           页面、颜色、字符串
├── .arkui-x/android/                 Android 壳工程
├── .arkui-x/ios/                     iOS 壳工程
├── build-profile.json5
└── oh-package.json5
```

## 环境

- DevEco Studio 5.0.3+ / ArkUI-X SDK 2.0.0.27（API 12）
- Android：JDK 17、Android SDK
- iOS：macOS + Xcode
- HarmonyOS：DevEco Studio + HarmonyOS SDK
- 首次打开工程时按 IDE 提示配置 SDK、签名和 `local.properties`

## 构建

ArkUI-X 使用 ACE Tools 构建跨平台产物（具体命令以本机 ArkUI-X SDK 版本为准）：

```bash
# Android
ace build apk

# iOS（需 macOS/Xcode）
ace build ios
```

HarmonyOS 侧可在 DevEco Studio 中运行，或使用 Hvigor 构建 HAP：

```bash
hvigorw assembleHap
```

当前 CI/开发机没有安装 ArkUI-X SDK，因此仓库只保证源码结构完整，未在本机产出 APK/IPA。

## DuckDB

`entry/src/main/ets/common/DuckDB.ets` 定义了端侧数据访问协议：

- 默认 `MemoryDuckDBDriver`：用于 UI 预览，不依赖原生库。
- 生产 `NativeDuckDBDriver`：通过 `entry/native/duckdb` 的 NAPI 桥接调用 DuckDB。
- 建表 SQL：`db/duckdb/001_local.sql`。
- 接入步骤：见 `entry/native/duckdb/README.md`。

Android、HarmonyOS、iOS 需要分别提供 DuckDB 原生库；未接入前 APP 仍可运行并展示 UI。

## 云端 API

- 生产：`https://888.zmvip.cn/api`
- 本地：`http://127.0.0.1:18081/api`（修改 `common/ApiClient.ets` 的 `API_ORIGIN`）
- 当前提供 `/api/healthz`、`/api/site/config`、`/api/stats`

## 说明

- 应用包名：`cn.zmvip.mm888`
- 当前版本：`0.1.0` / build `1`
- Android 壳工程默认使用 debug 签名，仅用于本地调试；正式发布前必须换成生产签名。
- iOS/Android 原生壳由 ArkUI-X 生成，包名、Bundle ID、签名需按发布环境调整。
