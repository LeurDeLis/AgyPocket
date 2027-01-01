# AgyPocket HarmonyOS NEXT（纯原生 ArkTS / ArkUI 客户端）

> AgyPocket 纯原生鸿蒙 NEXT 客户端（`com.mfk.agypocket.hm`，当前版本：**`v1.2.0 (#1020000)`**）—— 从零基于 ArkTS / ArkUI Stage 模型原生打造，**零 Flutter 依赖、零第三方运行时依赖**，`module.json5` 仅申请 `ohos.permission.INTERNET` 一项权限，1:1 复刻 WorkBuddy 陶瓷克制美学融合 UI。

返回：[手机端双端总览](../README.md) · [原生 Android](../android/README.md) · [桌面插件](../../plugin/README.md) · [Monorepo 根目录](../../README.md)

---

## 界面预览（WorkBuddy 终版融合 UI · 纯原生 ArkTS ArkUI 实现）

> 统一采用 **WorkBuddy 终版陶瓷克制美学融合设计语言**（浅色温润陶瓷 + 墨石深色双主题），由 **纯原生 ArkTS / ArkUI Stage 模型**（零 Flutter 依赖，原生 `Canvas` 绘制 5h/周双环与趋势热力图）1:1 原生实现（下方为全端对齐的 2× 高保真脱敏界面预览）。

| 方案 A 聊天主屏 · 顶栏融合刘海 | 82% 右推式卡片侧抽屉 | 墨石深色 · 方案 B 双视角监控 | 伴侣设置 · 60fps 双导航预览 |
| :---: | :---: | :---: | :---: |
| <img src="../../docs/screenshots/app_chat.png" width="195" alt="纯原生鸿蒙 NEXT 聊天主屏与顶栏融合刘海" /> | <img src="../../docs/screenshots/app_drawer.png" width="195" alt="纯原生鸿蒙 NEXT 82% 右推卡片侧抽屉" /> | <img src="../../docs/screenshots/app_usage.png" width="195" alt="纯原生鸿蒙 NEXT 墨石深色方案 B 用量监控" /> | <img src="../../docs/screenshots/app_settings_ota.png" width="195" alt="纯原生鸿蒙 NEXT 伴侣设置与 60fps 双导航预览" /> |

---

## 工程规格与纯原生特性

- **应用标识**：`bundleName = "com.mfk.agypocket.hm"`（[`AppScope/app.json5`](./AppScope/app.json5)，`versionName = "1.2.0"`，`versionCode = 1020000`）
- **SDK 与运行环境**：`compatibleSdkVersion = "5.0.5(17)"`，`targetSdkVersion = "26.0.0"`，`runtimeOS = "HarmonyOS"`（[`build-profile.json5`](./build-profile.json5)），Hvigor `modelVersion = "5.1.0"`
- **多端形态支持**：支持 `phone` 与 `tablet` 设备，适配 `fullscreen`、`split` 与 `floating` 窗口模式
- **零外部包依赖**：纯 ArkTS 严格类型代码，`oh-package.json5` 无第三方 `dependencies`，全面调用系统原生 HarmonyOS Kit：
  - **系统 `ScanKit` 扫码配对（`@kit.ScanKit`）**：调用 `scanBarcode.startScanForResult` 拉起系统级扫码界面（支持相机扫码及相册选图识别二维码），**无需应用额外声明相机权限**；同时支持手动输入私网地址（默认端口提示 `18766`）+ 6 位 PIN，经 `PairingUrlParser.ets` 强制校验局域网私网段。
  - **系统 `PhotoViewPicker` 选图与拍照传图**：通过 `@kit.MediaLibraryKit`（`photoAccessHelper.PhotoViewPicker`，单次最多 6 张）与 `@kit.CameraKit`（系统拍照选择器）获取图片，再由 `@kit.ImageKit` + `@kit.CoreFileKit` 自动长边 ≤ `1600px` JPEG 压缩后上传，支持查看本地图片缓存体积与一键清理。
  - **原生网络、持久化与通知**：`@kit.NetworkKit`（`http` REST 客户端与 `webSocket` 实时通道，`deviceType: "harmonyos"`，20s 心跳与指数退避重连）、`@kit.ArkData`（`preferences` 持久化配对凭证及全部偏好项）、`@kit.NotificationKit`（任务完成本地通知）、`@kit.BasicServicesKit`（系统剪贴板与设备型号）。
  - **WorkBuddy 融合 UI 1:1 对齐**：浅/深陶瓷双主题、抽屉直达（82% 宽右推式卡片侧抽屉）vs 工作台优先双导航切换 + 60fps 微缩动效预览、方案 B 双视角分段用量监控（纯 ArkUI `Canvas` 精准绘制 5h/周双环与趋势/热力图）、顶栏融合态零遮挡态势胶囊与按步遥测浮层、舱内左置单钮纯白悬浮输入舱。

---

## 工程目录结构

