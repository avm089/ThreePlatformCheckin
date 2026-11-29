# 快手广告助手（独立 Android 项目）

独立于「羊毛雷达」的新项目，使用 Kotlin 原生 Android，深色界面，适配 Android 6.0+。

## 当前实现
- 独立 Android 工程骨架
- 深色首页和广告接入状态页
- 未配置 AppId / 广告位 ID / SDK 时明确提示，不伪装已接入
- 不自动刷广告、不模拟点击、不伪造观看或奖励

## 接入真实快手激励视频前必须具备
1. 在快手广告开放平台申请本应用的正式 AppId。
2. 创建并审核通过激励视频广告位，取得 PosId。
3. 从快手官方渠道取得 SDK AAR 与对应版本 Demo。
4. 将官方 AAR 放入 `app/libs/`，按官方文档添加依赖、混淆规则和必要权限。
5. 实现 SDK 初始化、广告加载、展示、关闭回调；奖励应使用官方服务端回调校验，不能只依赖客户端自行加积分。
6. 在隐私政策中完整披露 SDK 收集信息、使用目的和权限；用户同意前不得初始化 SDK。

## 官方资料
- 快手广告开放平台 Android SDK 接入文档：https://static.yximgs.com/udata/pkg/KS-Android-KSAdSDk/doc/4701b963d40a77bc0f45fd71d30b57da394.pdf
- 快手开放平台：https://open.kuaishou.com/

官方文档明确要求先申请 AppId 和广告位 ID；SDK 以官方提供的 AAR 接入，激励视频广告需申请对应 PosId。没有这些材料时，无法合法请求真实广告。

## 构建
使用 Android Studio 打开本目录，JDK 17、Android SDK 35。当前版本是可编译的 UI 骨架，不包含快手 SDK AAR，因此不会展示真实广告。
