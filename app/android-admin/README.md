# MM Android 管理端

仅管理员登录的 Android 原生管理客户端，使用 Kotlin、Jetpack Compose、Material 3、OkHttp。

- 概览、用户、反馈、客户端版本、我的五个模块
- 登录后二次校验管理员角色，普通账号无法进入
- 用户搜索/筛选、禁用启用、超级管理员调整角色
- 反馈流转与删除
- 客户端版本推送 test / 下线
- 应用内检查更新、断点续传下载并安装 APK

## 构建

```bash
cd app/android-admin
JAVA_HOME=/opt/jdk17 PATH=/opt/jdk17/bin:$PATH \
ANDROID_SDK_ROOT=/opt/android-sdk ANDROID_HOME=/opt/android-sdk \
/opt/gradle-8.7/bin/gradle assembleRelease --no-daemon
```

产物：`app/build/outputs/apk/release/app-release.apk`

- 包名：`cn.zmvip.mm.admin`，可与用户端 `cn.zmvip.mm` 共存
- 首次版本：`1.0.0` / build `1`
- 更新平台标识：`android-admin`
- 生产签名复用 `keys/android-release.jks`
- 首次安装包存放在 Web 管理后台「文件管理 → 管理端安装包」私有目录；应用内更新走后台版本记录
