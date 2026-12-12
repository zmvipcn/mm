# MM Android（Kotlin + Jetpack Compose）

## 1.0.16 浏览器工具栏精简

- 地址输入框、粘贴、打开合并到前进/后退/刷新同一行，移除刷新右侧的网址显示。
- 当前页面地址直接显示在地址输入框中。

## 1.0.15 内置浏览器与复制粘贴

- 新增内置浏览器：我的 → 内置浏览器，支持地址栏、后退/前进/刷新、粘贴并打开。
- 聊天消息中的 `http(s)://`、`www.` 链接自动识别并高亮，点击在 APP 内打开。
- 消息文本支持长按自由选择复制；输入区「+」面板新增「粘贴」，地址栏也可读取剪贴板。
- 允许内置浏览器打开 http 页面（`usesCleartextTraffic=true`）。

纯原生 Android 客户端，使用 Kotlin、Jetpack Compose、Material 3、OkHttp、Coil。

## 1.0.9 更新页优化

- 软件更新中的版本号不再显示构建号括号。

## 1.0.8 弱网秒开

- 启动时不再等待 `/auth/me`：有本地会话立即进入主界面，最多只等待 1.5 秒读取本地缓存。
- 会话、好友、好友请求和 WebSocket 在后台并行刷新，弱网下仍可先查看缓存内容。
- 顶部仅在同步期间显示「正在同步…」，网络异常时提示已使用本地缓存。

## 功能

- 登录 / 注册（自动分配 UID）
- 会话列表、未读数、在线状态
- 单聊 / 群聊消息（文本、图片），WebSocket 实时收发
- 好友列表、搜索用户、好友申请接受/拒绝
- 个人资料编辑、头像上传
- 「我的 - 设置」：多账号保存与切换、添加账号、退出当前账号
- 「我的 - 关于」：应用内检查更新、断点续传下载、直接安装，常见问题与意见反馈
- 本地缓存：最近会话、好友、申请与聊天记录（每个会话保留最近 200 条），断网可查看，可在「设置 - 清除本地缓存」清理
- 深色模式、移动端自适应 UI

服务端地址集中在 `data/ApiClient.kt`：

```kotlin
const val ORIGIN = "https://mm.zmvip.cn"
const val BASE_URL = "$ORIGIN/api"
const val WS_URL = "wss://mm.zmvip.cn/api/ws"
```

## 环境

- JDK 17
- Android SDK Platform 34 / Build Tools 34
- Gradle 8.7（已内置 wrapper）

## 构建

生产发布必须使用 Release 签名包，版本号每次递增（`versionName` 加补丁号、`versionCode` 加 1）：

```bash
cd app/android
./gradlew assembleRelease
# 产物：app/build/outputs/apk/release/app-release.apk
```

Android Studio 直接打开 `app/android` 目录即可。

## 发布签名

发布密钥只在首次发布时生成一次，后续必须复用，丢失后将无法覆盖安装升级（不要提交到 Git）：

```bash
keytool -genkeypair -v \
  -keystore keys/android-release.jks \
  -alias mm \
  -keyalg RSA -keysize 4096 -validity 10000
```

口令记录在 `keys/android-signing.env`，并备份到服务器。

复制 `keystore.properties.example` 为 `app/android/keystore.properties` 并填写：

```properties
storeFile=../../keys/android-release.jks
storePassword=你的store密码
keyAlias=mm
keyPassword=你的key密码
```

`storeFile` 相对 `app/android` 目录解析。配置存在时 `assembleRelease` 自动签名，发布前用 `apksigner verify` 校验。

生产密钥同时备份到服务器 `/www/wwwroot/mm.zmvip.cn/keys/`（权限 700）。发布包上传管理后台后自动推送给 `test` 分组，并替换 `downloads/mm-android-latest.apk`。

## 目录

```
app/src/main/java/cn/zmvip/mm/
├── MainActivity.kt         入口与页面切换
├── MainViewModel.kt        状态、WebSocket、业务编排
├── data/
│   ├── ApiClient.kt        HTTP / 上传 / 地址
│   ├── Models.kt           数据模型
│   ├── MmRepository.kt     API 封装
│   └── SessionStore.kt     token / 用户持久化
└── ui/
    ├── Theme.kt            品牌主题
    ├── Common.kt           头像、时间、空状态
    ├── LoginScreen.kt      登录注册
    ├── MainScreen.kt       会话 / 通讯录 / 我的
    └── ChatScreen.kt       聊天窗口
```

## 说明

- 首次启动需网络可用；Token 失效会自动回到登录页。
- 图片以 multipart 上传到 `/api/upload`，消息内容保存相对地址。
- WebSocket 30 秒心跳、断线 3 秒重连，与 Web 端协议一致。
- 当前版本群聊由 Web/API 创建，APP 内可查看群成员数并收发群消息。