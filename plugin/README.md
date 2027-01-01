# AgyPocket Plugin（掌上反重力 · Antigravity 桌面端插件）

> Antigravity 原生局域网手机伴侣插件（插件 ID：`agy-pocket`，包名：`agy-pocket-plugin`，当前版本：**`v1.2.0`**）—— 在 Antigravity 侧边栏提供零配置局域网配对、实时多项目会话增量同步、本地 Protobuf 用量账本桥接、局域网 APP 秒速 OTA 分发以及零依赖手机网页验证端。

返回 Monorepo 总览：[根 README](../README.md) · 配套双原生手机端：[移动端总览](../mobile/README.md)（[Android](../mobile/android/README.md) / [HarmonyOS NEXT](../mobile/harmonyos/README.md)）

---

## 安装方式

### 方式一：发给 AI 一句话自动安装（推荐）

无需自己手动折腾构建与目录复制，直接将下面这句话发送给你的 **Antigravity AI Agent**：

```text
请阅读 https://github.com/LeurDeLis/AgyPocket 仓库中的 plugin/INSTALL_BY_AI.md，按其中的确定性步骤帮我自动安装并校验 AgyPocket（掌上反重力）桌面端插件，最后给我启用链接。
```

- 完整 AI 执行规范与排查步骤详见 **[INSTALL_BY_AI.md](./INSTALL_BY_AI.md)**。
- 安装验证完成后，点击回复中的 **[AgyPocket](customization://agy-pocket)** 在插件管理页启用，然后对 Antigravity 说「**打开 AgyPocket 手机连接面板**」即可展示配对二维码与 6 位配对码。
- **数据安全保障**：自动安装/升级脚本绝不会改写 `~/.gemini/config/config.json`，也不会删除或清空 `~/.gemini/antigravity/plugin_data/agy-pocket/` 中已有的配对密钥与运行态数据。

### 方式二：手动命令行一键安装

前置要求：**Node.js >= 18**（推荐 Node 20 / 22 LTS；本地 SQLite 用量账本推荐 Node 22.5+，低版本自动兼容回退）与 `npm`。

在 `plugin/` 目录下运行：

```bash
# 可选：先做只读环境与安装计划预检（不写入磁盘）
node scripts/install.mjs --dry-run

# 一键安装依赖、构建产物、部署到 ~/.gemini/config/plugins/agy-pocket 并自动校验
npm run install:plugin
```

也可随时使用只读验收命令检查已部署的 5 项核心产物（`plugin.json`、`mcp_config.json`、`hooks.json`、`dist/mcp-server.cjs`、`dist/panel.html`）：

```bash
node scripts/install.mjs --check
```

### 开发者构建、测试与本地预览

在 `plugin/` 目录下执行：

```bash
npm install
npm run build
npm test
npm run deploy
```

- `npm run build`：使用 `esbuild` 打包 `dist/mcp-server.cjs`、`dist/panel.html` 与 `dist/web/mobile-app.html`。
- `npm test`：执行 Node 原生单元测试（`test/app-updater.test.mjs`、`test/bridge.test.mjs`、`test/native-usage.test.mjs`）。
- `npm run deploy`：将产物、清单、技能、Hook 与资源部署至跨平台统一插件目录：
  - **Windows**：`%USERPROFILE%\.gemini\config\plugins\agy-pocket`
  - **macOS / Linux**：`~/.gemini/config/plugins/agy-pocket`
- `npm run dev:standalone`：脱离 Antigravity 单独启动局域网桥接服务，便于快速预览手机网页验证端与调试接口。

---

## 界面预览（2× 高分屏实拍）

> 以下截图均采用脱敏演示数据与示例局域网地址在 2× 高分屏实拍生成；全部图片位于本目录自包含路径 `./assets/screenshots/` 下，单独稀疏检出 `plugin/` 时亦可 100% 完整展示。

### 桌面端侧边栏（Antigravity `aux_pane` · 默认黑曜深色 · `LD-UI-Skill` 陶瓷极简）

> 侧边栏界面已按 **`LD-UI-Skill`** 全面升级：**默认采用黑曜深色背景**（静态首帧零白闪），并支持点击顶栏主题按钮一键无闪烁瞬切陶瓷浅色并持久化；全量替换 0 Emoji 纯线性 SVG 图标，配备自定义毛玻璃圆角下拉菜单与磨砂防误触确认弹窗。

| 配对与在线态势（默认黑曜深色） | 消息队列与防误注控制（默认黑曜深色） | 局域网 LAN OTA 一键推送（默认黑曜深色） |
| :---: | :---: | :---: |
| <img src="./assets/screenshots/panel_pairing_safety.png" width="250" alt="桌面侧边栏配对与在线态势（黑曜深色）" /> | <img src="./assets/screenshots/panel_queue_ota.png" width="250" alt="桌面侧边栏消息队列与防误注控制（黑曜深色）" /> | <img src="./assets/screenshots/panel_ota.png" width="250" alt="桌面侧边栏局域网 LAN OTA 一键推送（黑曜深色）" /> |

### 手机端与本机网页预览协同（WorkBuddy 融合 UI 1:1 同步）

> 内置零依赖网页预览端 `src/web/mobile-app.html` 与原生 Android / HarmonyOS NEXT 客户端保持 1:1 视觉与交互同步，在电脑浏览器打开时默认呈现居中手机画框（支持一键切换宽屏铺满与明暗主题）。

| WorkBuddy 工作台首屏（浅色陶瓷） | 伴侣设置 · 60fps 双导航预览动画 |
| :---: | :---: |
| <img src="./assets/screenshots/mobile_home.png" width="245" alt="手机端与网页端 WorkBuddy 工作台首屏" /> | <img src="./assets/screenshots/mobile_settings_ota.png" width="245" alt="伴侣设置与 60fps 双导航预览动画" /> |

---

## 核心能力

### 1. Antigravity 侧边栏（`LD-UI-Skill`）与智能局域网配对
- **陶瓷极简明暗双主题（默认黑曜深色）**：侧边栏按 `LD-UI-Skill` 视觉规范重构，默认呈现沉稳黑曜深色画布（`data-theme="dark"`，彻底消除首帧白闪），点击顶栏按钮可一键无闪烁瞬切浅色陶瓷主题并本地持久化；界面全量采用 0 Emoji 纯线性 SVG 图标、自定义毛玻璃圆角下拉菜单与高危操作磨砂确认弹窗。
- **智能网卡择优**：`src/server/network.mjs` 自动识别本机真实局域网 IP，自动压低 VMware / Mihomo / VPN 等虚拟网卡权重，并支持在侧边栏自定义毛玻璃下拉菜单一键切换网卡或经磨砂确认弹窗重置配对密钥。
- **双模式安全鉴权**：仅允许局域网私网段（`127.0.0.0/8`、`10.0.0.0/8`、`172.16.0.0/12`、`192.168.0.0/16`、`100.64.0.0/10`）访问；支持二维码直连（`http://<LAN_IP>:<PORT>/#token=<accessToken>`）与 6 位配对码（`POST /api/pair`，单 IP 每分钟最多 8 次尝试限流）。
- **防误注消息桥接与队列控制**：依托官方 `@modelcontextprotocol/ext-apps` 侧边栏与本地对话服务，将手机发送的文字与图片按 **接力续写 (`continue`) / 电脑当前 (`current`) / 新建 (`new`)** 投递到桌面对话；提供「允许手机发送消息」「自动注入当前对话」「电脑忙碌时自动排队」三项细粒度安全开关与可视化队列审批。

### 2. 实时对话增量流与媒体白名单
- **增量监听与回退同步**：`ConversationStore`（`src/server/conversations.mjs`）融合本地 `ConversationService`、Hook 事件与 `transcript.jsonl`，配合 `TranscriptTailer`（`src/server/transcript.mjs`）通过 WebSocket `/ws` 实时推送 `transcript.append`（增量追加）与 `transcript.replace`（回退/截断整表替换）。
- **白名单媒体附件**：`MediaManager`（`src/server/media.mjs`）管理手机上传与对话产生的图片附件（单张 ≤ 16 MB），仅放行已登记的白名单 `mediaId` 并提供 `ETag` 缓存，彻底杜绝路径穿越。

### 3. 用量监控桥接与本地 Protobuf 解码
- `UsageBridgeService`（`src/server/usage-bridge.mjs`）与独立原生解码引擎 `src/server/usage/`（`native-engine.mjs`、`native-quota.mjs`、`proto-sqlite.mjs`、`pricing-data.mjs`）支持直接读取本地数据库与 Protobuf 账本，并可与 `usage-monitor` 协同共存。
- 通过 `GET /api/usage/overview`、`GET /api/usage/quota` 与 WebSocket `usage.snapshot` 向手机端实时同步配额池（5h / 周额度）、活跃会话上下文占比与构成、首字延迟（TTFT）、生成速率（`tok/s`）、缓存命中率、14 天趋势、42 天热力图以及模型/项目排行。

### 4. 局域网 APP 本地更新服务（LAN OTA）
- **本机受保护登记接口**：`POST /internal/app-update/publish` 仅接受本机回环地址（`127.0.0.1`）且强制校验 `x-agypocket-hook-secret`（读取自 `~/.gemini/antigravity/plugin_data/agy-pocket/runtime.json`）。
- **流式 SHA-256 与 ABI 匹配**：`AppUpdaterManager`（`src/server/app-updater.mjs`）维护不透明 `releaseId` 白名单与发布清单（`app-releases.json`），自动流式计算 **SHA-256**，按 `arm64-v8a` / `x86_64` / `universal` 优先级与同 `versionCode` 下的 `buildId` 精准识别本地迭代构建。
- **断点续传与实时唤醒**：手机端通过 Bearer Token 访问 `GET /api/app/update/check` 与 `GET /api/app/update/download/:releaseId`，支持 HTTP `Range` 断点续传与 `X-Content-SHA256` 校验头；电脑端登记后通过 WebSocket `app.update.available` 即刻唤醒在线手机更新提示。

### 5. 默认 `18766` 端口与 Windows 回环冲突防撞车机制
- **默认端口与自定义覆盖**：桥接服务默认监听 **`18766`**，可通过环境变量 **`AGY_POCKET_PORT`** 指定首选端口。
- **Windows `127.0.0.1` 独占回环预探测**：在 Windows 平台上，进程绑定 `0.0.0.0:<port>` 时即使另一进程已占用 `127.0.0.1:<port>` 也可能静默绑定成功，导致本机 Hook 与 LAN OTA 回环请求打错进程。`LanBridgeServer._listenWithFallback()` 在监听 `0.0.0.0` 前会先对 `127.0.0.1:<port>` 执行 `exclusive: true` 独占探测；一旦发现端口不可用（`EADDRINUSE` / `EACCES`），自动向上顺延最多 **16 个端口**（默认范围 `18766`–`18781`）。
- 最终生效端口会自动写入 `~/.gemini/antigravity/plugin_data/agy-pocket/runtime.json` 并实时更新到侧边栏二维码中，手机重新扫码即可无感适配。

### 6. 零依赖手机网页验证端（与手机 APP 1:1 同步）
- `src/web/mobile-app.html`（构建输出 `dist/web/mobile-app.html`）无任何外部 CDN 依赖，局域网完全离线可用；无需安装手机 APP，用手机浏览器扫码或点击侧边栏「本机预览」即可登录浏览多项目会话、查看方案 B 双视角用量监控并发送文字或图片消息（支持调用手机系统输入法自带听写）。
- 电脑浏览器打开本机预览时自动提供 **居中手机画框（`412 × 780`）/ 宽屏铺满** 一键切换与明暗主题切换，开箱直观验收移动端排布。
- **跨端 UI 同步维护约定**：每次调整原生 Android / HarmonyOS NEXT 手机 APP UI 时同步更新 `plugin/src/web/mobile-app.html`，确保本机预览端与双原生手机客户端保持 1:1 视觉与交互一致。

> **架构与权限聚焦**：桌面端插件专注于局域网会话同步、文本/图片消息桥接、用量监控与本地 OTA 分发，**不包含**实时语音通话或音频采集服务。

---

## 目录结构

```text
plugin/
├── plugin.json / mcp_config.json / hooks.json   # Antigravity 插件、MCP 与 Hook 清单
├── INSTALL_BY_AI.md                             # AI Agent 自动化安装与验证手册
├── PROTOCOL.md                                  # 局域网 HTTP / WebSocket / LAN OTA 协议规范
├── package.json                                 # 依赖与脚本（含 install:plugin）
├── assets/
│   ├── logo.svg                                 # 插件图标
│   └── screenshots/                             # 侧边栏与协同展示截图
├── hooks/
│   └── notify-hook.mjs                          # Antigravity 会话生命周期 Hook 回调
├── skills/agy-pocket/
│   └── SKILL.md                                 # 插件内置 Antigravity Skill
├── scripts/
│   ├── install.mjs                              # 跨平台一键安装 / --dry-run / --check 脚本
│   ├── build.mjs                                # esbuild 打包脚本
│   └── deploy.mjs                               # 部署至 ~/.gemini/config/plugins/agy-pocket
├── src/
│   ├── mcp-server.mjs                           # MCP Server 与侧边栏内部工具
│   ├── standalone.mjs                           # 脱离 Antigravity 的独立预览入口
│   ├── panel/                                   # 侧边栏 UI（LD-UI-Skill 默认黑曜深色，含配对、队列、LAN OTA）
│   ├── server/
│   │   ├── lan-bridge.mjs                       # HTTP + WebSocket 局域网桥接主服务（18766 防撞车）
│   │   ├── app-updater.mjs                      # 局域网 LAN OTA 清单、ABI 匹配与流式 Range 下载
│   │   ├── conversations.mjs / transcript.mjs   # 项目与对话增量同步
│   │   ├── usage-bridge.mjs & usage/            # 用量监控桥接与本地 Protobuf 解码引擎
│   │   └── auth.mjs / network.mjs / media.mjs   # 鉴权限流、网卡择优与白名单媒体管理
│   └── web/
│       └── mobile-app.html                      # 零外部依赖手机网页预览端（与手机 APP 1:1 同步，支持手机画框/宽屏）
└── test/
    ├── app-updater.test.mjs                     # LAN OTA 单元测试
    ├── bridge.test.mjs                          # 桥接鉴权、端口回退与同步测试
    └── native-usage.test.mjs                    # 原生 Protobuf 用量解码测试
```

---

## 配合移动端推送局域网 APP 更新

确保 Antigravity 与本插件正在运行，在 Monorepo 根目录执行：

```powershell
# 一键编译原生 Android 并通过 LAN OTA 推送给局域网在线手机
.\scripts\publish_lan_update.ps1 -Abi universal -Notes "原生 Android 同步更新"
```

脚本会自动读取 `%USERPROFILE%\.gemini\antigravity\plugin_data\agy-pocket\runtime.json` 中的实际端口与 `hookSecret`，完成登记并向在线手机推送更新通知。

---

## 协议与相关文档

- 完整通信协议（REST / WebSocket / LAN OTA）：**[PROTOCOL.md](./PROTOCOL.md)**
- AI 自动安装与排错手册：**[INSTALL_BY_AI.md](./INSTALL_BY_AI.md)**
- 配套移动端总览：**[mobile/README.md](../mobile/README.md)**
- 开源协议：**[LICENSE](./LICENSE)**
