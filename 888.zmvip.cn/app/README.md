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

## 环境（本机构建机已就绪）

- ArkUI-X SDK：`/opt/arkuix/19`（5.1.1.112, API 19）、`/opt/arkuix/18`（5.1.0.104, API 18）
- OpenHarmony SDK：`/opt/harmony/ohsdk`（5.1.0.125）；HarmonyOS SDK：`/opt/harmony/hossdk`
- ACE Tools / Command Line Tools：`/opt/harmony/command-line-tools`
- Android：JDK 17、Android SDK（Platform 33、Build-Tools 30.0.3/34.0.0）
- 环境变量：`source /etc/profile.d/arkuix.sh`
- Gradle 依赖经阿里云镜像解析（见 `.arkui-x/android/build.gradle`），规避 `dl.google.com` 超时
- iOS：仍需 macOS + Xcode，本机无法编译

## 构建（命令行）

```bash
# 生产签名 Release APK（arm64）
app/scripts/build-android.sh

# 可选：debug / 指定平台
app/scripts/build-android.sh --debug --target-platform arm64

# 构建 HAP（当前无 HarmonyOS 签名材料，产物为 unsigned）
app/scripts/build-hap.sh
```

产物路径：

- APK：`.arkui-x/android/app/build/outputs/apk/release/app-release.apk`
- HAP：`entry/build/default/outputs/default/entry-default-unsigned.hap`

### Android 签名

- `scripts/prepare-signing.sh` 从仓库根 `keys/android-signing.env` 读取口令，生成
  `.arkui-x/android/signing.properties`（已 gitignore，权限 600），供 Gradle `release` 使用；
  未配置时回退到 debug 签名。
- 生产密钥与口令只保存在 `keys/`（不入库）。HAP 签名需要 HarmonyOS 证书与 provision（p12/p7b），
  放到 `keys/` 后在 `build-profile.json5` 配置 `signingConfigs`。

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
- Release APK 已使用生产证书（`CN=MM, O=ZM VIP`）签名，密钥来自 `keys/android-release.jks`。
- iOS/Android 原生壳由 ArkUI-X 生成，包名、Bundle ID、签名需按发布环境调整。
- 尚无连接设备/模拟器，APK 仅完成命令行构建与签名校验，未做真机运行验证。