```text
mobile/harmonyos/
├── AppScope/
│   ├── app.json5                                # 应用包名 com.mfk.agypocket.hm 与版本信息
│   └── resources/                               # 全局图标与多语言字符串资源
├── build-profile.json5                          # 产品与 SDK 配置（默认 signingConfigs: []）
├── hvigorfile.ts / oh-package.json5             # Hvigor 与 ohpm 工程描述
├── hvigor/hvigor-config.json5                   # Hvigor modelVersion: 5.1.0
└── entry/
    └── src/main/
        ├── module.json5                         # Stage 模块清单（仅申请 ohos.permission.INTERNET）
        └── ets/
            ├── entryability/EntryAbility.ets    # UIAbility 入口与窗口适配
            ├── pages/Index.ets                  # 根壳、82% 右推卡片侧抽屉宿主与全局浮层
            ├── theme/WorkBuddyTheme.ets         # WorkBuddy 浅色陶瓷 / 墨石深色设计 Token
            ├── model/Models.ets                 # 严格 ArkTS 数据模型与安全 JSON 解析器
            ├── state/AppStore.ets               # 单例状态容器与快照更新广播
            ├── service/
            │   ├── ApiClient.ets                # REST API 封装与鉴权图片缓存
            │   ├── WsClient.ets                 # WebSocket 鉴权、订阅、心跳与重连
            │   ├── PairingUrlParser.ets         # 局域网私网段校验与二维码解析（默认 18766）
            │   ├── StorageService.ets           # @kit.ArkData preferences 本地持久化
            │   └── HarmonyNativeService.ets     # ScanKit / PhotoViewPicker / CameraKit / ImageKit / AppGalleryKit
            ├── components/                      # WorkBuddy 悬浮药丸底栏、通用控件、Markdown 渲染与双导航动效预览
            └── views/
                ├── PairingView.ets              # 局域网扫码与 6 位 PIN 配对页
                ├── ChatView.ets                 # 聊天主屏、顶栏态势胶囊与纯白悬浮输入舱
                ├── HomeWorkspaceView.ets        # 工作台优先首页与桌面实时运行态势带
                ├── ProjectDetailView.ets        # 项目详情页（会话列表 + 只读送达队列）
                ├── UsageMonitorView.ets         # 方案 B 双视角分段用量监控（配额与实时 / 历史与排行）
                ├── SettingsView.ets             # 伴侣名片、双导航预览切换与合规版本更新卡
                └── WorkBuddyDrawerView.ets      # 82% 宽右推式卡片侧抽屉内容
```

---

## 使用华为 DevEco Studio 打开与签名运行

### 1. 环境准备
- 安装华为 **DevEco Studio**（配套 HarmonyOS SDK `5.0.5(17)` 及以上版本）。
- **重要**：在 DevEco Studio 中点击 **`File -> Open`** 时，请直接选择 **`mobile/harmonyos`** 目录（不要打开外层 Monorepo 根目录）。

### 2. 配置自动签名 / 本地签名
仓库中的 `build-profile.json5` 默认保持 `signingConfigs: []` 洁净状态，真机或签名运行前需在本机配置签名：

1. 打开菜单 **`File -> Project Structure -> Project -> Signing Configs`**；
2. **真机调试（推荐自动签名）**：勾选 **`Automatically generate signature`**，登录华为开发者账号并连接已开启开发者模式的鸿蒙真机，IDE 将自动生成调试证书与 Profile；
3. **手动本地签名**：如使用已有 `.p12` / `.cer` / `.p7b` 签名材料，建议统一放置于 `mobile/harmonyos/.sign/` 目录中并在 Signing Configs 指向该目录；
4. **密钥安全提示**：仓库根目录 `.gitignore` 已明确排除 **`.sign/`**（含 `mobile/harmonyos/.sign/`）以及所有 `*.p12`、`*.cer`、`*.p7b` 证书与私钥文件，**切勿将任何签名凭证提交至 Git 仓库**；
5. 点击顶部工具栏 **Run (`entry`)** 即可自动构建、签名并部署到鸿蒙真机或 DevEco 模拟器。

---

## 命令行构建说明（`hvigorw`）

脱离 IDE 直接在命令行构建时，只需配置纯鸿蒙 DevEco Studio 工具链环境变量（`TOOL_HOME`、`DEVECO_SDK_HOME` 与 `hvigorw` / `ohpm` / `node` 路径），然后进入 `mobile/harmonyos` 目录执行：

```powershell
# Windows PowerShell 示例（请将路径替换为本机 DevEco Studio 安装目录）
$DevEcoRoot = "<DevEco Studio 安装路径>"
$env:TOOL_HOME = $DevEcoRoot
$env:DEVECO_SDK_HOME = "$DevEcoRoot\sdk"
$env:PATH = "$DevEcoRoot\tools\hvigor\bin;$DevEcoRoot\tools\ohpm\bin;$DevEcoRoot\tools\node;$env:PATH"

hvigorw assembleHap --mode module -p product=default -p buildMode=debug --no-daemon
```

- **未签名调试包输出**：`entry/build/default/outputs/default/entry-default-unsigned.hap`
- **已配置签名后的输出**：`entry/build/default/outputs/default/entry-default-signed.hap`
- 如需构建 Release 包，可将 `-p buildMode=debug` 替换为 `-p buildMode=release`（需提前在 DevEco Studio 配置发布签名）。

---

## 极简权限与鸿蒙 NEXT 非侧载合规说明

### 1. 仅 1 项系统权限
核对 [`entry/src/main/module.json5`](./entry/src/main/module.json5)，应用 `requestPermissions` 仅包含：

```json
"requestPermissions": [
  {
    "name": "ohos.permission.INTERNET"
  }
]
```

- **0 麦克风录音权限**：无录音、无后台音频长时任务、无实时语音通话功能（输入框仅支持调用系统输入法听写）。
- **免额外相机/图库权限**：扫码由系统 `ScanKit` 托管，选图与拍照由系统安全 Picker（`PhotoViewPicker` / `cameraPicker`）按单次授权返回结果。

### 2. 非侧载应用更新合规
- HarmonyOS NEXT 系统严格禁止普通应用自行下载并侧载安装未签名或第三方 `.hap` 安装包。
- 本客户端**不提供**局域网 LAN OTA 或 GitHub 直接下载安装，也不声明任何应用安装权限；设置页的「应用版本与更新」通过系统 **`@kit.AppGalleryKit`**（`updateManager`）合规对接**华为应用市场（AppGallery）**检查更新。
- 开发调试期的版本迭代请统一通过 **华为 DevEco Studio** 签名安装到真机或模拟器。
