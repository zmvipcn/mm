# MM Windows 客户端（规划中）

Windows 端为后续新增平台，当前仅完成目录与工程准备工作，**暂不包含可编译软件**。

## 规划技术栈

- .NET 8 + WinUI 3（Windows App SDK）
- C# + XAML，纯原生桌面客户端
- `HttpClient` + `ClientWebSocket`，与 Web / Android / HarmonyOS / iOS 共用现有 HTTP 与 WebSocket 协议
- Windows 凭据管理器保存登录 token
- MSIX 或单文件 EXE 分发，生产签名证书不提交仓库

## 目录准备

```
app/windows/
├── src/         后续放置 MM.Windows 解决方案与源码
├── assets/      图标、安装包资源
├── docs/        架构与构建说明
└── README.md
```

## 后续开发顺序

1. 建立 WinUI 3 解决方案与登录、会话、通讯录、聊天页面。
2. 接入 `https://mm.zmvip.cn/api` 与 `wss://mm.zmvip.cn/api/ws`。
3. 支持文本、图片、文件、未读数、正在输入、断线重连。
4. 配置生产代码签名并接入客户端版本更新。

## 构建环境（规划）

- Windows 10 1809 及以上 / Windows 11
- Visual Studio 2022 17.10+，安装 .NET 桌面开发与 Windows App SDK
- .NET SDK 8.0

> 当前 Linux 构建机不具备 Windows App SDK 工具链，因此本轮不生成安装包。
