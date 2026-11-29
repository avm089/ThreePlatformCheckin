# 羊毛雷达 Android 原型 1.0

## 已实现
- Kotlin 原生 Android 深色首页
- 平台分类入口与关键词搜索
- SharedPreferences 本地收藏
- 我的页面、安全提示和演示数据说明
- minSdk 23 / targetSdk 35

## 数据真实性
当前优惠卡片均为演示内容，不是实时活动，也不承诺返利。接入淘宝联盟、京东联盟、拼多多推广等真实数据，必须先取得各平台授权并通过服务端安全保存凭据。不要将 API 密钥写入 APK。

## 构建
本仓库提供 GitHub Actions。进入 Actions，运行 **Build YangMaoLeiDa APK**，成功后下载 `YangMaoLeiDa-debug-apk` Artifact。
本地可用 Android Studio 打开本目录，安装 Android SDK 35 后执行 Build APK(s)。
