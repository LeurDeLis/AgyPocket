# AgyPocket Mobile（手机端双原生客户端总览）

> AgyPocket 移动端（当前统一版本：**`v1.2.0`**）包含两套 1:1 功能与视觉对齐的纯原生工程：**原生 Android（[`./android/`](./android/README.md)，`v1.2.0 (#120)`）** 与 **纯原生 HarmonyOS NEXT（[`./harmonyos/`](./harmonyos/README.md)，`v1.2.0 (#1020000)`）**，统一采用全新的 **WorkBuddy 陶瓷克制美学融合 UI**，与桌面端插件（[`../plugin/`](../plugin/README.md)，`v1.2.0`）通过局域网私网直连。

返回 Monorepo 总览：[根 README](../README.md) · 桌面插件与通信协议：[plugin/README.md](../plugin/README.md) / [PROTOCOL.md](../plugin/PROTOCOL.md)

---

## 界面与交互预览（2× 高分屏实拍）

> 以下均为全新 **WorkBuddy 陶瓷克制美学融合 UI**（浅色陶瓷 + 墨石深色双主题）2× Retina 高保真实拍（使用脱敏演示数据），原生 Android 与纯原生 HarmonyOS NEXT 以及桌面端本机网页预览保持 1:1 视觉与交互同步。

### 手机端五大核心视图

| 方案 A 聊天主屏 · 顶栏融合刘海 | 82% 右推式卡片侧抽屉 | 工作台优先模式 | 墨石深色 · 方案 B 双视角监控 | 伴侣设置 · 60fps 双导航预览 |
| :---: | :---: | :---: | :---: | :---: |
| <img src="../docs/screenshots/app_chat.png" width="168" alt="方案 A 聊天主屏与顶栏融合刘海" /> | <img src="../docs/screenshots/app_drawer.png" width="168" alt="82% 右推式卡片侧抽屉" /> | <img src="../docs/screenshots/app_home.png" width="168" alt="工作台优先模式首屏" /> | <img src="../docs/screenshots/app_usage.png" width="168" alt="墨石深色方案 B 双视角用量监控" /> | <img src="../docs/screenshots/app_settings_ota.png" width="168" alt="伴侣设置与 60fps 双导航预览动画" /> |

### 电脑本机快捷预览画框（`mobile-app.html` 1:1 同步）

> 在 Antigravity 桌面侧边栏点击「本机预览」，即可在电脑浏览器中以 **`412 × 780` 居中手机画框** 或 **宽屏铺满** 模式免安装实时体验全套移动端交互与明暗双主题。

<p align="center">
  <img src="../docs/screenshots/web_desktop_preview.png" width="760" alt="电脑本机浏览器居中手机画框预览" />
</p>

---

## 全新 WorkBuddy 陶瓷克制美学融合 UI 架构

> **跨端 UI 同步维护约定**：每次调整手机 APP UI 时同步更新 `plugin/src/web/mobile-app.html`，确保侧边栏「本机预览」及扫码临时网页端与原生客户端保持 1:1 视觉与交互一致。

双端共同基于浅色温润陶瓷画布与墨石深色双主题重构，去除了原版高饱和彩虹列表方块与正文遮挡问题，围绕五大核心交互支柱打造高留白、低干扰的移动端伴侣体验：

1. **双导航模式动态预览与自由切换**
   - **抽屉直达（默认）**：首页直达最近对话，点击顶栏双横线或左缘右滑即可平滑推开 **82% 宽右推式卡片侧抽屉**，秒切任意项目与会话，无需多级页面折返。
   - **工作台优先**：首页呈现桌面伴侣态势欢迎带、横向实时运行态势带与去彩虹化项目卡片，适合同时巡检多项目并行任务。
   - **60fps 交互预览卡片**：伴侣设置页置顶内置双陶瓷卡片，以 60fps 实时绘制微缩手机交互编排动画（支持暂停/恢复与立即体验），点击即刻切换全局导航模式。
2. **方案 B 双视角分段用量监控**
   - 顶部分段切换 **`配额与实时`** 与 **`历史与排行`**，兼顾实时盯盘与长期复盘：
     - **`配额与实时`**：Hero 3 池同心双环卡（外 5h 额度环 + 内周额度环，顶悬 4 样式只读 Antigravity 套餐徽章）、当前活跃会话速率/TTFT 与可折叠 4 色上下文构成条；
     - **`历史与排行`**：今天 / 7 天 / 30 天 / 全部 4 时域切换、2×2 核心 KPI 白卡、14 天柱状趋势 / 42 天翡翠绿热力图、模型与项目 Top6 消耗排行（点击项目直接联动跳转）。
   - 右上「模块」定制开关支持按需显隐监控板块，并支持后台静默轮询刷新（手动 / 15s / 30s）。
