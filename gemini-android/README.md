# Gemini AI Android 客户端

这是一个独立 Android 客户端，连接单独部署的 [Sophomoresty/gemini-web2api](https://github.com/Sophomoresty/gemini-web2api) 服务端。APK 不包含也不会在手机内运行 Python 后端。

## 使用

1. 先在服务器上部署 gemini-web2api（Docker / Python 均可），确保公网 HTTPS 地址可访问。
2. 服务端配置 `api_keys`，例如 `["sk-gemini"]`。
3. 安装 APK，填写服务地址（例如 `https://api.example.com/v1`）、API Key 和模型。
4. 保存后即可聊天。客户端使用 OpenAI 兼容的 `/v1/chat/completions` 接口及 SSE 流式响应。

## 构建

在本目录执行：

```bash
gradle assembleDebug
```

产物：`app/build/outputs/apk/debug/app-debug.apk`

## 安全提示

- 建议只使用 HTTPS 服务地址；HTTP 仅适合受信任的局域网测试。
- 不要把 Gemini Cookie、Google 登录凭据或服务端 API Key 提交到 Git。
- Pro 模型是否真正路由到 Pro，取决于服务端 Gemini 账号 Cookie 和订阅配置，不由客户端保证。
