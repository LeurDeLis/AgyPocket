# AgyPocket（掌上反重力）

> **Antigravity 局域网手机伴侣全栈 Monorepo（当前统一版本：`v1.2.0`）** —— 集桌面端 Antigravity 插件（`plugin/`，`v1.2.0`）、原生 Android 客户端（`mobile/android/`，`v1.2.0 (#120)`）与纯原生 HarmonyOS NEXT 客户端（`mobile/harmonyos/`，`v1.2.0 (#1020000)`）于一体，局域网私网直连，实时同步电脑端多项目会话、查看配额与上下文态势，并支持免数据线局域网 OTA 更新。

---

## 发给 AI 一句话，自动安装桌面插件（推荐）

无需手动克隆或逐条敲命令，**直接复制下面这句话发送给你的 Antigravity AI**，即可全自动完成构建与部署：

```text
请阅读 https://github.com/LeurDeLis/AgyPocket 仓库中的 plugin/INSTALL_BY_AI.md，按其中的确定性步骤帮我自动安装并校验 AgyPocket（掌上反重力）桌面端插件，安装完成后给我可点击的启用链接。
```

**AI 会自动帮你完成：**
1. 稀疏检出 `plugin/` 目录（不下载移动端源码，若本地已有仓库则直接复用）；
2. 运行跨平台安装脚本 `plugin/scripts/install.mjs` 自动安装依赖、构建产物并部署到 Antigravity 统一插件目录（`~/.gemini/config/plugins/agy-pocket`），**完整保留你原有的配对密钥与运行数据**，且绝不改写宿主 `config.json`；
3. 自动运行 `--check` 校验核心产物齐全，并回复可点击的启用链接 **[AgyPocket](customization://agy-pocket)**；
4. 点击链接启用插件后，对 Antigravity 说「**打开 AgyPocket 手机连接面板**」即可弹出局域网扫码二维码与 6 位配对码。

> 手动安装或详细排错指南请见 **[plugin/INSTALL_BY_AI.md](./plugin/INSTALL_BY_AI.md)** 与 **[桌面插件文档](./plugin/README.md)**。

---

## 三端模块导航

| 模块 | 路径与独立文档 | 版本 | 技术栈与定位 | 适用场景 |
| :--- | :--- | :--- | :--- | :--- |
| **桌面端插件** | [`plugin/`](./plugin/README.md) · [AI 自装手册](./plugin/INSTALL_BY_AI.md) · [通信协议](./plugin/PROTOCOL.md) | `v1.2.0` | Node.js ESM + MCP Apps SDK + `LD-UI-Skill` 侧边栏 + WebSocket + 原生 Protobuf 解码 | Antigravity 默认黑曜深色侧边栏配对、实时对话流桥接、用量账本同步、局域网 LAN OTA 与手机画框网页预览端 |
| **手机端总览** | [`mobile/`](./mobile/README.md) | `v1.2.0` | WorkBuddy 陶瓷克制美学融合 UI（Android & HarmonyOS NEXT 双端对齐） | 了解手机端整体交互设计、双端技术与权限对比、共同安全红线 |
| **原生 Android** | [`mobile/android/`](./mobile/android/README.md) | `v1.2.0 (#120)` | Kotlin 2.2 + Jetpack Compose + OkHttp + CameraX / ZXing + Coil | Android 8.0+ 主力原生客户端，支持 `lan` / `github` / `store` 三通道更新 |
| **纯原生鸿蒙 NEXT** | [`mobile/harmonyos/`](./mobile/harmonyos/README.md) | `v1.2.0 (#1020000)` | 纯原生 ArkTS / ArkUI Stage 模型（零 Flutter 依赖，原生 `@kit.*` 系统能力） | HarmonyOS NEXT（API 17+）手机/平板原生客户端，仅申请 `ohos.permission.INTERNET` |

---

## 核心特性与全新 WorkBuddy 融合 UI

移动端双端（原生 Android + 纯原生 HarmonyOS NEXT）全面落地 **WorkBuddy 陶瓷克制美学融合 UI**（浅色温润陶瓷 + 墨石深色双主题）：

- **双导航模式与 60fps 动态可视化预览**：设置页内置「**抽屉直达**（默认）」与「**工作台优先**」双陶瓷卡片，内嵌 60fps 微缩手机交互动画（支持暂停/恢复）实时演示导航编排，一键即刻切换。
  - **抽屉直达**：打开即进入最近对话，82% 宽右推式卡片侧抽屉秒切多项目与会话；
  - **工作台优先**：以项目工作台与桌面实时运行态势带为核心中枢，适合同时巡检多个运行中任务。
- **方案 B 双视角分段用量监控**：顶部清晰划分为 **`配额与实时`**（Hero 3 池同心 5h/周配额双环、顶部只读套餐徽章、活跃会话速率与可折叠 4 色上下文构成条）与 **`历史与排行`**（今天 / 7 天 / 30 天 / 全部 4 时域切换、2×2 KPI、14 天柱状趋势 / 42 天翡翠绿热力图、模型与项目消耗 Top6 排行联动直达），支持自定义模块开关。
- **近全宽悬浮陶瓷药丸底栏**：左右 `16dp/16vp` 近全宽全胶囊悬浮底栏，3 等分横排（对话/工作台 · 监控 · 伴侣），墨黑/反白实心选中滑块配合运行态翡翠绿角标点。
- **顶栏融合态零遮挡灵动刘海**：实时上下文占比与 `tok/s` 收归聊天顶栏标题下方微胶囊，彻底告别正文遮挡；点击呼出毛玻璃暗底居中按步遥测浮层（2×2 KPI + 倒序工具/模型调用步明细）。
- **舱内左置单钮纯白悬浮输入舱**：左侧内嵌发送模式胶囊（点击上弹「接力续写 / 电脑当前 / 新建」防误注三模式浮卡），右侧 `+` 展开仅图片拍照/相册托盘（最多 6 张），保留自研 Markdown / LaTeX / 可一键复制代码块与思考步骤折叠渲染。
- **零冲突局域网桥接与免数据线 OTA**：桌面端默认监听 **`18766`** 端口（支持 `AGY_POCKET_PORT` 覆盖与 Windows `127.0.0.1` 回环冲突自动顺延防撞车），原生 Android 支持 `publish_lan_update.ps1` 一键编译并通过局域网 SHA-256 校验秒推覆盖安装。

---

## 界面预览（2× 高分屏实拍）

> 以下均为全新升级后的双端 2× Retina 高保真界面实拍（使用脱敏演示数据），完整覆盖 **WorkBuddy 陶瓷克制美学融合 UI**（浅色陶瓷 / 墨石深色双主题）与 **`LD-UI-Skill` 默认黑曜深色桌面侧边栏**。

### 手机端核心界面（Android & HarmonyOS NEXT 1:1 对齐）

| 方案 A 聊天主屏 · 顶栏融合刘海 | 82% 右推卡片侧抽屉 | 工作台优先模式 | 墨石深色 · 方案 B 双视角监控 | 伴侣设置 · 60fps 双导航动画 |
| :---: | :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/app_chat.png" width="168" alt="方案 A 聊天主屏与顶栏融合刘海" /> | <img src="docs/screenshots/app_drawer.png" width="168" alt="82% 右推卡片侧抽屉" /> | <img src="docs/screenshots/app_home.png" width="168" alt="工作台优先模式首屏" /> | <img src="docs/screenshots/app_usage.png" width="168" alt="墨石深色方案 B 双视角用量监控" /> | <img src="docs/screenshots/app_settings_ota.png" width="168" alt="伴侣设置与 60fps 双导航预览动画" /> |

### 桌面端协同与本机画框预览

> 桌面侧边栏已按 **`LD-UI-Skill`** 全面重构：**默认采用黑曜深色主题**（零首帧白闪），支持顶栏一键无闪烁瞬切陶瓷浅色；点击侧边栏「本机预览」即可在电脑浏览器中以 **居中手机画框 / 宽屏铺满** 视角 1:1 实时交互。

| 侧边栏 · 配对与在线态势（默认黑曜深色） | 侧边栏 · 队列与防误注控制（默认黑曜深色） | 电脑本机居中手机画框预览（`mobile-app.html`） |
| :---: | :---: | :---: |
| <img src="plugin/assets/screenshots/panel_pairing_safety.png" width="196" alt="默认黑曜深色侧边栏配对与在线态势" /> | <img src="plugin/assets/screenshots/panel_queue_ota.png" width="196" alt="默认黑曜深色侧边栏消息队列与防误注控制" /> | <img src="docs/screenshots/web_desktop_preview.png" width="468" alt="电脑本机浏览器居中手机画框预览" /> |

---

## Monorepo 目录结构

```text
AgyPocket/
├── plugin/                         # Antigravity 桌面端插件（Node.js / MCP App / LAN Bridge）
│   ├── INSTALL_BY_AI.md            # AI Agent 自动化安装与验收手册
│   ├── PROTOCOL.md                 # 局域网 HTTP / WebSocket / LAN OTA 协议规范
│   ├── README.md                   # 桌面端插件独立文档
│   ├── scripts/                    # install.mjs（一键自装）/ build.mjs / deploy.mjs
│   ├── src/                        # MCP Server、侧边栏 UI、局域网桥接、用量解码、手机网页端
│   └── test/                       # Node 原生单元测试
├── mobile/                         # 移动端全原生双端实现
│   ├── README.md                   # 手机端融合 UI 架构与双端对比总览
│   ├── android/                    # 原生 Android（Kotlin + Jetpack Compose，com.example.agypocket）
│   └── harmonyos/                  # 纯原生 HarmonyOS NEXT（ArkTS / ArkUI，com.mfk.agypocket.hm）
├── scripts/
│   └── publish_lan_update.ps1      # Windows 一键编译并推送局域网 LAN OTA 更新脚本
├── docs/
│   └── screenshots/                # 手机端 2x 高分屏实拍与本机画框预览截图
├── LICENSE                         # 开源协议
└── README.md                       # 本文件（Monorepo 总览）
```

---

## 整体快速开始

### 第一步：安装并启动桌面端插件
- **AI 一键安装（推荐）**：复制顶部一句话发送给 Antigravity，完成后点击 **[AgyPocket](customization://agy-pocket)** 启用；
- **手动命令行安装**：
  ```bash
  cd plugin
  npm run install:plugin
  ```
- 启用后对 Antigravity 说「**打开 AgyPocket 手机连接面板**」，侧边栏会自动优选真实局域网网卡并生成扫码二维码与 6 位配对码（默认端口 **`18766`**，如端口被占用将自动顺延至 `18766`–`18781` 并同步体现在二维码中）。

### 第二步：手机端直连电脑
确保手机与电脑处于同一局域网 / Wi-Fi，任选以下方式连接：
- **原生 Android**：按 [`mobile/android/README.md`](./mobile/android/README.md) 编译安装后，点击「扫码一键配对」或输入 `<局域网IP>:18766` + 6 位 PIN；
- **纯原生 HarmonyOS NEXT**：按 [`mobile/harmonyos/README.md`](./mobile/harmonyos/README.md) 在华为 DevEco Studio 签名安装后，调用系统 `ScanKit` 扫码或输入 PIN 直连；
- **零安装网页验证端**：直接用手机浏览器扫描桌面侧边栏二维码即可离线体验查看与发送。

---

## 安全与权限红线

AgyPocket 严格遵守以下最小权限与本地隐私边界：

1. **纯局域网私网直连，零云端中转**：桥接服务仅接受私网段连接（`127.0.0.0/8`、`10.0.0.0/8`、`172.16.0.0/12`、`192.168.0.0/16`、`100.64.0.0/10`），所有对话数据、图片附件与用量账本均只在你的本机局域网内流转；`/api/*` 须经 Bearer Token 鉴权，`POST /api/pair` 实施单 IP 每分钟 8 次限流。
2. **零麦克风录音权限**：Android 端与 HarmonyOS NEXT 端均**不申请麦克风录音或后台音频常驻权限**，不包含实时语音通话模块；输入框仅支持文本、图片（≤ 6 张）以及手机系统输入法自带听写。
3. **开源免费与只读边界**：无账号注册、无商业订阅入口（监控页套餐徽章仅只读展示桌面端 Antigravity 级别）；手机端不提供切换 AI 模型、打断运行中任务或删改/置顶会话等越权写操作；桌面侧边栏支持细粒度控制发送与防误注队列。
4. **分发与安装合规**：Android `store` 通道打包时自动合入覆盖清单剥离 `REQUEST_INSTALL_PACKAGES` 权限；HarmonyOS NEXT 端严格遵循系统安全规范，仅申请 `ohos.permission.INTERNET`，不提供 `.hap` 侧载安装。

---

## 开源协议

本项目基于 [LICENSE](./LICENSE) 开源。
