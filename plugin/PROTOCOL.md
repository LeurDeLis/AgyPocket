# AgyPocket LAN Protocol (`v1.2.0`)

本协议用于 Antigravity 桌面插件（项目名 `agy-pocket-plugin` / 插件 ID `agy-pocket`）与手机网页端、跨端客户端（Flutter Android / HarmonyOS NEXT & 原生 Android `AgyPocket`）之间的局域网双向同步、用量监控与本地 OTA 更新。

## 1. 安全与配对

- 仅允许局域网私网段（`127.0.0.0/8`、`10.0.0.0/8`、`172.16.0.0/12`、`192.168.0.0/16`、`100.64.0.0/10`）连接。
- 方式 A（扫码）：二维码内含 `http://<LAN_IP>:<PORT>/#token=<accessToken>`，客户端读取后应立即写入本地安全存储并清除 URL Hash。
- 方式 B（6 位配对码）：`POST /api/pair` 携带 `{ "pin": "123456" }`，校验通过后返回 `{ "ok": true, "token": "<accessToken>" }`（单 IP 每分钟最多 8 次错误尝试）。
- 所有 `/api/*` 业务接口须携带请求头：`Authorization: Bearer <accessToken>`。

## 2. REST API

| Method | Path | 说明 |
| :--- | :--- | :--- |
| `GET` | `/api/health` | 公开探活，返回版本、能力标志与 `requiresAuth: true` |
| `POST` | `/api/pair` | 用 6 位 PIN 换取长期 Access Token |
| `GET` | `/api/status` | 获取桥接状态、桌面侧边栏是否在线、已连设备与局域网安装包列表 |
| `GET` | `/api/conversations?projectId=&limit=50` | 获取按项目分组的会话列表（融合 `ConversationService` + Hook 元数据 + 本地 `transcript.jsonl`） |
| `GET` | `/api/conversations/:id/messages?limit=80` | 读取清洗后的对话记录（含折叠的思考摘要、工具调用摘要与安全登记的 `attachments` 图片清单） |
| `POST` | `/api/media/upload` | 上传手机拍摄/相册图片（支持 `Content-Type: image/*` 二进制流或 JSON Base64，单张 ≤ 16 MB），返回 `media.id` |
| `GET` | `/api/media/:id` | 获取已登记的对话图片（仅放行白名单 `mediaId`，支持 `ETag` 缓存） |
| `POST` | `/api/messages/send` | 发送文本/图片问题 `{ text, mediaIds?, target: "current"|"new"|"continue", conversationId?, projectId?, inputSource? }` |
| `GET` | `/api/queue` | 查询最近手机消息送达队列状态 |
| `GET` | `/api/usage/overview?range=today\|7d\|30d\|all&sessionId=&force=1` | 只读桥接本机用量统计概览（配额池、实时速率/上下文与构成、多窗口汇总、14 天趋势、42 天热力图、模型与项目排行） |
| `GET` | `/api/usage/quota?force=1` | 轻量化配额与活跃会话速率快照（毫秒级本地快照读取） |
| `GET` | `/api/app/update/check?platform=android&appId=&abi=&versionCode=&buildId=` | 检查局域网最新本地安装包（按 `appId` 与设备 ABI 匹配，支持同版本号按 `buildId` 检测更新） |
| `GET` | `/api/app/update/download/:releaseId` | 白名单流式下载已登记的局域网安装包（支持 `Range` 与 `X-Content-SHA256` 校验头） |

## 3. WebSocket 实时通道（`/ws`）

连接建立后 6 秒内必须发送认证帧：

```json
{ "type": "auth", "token": "<accessToken>", "clientName": "Android App", "deviceType": "android" }
```

### 对话同步、用量与更新帧

- 客户端 → 服务端：
  - `{ "type": "subscribe", "conversationId": "<uuid>" }`：订阅目标会话的增量 `transcript.jsonl` 监听。
  - `{ "type": "unsubscribe" }`：取消当前会话订阅。
  - `{ "type": "chat.send", "text": "...", "target": "current"|"new"|"continue", "conversationId": "...", "mediaIds": [] }`
  - `{ "type": "usage.refresh" }`：请求立即推送一次轻量化 `usage.snapshot` 实时快照。
  - `{ "type": "ping" }`：心跳探活（服务端回复 `pong`）。
- 服务端 → 客户端：
  - `{ "type": "auth.ok", "clientId": "...", "status": {...}, "usageSnapshot": {...} }`
  - `{ "type": "transcript.append", "conversationId": "...", "items": [...] }`
  - `{ "type": "transcript.replace", "conversationId": "...", "messages": [...], "runState": "..." }`
  - `{ "type": "conversation.status", "conversationId": "...", "runState": "RUN_STATE_RUNNING"|"RUN_STATE_IDLE" }`
  - `{ "type": "conversations.updated" }`
  - `{ "type": "usage.snapshot", "snapshot": {...} }`
  - `{ "type": "bridge.status", "status": {...} }`
  - `{ "type": "message.queued" | "message.delivery", "item": {...} }`
  - `{ "type": "task.completed", "conversationId": "...", "title": "...", "projectName": "...", "preview": "..." }`
  - `{ "type": "app.update.available", "release": {...} }`：电脑端登记新局域网安装包后向在线手机推送更新通知
