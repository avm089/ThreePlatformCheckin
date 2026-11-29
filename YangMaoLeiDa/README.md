# 羊毛雷达 Android 原型 1.1

## 已实现
- Kotlin 原生 Android 深色首页
- 平台分类入口与关键词搜索
- SharedPreferences 本地收藏
- 我的页面、安全提示和演示数据说明
- 新增 API 接口中心：淘宝/天猫联盟、京东联盟、拼多多、多多进宝、唯品会、苏宁、美团、抖音、快手、小红书、福禄
- 每个平台提供官方文档与开放平台注册入口，可从 APK 内打开
- 接口状态明确标记为“待授权 / 待配置”，不会伪装成已接通
- minSdk 23 / targetSdk 35

## API 接入说明
APK 中的“接口”页目前是官方接口目录和申请入口，不代表已经获取平台授权或接通实时优惠。各平台需要分别注册开发者/联盟账号、申请具体 API 权限并遵守平台审核要求。

推荐架构：Android APK -> 自建后端 API -> 各平台官方 API。AppKey、AppSecret、OAuth token 等凭据只保存在服务端环境变量或密钥管理服务中，禁止写进 APK 或提交到 Git。服务端负责签名、令牌刷新、限流、错误处理、缓存和数据标准化。

平台入口：
- 淘宝/天猫联盟：https://developer.alibaba.com/ （联盟入口：https://pub.alimama.com/）
- 京东联盟：https://union.jd.com/openplatform
- 拼多多开放平台：https://open.pinduoduo.com/ （多多进宝：https://jinbao.pinduoduo.com/）
- 唯品会联盟：https://union.vip.com/
- 苏宁开放平台：https://open.suning.com/
- 美团开放平台：https://openapi.meituan.com/
- 抖音开放平台：https://open.douyin.com/ （电商：https://op.jinritemai.com/）
- 快手开放平台：https://open.kuaishou.com/
- 小红书开放平台：https://open.xiaohongshu.com/
- 福禄开放平台：https://open.fulu.com/catalog.html

## 数据真实性与安全
当前优惠卡片均为演示内容，不是实时活动，也不承诺返利。接入真实数据前必须取得对应平台授权。不要伪造订单、会员资格或返利，不绕过平台风控，不抓取未授权数据。领取优惠时应通过平台官方 App 或网站核验活动规则。

## 构建
本仓库提供 GitHub Actions。进入 Actions，运行 **Build YangMaoLeiDa APK**，成功后下载 `YangMaoLeiDa-debug-apk` Artifact。
本地可用 Android Studio 打开本目录，安装 Android SDK 35 后执行 Build APK(s)。
