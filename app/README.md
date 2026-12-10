# 客户端源码目录

本目录存放 MM 各客户端源码，服务器部署目录 `/www/wwwroot/mm.zmvip.cn/app/` 与本目录保持一致。

## 目录

| 目录 | 说明 | 包名 |
| --- | --- | --- |
| `android/` | Android 用户端（Kotlin + Jetpack Compose） | `cn.zmvip.mm` |
| `android-admin/` | Android 管理端（Kotlin + Jetpack Compose） | `cn.zmvip.mm.admin` |
| `harmony/` | HarmonyOS 用户端 | — |
| `harmony-admin/` | HarmonyOS 管理端 | — |
| `ios/` | iOS 用户端 | — |
| `windows/` | Windows 桌面端 | — |

## 禁止入库/上服务器的文件

以下文件含签名口令或本机路径，只保留 `.example` 模板：

- `local.properties`
- `keystore.properties`
- `*.jks`、`*.keystore`、`*.p12`
- `build/`、`.gradle/`、`node_modules/`、`oh_modules/`、`Pods/`、`DerivedData/`
- 构建产物：`*.apk`、`*.aab`、`*.hap`、`*.har`

正式签名材料只放在：

- 本地：`/workspace/keys/android-release.jks`、`/workspace/keys/android-signing.env`
- 服务器：`/www/wwwroot/mm.zmvip.cn/keys/android-release.jks`、`/www/wwwroot/mm.zmvip.cn/keys/android-signing.env`

## 同步到服务器

在开发机执行（排除签名文件和构建产物）：

```bash
cd /workspace
tar -czf /tmp/mm-app-src.tgz \
  --exclude='*/build' --exclude='*/.gradle' --exclude='*/.idea' --exclude='*/.git' \
  --exclude='*/node_modules' --exclude='*/oh_modules' --exclude='*/.hvigor' \
  --exclude='*/Pods' --exclude='*/DerivedData' --exclude='*/xcuserdata' \
  --exclude='*/keystore.properties' --exclude='*/local.properties' \
  --exclude='*.jks' --exclude='*.keystore' --exclude='*.p12' \
  --exclude='*.apk' --exclude='*.aab' --exclude='*.hap' --exclude='*.har' \
  app
# 上传 /tmp/mm-app-src.tgz 后，在服务器执行：
# cd /www/wwwroot/mm.zmvip.cn && tar -xzf /tmp/mm-app-src.tgz && chown -R www:www app
```

更完整的构建、部署与迁移步骤见项目根目录 `DEPLOYMENT.md` 和 `MIGRATION.md`。
