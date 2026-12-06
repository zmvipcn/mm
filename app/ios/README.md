# MM iOS（SwiftUI）

纯原生 iOS 客户端，使用 SwiftUI、async/await、URLSession、URLSessionWebSocketTask 与 PhotosUI。

## 功能

- 登录 / 注册（自动分配 UID，支持用户名或用户 ID 登录）
- 会话列表、未读数、在线状态、最后一条消息预览
- 单聊 / 群聊消息（文本、图片），WebSocket 实时收发
- 好友列表、搜索用户、好友申请接受 / 拒绝
- 个人资料编辑、相册头像上传、退出登录
- 浅色 / 深色模式自适应，iPhone 与 iPad 布局

服务端地址集中在 `MM/APIClient.swift`：

```swift
static let origin = "https://mm.zmvip.cn"
static let baseURL = origin + "/api"
static let wsURL = "wss://mm.zmvip.cn/api/ws"
```

## 环境

- macOS 13 及以上
- Xcode 15 及以上
- iOS 16.0 及以上
- Swift 5.9（工程使用 Swift 5 语言模式）

## 打开与运行

```bash
open app/ios/MM.xcodeproj
```

1. 在 Xcode 中选择 `MM` target → Signing & Capabilities。
2. 选择自己的开发者 Team，必要时修改 Bundle Identifier（默认 `cn.zmvip.mm`）。
3. 选择 iPhone 模拟器或真机，运行 `Cmd + R`。

首次启动需允许访问相册，用于上传头像和聊天图片。

## 构建发布包

```bash
cd app/ios
xcodebuild -project MM.xcodeproj -scheme MM \
  -configuration Release -destination 'generic/platform=iOS' \
  -archivePath build/MM.xcarchive archive
```

导出 IPA 需要 `keys/ios-appstore.mobileprovision` 与 `keys/ios-distribution.p12` 对应的
App Store 描述文件与分发证书（不提交到 Git），在 Xcode Organizer 中导出即可。

## 目录

```
app/ios/
├── MM.xcodeproj/            Xcode 工程与共享 Scheme
└── MM/
    ├── MMApp.swift          入口与根路由
    ├── Models.swift         数据模型
    ├── APIClient.swift      HTTP / 上传 / 地址
    ├── SessionStore.swift   token 与用户持久化
    ├── MMStore.swift        状态、WebSocket、业务编排
    ├── Theme.swift          品牌色与渐变
    ├── Components.swift     头像、时间、空状态等
    ├── LoginView.swift      登录 / 注册
    ├── MainView.swift       消息 / 通讯录 / 我的
    ├── ChatView.swift       聊天窗口
    ├── Sheets.swift         用户搜索与资料编辑
    ├── Assets.xcassets      AppIcon / AccentColor
    └── Info.plist
```

## 说明

- token 保存在 `UserDefaults`，退出登录后清理；生产环境可替换为 Keychain。
- 图片经 `UIImage` 重新编码为 JPEG 后以 multipart 上传到 `/api/upload`，消息内容保存相对地址。
- 图片消息、头像展示使用 `AsyncImage`，自动拼接 `https://mm.zmvip.cn`。
- WebSocket 30 秒心跳、断线 3 秒重连，协议与 Web / Android / HarmonyOS 一致。
- 当前版本不注册 APNs 推送令牌；后端已提供 `/api/devices`，可按需接入 `UNUserNotificationCenter`。
- 群聊由 Web / API 创建，iOS 端可查看成员数并收发群消息。