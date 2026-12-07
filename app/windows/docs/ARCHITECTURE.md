# Windows 客户端架构规划

## 分层

- `MM.Windows.App`：WinUI 3 界面与导航
- `MM.Windows.Core`：API 客户端、WebSocket、数据模型、本地缓存
- `MM.Windows.Tests`：协议与缓存单元测试

## 与服务端约定

- 登录字段：`account`（用户名或 UID）+ `password`
- Bearer Token：`Authorization: Bearer <token>`
- API 基址：`https://mm.zmvip.cn/api`
- WebSocket：`wss://mm.zmvip.cn/api/ws?token=<token>`
- 客户端版本检查：`GET /api/app/latest?platform=windows&group=<group>&version=<version>&build=<build>`

## 安全

- Token 使用 Windows Credential Manager 保存，不写入明文配置文件。
- 安装包使用 EV / OV 代码签名证书，证书与口令仅保存在 `keys/` 或部署机。
- 下载更新包必须校验 SHA-256 后再执行安装。
