# 羊毛雷达：官方 API 授权接入清单

> 当前状态：本文件是接入清单，不代表任何平台已经授权。平台授权必须由开发者/店铺/联盟账号持有人在官方控制台完成；应用不得代替用户同意协议或伪造令牌。

## 统一接入架构

Android App -> HTTPS 自建后端 -> 各平台官方 API

- App 只访问自建后端，不直接持有平台密钥。
- `app_key`、`app_secret`、`access_token`、`refresh_token` 只存放在服务端密钥管理/环境变量中。
- OAuth 回调必须校验随机 `state`，使用 HTTPS，令牌加密存储，并按平台规则刷新/重新授权。
- 每个平台独立记录：开发者应用审核、权限包审核、账号授权、令牌有效期、接口调用状态。
- 只有完成真实授权并成功调用官方测试接口后，状态才能从“待授权”改为“已连接”。
- 不把演示数据标成实时优惠；无对应开放能力或未获批时显示“平台暂未开放/待审核”。

## 平台接入清单

| 平台 | 官方入口 | 授权前置条件/注意事项 | 当前状态 |
|---|---|---|---|
| 淘宝/天猫联盟 | https://pub.alimama.com/；https://developer.alibaba.com/ | 注册淘宝联盟开发者、媒体备案、创建应用并申请对应 API 权限；部分高级权限需邀约 | 待账号申请与权限审核 |
| 京东联盟 | https://union.jd.com/openplatform | 注册联盟/开发者账号，创建应用并申请联盟 API 权限；按联盟要求配置推广位 | 待账号申请与权限审核 |
| 拼多多/多多进宝 | https://jinbao.pinduoduo.com/；https://open.pinduoduo.com/ | 注册多多进宝推广账号及开放平台应用，申请多多进宝相关接口权限 | 待账号申请与权限审核 |
| 唯品会 | https://union.vip.com/ | 选择机构渠道/工具商等适用身份，按联盟要求申请开发者 API 与推广权限 | 待账号申请与权限审核 |
| 苏宁 | https://open.suning.com/ | 注册开放平台开发者、创建应用并按业务申请 API 权限；确认当前联盟推广能力是否对该主体开放 | 待账号申请与权限审核 |
| 美团 | https://open.meituan.com/ | 先确认申请的业务类型与主体资质；应用授权与具体 scope 分开核验 | 待账号申请与权限审核 |
| 抖音 | https://developer.open-douyin.com/；https://op.jinritemai.com/ | 创建对应类型应用，逐项申请权限；用户/商家授权后由后端换取并管理 token | 待账号申请与权限审核 |
| 快手 | https://open.kuaishou.com/ | 开发者入驻、应用注册、申请具体开放能力；OAuth 凭据只能放在服务端 | 待账号申请与权限审核 |
| 小红书 | https://open.xiaohongshu.com/ | 先通过应用类目/资质审核，再申请对应权限包；店铺授权须由店铺主账号完成 | 待账号申请与权限审核 |
| 福禄 | https://open.fulu.com/catalog.html | 以福禄官方开放平台实际提供的商品/权益 API、合作身份和审核要求为准 | 待核验官方能力与申请资格 |

## 真实授权所需资料

每个平台至少需要其官方控制台签发的应用标识与密钥（具体字段名称以平台为准），以及平台要求的开发者/媒体/店铺资质和授权账号。不要在聊天中发送密码、短信验证码或完整密钥。应在部署好的后端密钥配置页录入密钥。

## 联调验收标准

1. 官方控制台显示应用审核通过及对应 API 权限已开通。
2. 授权回调成功，服务端验证 `state` 并安全保存令牌。
3. 使用官方文档中的只读/测试接口成功请求，记录脱敏后的请求 ID 与结果。
4. 令牌过期、撤销、限流、无权限等错误能正确处理。
5. Android 端只显示后端确认的连接状态和真实返回的数据。

## 官方文档核对

- 淘宝联盟官方新手指南说明需成为联盟开发者、进行媒体备案、创建 AppKey 并申请 API 权限：https://developer.alibaba.com/docs/doc.htm?articleId=118970&docType=1&treeId=713
- 抖音开放平台说明调用前需申请对应权限，且 ClientSecret 不应暴露在前端：https://developer.open-douyin.com/docs/resource/zh-CN/mini-app/develop/tutorial/beginner/openapi-call-guide
- 快手开放平台 OAuth 说明需先入驻并创建应用，使用授权码换取 token，secret 应由服务器保管：https://open.kuaishou.com/platform/openApi?menu=13
- 小红书开放平台说明不同应用类目具有不同权限，且店铺授权由店铺主账号完成：https://open.xiaohongshu.com/document/developer/file/33