3. **近全宽悬浮陶瓷药丸底栏**
   - 左右 `16dp/16vp` 留白的宽幅全胶囊悬浮陶瓷底栏，3 等分横排图标 + 文字（对话/工作台 · 监控 · 伴侣），选中态以纯墨黑（深色反白）实心滑块承载，后台有会话执行时右上角亮起翡翠绿微点。
4. **顶栏融合态零遮挡灵动刘海**
   - 将原版压盖正文右侧的浮动条重构为聊天顶栏标题下方的紧凑态势微胶囊（`项目名 · 上下文% · tok/s ›`），实现正文阅读区 **100% 零遮挡**；点击胶囊弹出毛玻璃暗底居中按步遥测浮层（2×2 KPI + 倒序工具/推理调用步明细）。
5. **舱内左置单钮纯白悬浮输入舱**
   - 纯白微描边悬浮输入舱与底部药丸对齐，左侧内嵌发送模式胶囊（点击上弹「**接力续写 / 电脑当前 / 新建**」防误注三模式浮卡），右侧 `+` 展开仅图片（最多 6 张）相册/拍照托盘，最右墨黑向上箭头 `↑` 发送圆钮；运行中流底部呈现静音三点执行提示与队列状态。

---

## Android 原生端 vs HarmonyOS NEXT 原生端对比

| 维度 | 原生 Android（[`./android/`](./android/README.md)） | 纯原生 HarmonyOS NEXT（[`./harmonyos/`](./harmonyos/README.md)） |
| :--- | :--- | :--- |
| **当前版本** | `v1.2.0`（`versionCode = 120`） | `v1.2.0`（`versionCode = 1020000`） |
| **应用标识** | `com.example.agypocket` | `com.mfk.agypocket.hm` |
| **核心技术栈** | Kotlin 2.2 + Jetpack Compose (Material 3) + Coroutines + OkHttp + Coil | 纯原生 ArkTS / ArkUI Stage 模型（零 Flutter 依赖，零第三方运行时包） |
| **系统适配范围** | Android 8.0+（`minSdk 26` / `targetSdk 36`） | HarmonyOS NEXT（`compatibleSdkVersion 5.0.5(17)` / `targetSdkVersion 26.0.0`，支持手机/平板） |
| **构建工具与 IDE** | Android Studio / Gradle（`gradlew.bat` / `gradlew`） | 华为 DevEco Studio / Hvigor（`hvigorw`） |
| **扫码与传图机制** | CameraX + ZXing 弹层 `QrScannerDialog`；系统相册/相机 + Exif 矫正 | 系统 `@kit.ScanKit`（免相机权限声明）；`@kit.MediaLibraryKit` `PhotoViewPicker` + `@kit.CameraKit` + `@kit.ImageKit` |
| **分发与更新通道** | **三通道**：`lan`（局域网 OTA + SHA-256 + `FileProvider`）、`github`（Releases 按 ABI 匹配与 `.sha256` 校验）、`store`（自动剥离 `REQUEST_INSTALL_PACKAGES`，仅跳转商店） | **非侧载合规**：严禁 APK/HAP 侧载，通过 `@kit.AppGalleryKit` 跳转华为应用市场更新；开发期通过 DevEco Studio 签名安装 |
| **权限声明** | `INTERNET`、`ACCESS_NETWORK_STATE`、`POST_NOTIFICATIONS`、`CAMERA`、`WRITE_EXTERNAL_STORAGE`（仅 ≤ Android 9）、非 Store 渠道的 `REQUEST_INSTALL_PACKAGES` | **仅声明 `ohos.permission.INTERNET` 一项权限** |
| **录音权限** | **无（0 `RECORD_AUDIO`）** | **无（0 录音权限）** |

---

## 共同严守的精简权限与能力边界

Android 与 HarmonyOS NEXT 双端共享同一套协议与产品安全红线：

- **0 麦克风录音权限**：双端均不申请麦克风录音或前台/后台音频长时任务权限，不内置实时语音通话或按住说话功能（仅支持直接调起手机系统键盘自带听写）。
- **纯局域网私网段连接**：默认对接桌面插件 **`18766`** 端口（支持扫码自动识别顺延端口与手动输入私网地址 + 6 位 PIN），强制校验私网段，绝不经由公网服务器中转。
- **100% 开源免费与只读原则**：无账号登录注册、无会员付费体系；监控页套餐徽章仅只读呈现桌面端 Antigravity 级别；不提供后端不支持的假按钮（不支持手机端切换 AI 模型、强行中止运行中任务、删除/重命名/置顶会话，也不支持上传非图片文件）。

---

## 快速进入各平台开发文档

- **[原生 Android 开发与构建指南](./android/README.md)**：Gradle 单测、Store 合规打包与 `publish_lan_update.ps1` 免数据线局域网秒推手机。
- **[纯原生 HarmonyOS NEXT 开发与构建指南](./harmonyos/README.md)**：DevEco Studio 打开、自动/本地签名配置（`.sign/` 隔离）、`hvigorw` 命令行构建与鸿蒙非侧载合规说明。
