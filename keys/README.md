# 客户端签名密钥目录

该目录用于集中保存各平台发布签名所需的密钥、证书与口令。敏感文件已在 `.gitignore` 中排除，不会提交到 GitHub。

## Android

- 发布证书：`android-release.jks` / `android-release.keystore`
- 别名、storePassword、keyPassword 记录在 `android-signing.env`
- 打包参数通过 `app/android/keystore.properties` 引用

## HarmonyOS

- 签名证书：`harmony-release.p12`
- Profile：`harmony-release.p7b`
- 口令记录在 `harmony-signing.env`

## iOS

- 分发证书：`ios-distribution.p12`
- 描述文件：`ios-appstore.mobileprovision`
- 口令记录在 `ios-signing.env`

> 部署服务器上的实际密钥保存在 `/www/wwwroot/mm.zmvip.cn/keys/`，请限制目录权限为 `700`。