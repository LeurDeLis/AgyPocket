# AgyPocket Android（原生 Kotlin + Jetpack Compose 客户端）

> AgyPocket 原生 Android 客户端（`com.example.agypocket`，当前版本：**`v1.2.0 (#120)`**）—— 基于 Kotlin 与 Jetpack Compose 构建，完整落地 WorkBuddy 陶瓷克制美学融合 UI，支持局域网扫码直连、实时增量对话、方案 B 双视角用量监控以及 `lan` / `github` / `store` 三通道应用更新。

返回：[手机端双端总览](../README.md) · [纯原生鸿蒙 NEXT](../harmonyos/README.md) · [桌面插件](../../plugin/README.md) · [Monorepo 根目录](../../README.md)

---

## 界面预览（WorkBuddy 终版融合 UI · Kotlin Compose 原生实现）

> 统一采用 **WorkBuddy 终版陶瓷克制美学融合设计语言**（浅色温润陶瓷 + 墨石深色双主题），由 **Kotlin 2.2 + Jetpack Compose (Material 3)** 全原生实现（下方为全端对齐的 2× 高保真脱敏界面预览）。

| 方案 A 聊天主屏 · 顶栏融合刘海 | 墨石深色 · 方案 B 双视角监控 | 伴侣设置 · 60fps 双导航预览 |
| :---: | :---: | :---: |
| <img src="../../docs/screenshots/app_chat.png" width="230" alt="原生 Android 聊天主屏与顶栏融合刘海" /> | <img src="../../docs/screenshots/app_usage.png" width="230" alt="原生 Android 墨石深色方案 B 用量监控" /> | <img src="../../docs/screenshots/app_settings_ota.png" width="230" alt="原生 Android 伴侣设置与 60fps 双导航预览" /> |

---

## 技术栈与环境要求

- **模块与包名**：`app/` 模块，`applicationId = "com.example.agypocket"`（[`app/build.gradle.kts`](./app/build.gradle.kts)，`versionName = "1.2.0"`，`versionCode = 120`）
- **系统版本**：`minSdk = 26`（Android 8.0+），`compileSdk = 36`，`targetSdk = 36`
- **核心依赖**：
  - Kotlin `2.2.10` + AGP `9.1.1` + Jetpack Compose（BOM `2026.02.01` / Material 3）
  - OkHttp `4.12.0`（REST API + WebSocket 实时通道）+ Kotlinx Coroutines `1.10.1`
  - CameraX `1.4.2` + ZXing Core `3.5.3`（内置局域网扫码弹层）
  - Coil Compose `2.7.0` + ExifInterface `1.3.7`（鉴权拉图、本地缓存与拍照方向矫正）
- **开发环境**：
  - **Android Studio**（建议使用最新版本，内置 JetBrains Runtime）
  - **JDK 17+**（Windows 如未配置全局 `JAVA_HOME`，可直接使用 Android Studio 内置 JBR：`C:\Program Files\Android\Android Studio\jbr`）
  - Android SDK 36

---

## 工程目录结构

```text
mobile/android/
├── build.gradle.kts / settings.gradle.kts       # Gradle 根配置
├── gradle/libs.versions.toml                    # 依赖版本目录
├── gradlew / gradlew.bat                        # Gradle Wrapper
└── app/
    ├── build.gradle.kts                         # 多通道构建属性（updateChannel / appBuildId 等）
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml              # 主清单与 FileProvider 配置
        │   └── java/com/example/agypocket/
        │       ├── MainActivity.kt              # 主入口、悬浮药丸底栏与 82% 右推侧抽屉宿主
        │       ├── data/
        │       │   ├── model/Models.kt          # 会话、队列、用量与更新数据模型
        │       │   ├── network/                 # AgyPocketApiClient / AgyPocketWsClient / PairingUrlParser
        │       │   ├── media/ImageHelper.kt     # 选图、拍照压缩与本地缓存管理
        │       │   ├── notifications/           # TaskNotificationHelper（任务完成系统通知）
        │       │   ├── storage/PairingStorage.kt# 配对凭证与偏好持久化
        │       │   └── update/AppUpdateManager.kt # lan / github / store 三通道更新与 SHA-256 校验
        │       └── ui/
        │           ├── theme/                   # Color.kt / Theme.kt / Type.kt（WorkBuddy 陶瓷双主题）
        │           ├── state/AgyPocketViewModel.kt # 全局响应式状态容器
        │           ├── components/              # WorkBuddyDrawer / NavModePreviewCards / MarkdownText / LatexMathRenderer / QrScannerDialog / ImageAttachmentComponents / StatusComponents
        │           └── screens/                 # PairingScreen / HomeScreen / ProjectDetailScreen / ChatScreen / UsageMonitorScreen / SettingsScreen
        ├── store_overlay/
        │   └── AndroidManifest.xml              # Store 通道构建时移除 REQUEST_INSTALL_PACKAGES
        └── test/java/com/example/agypocket/     # 协议、URL 解析、Markdown 与 UI 重构单元测试
```

---

## 本地单元测试与构建命令

在 `mobile/android` 目录下执行（Windows PowerShell 使用 `.\gradlew.bat`，macOS / Linux 使用 `./gradlew`）：

### 1. 运行单元测试并构建 Debug APK

```powershell
# 若本机未全局配置 JDK 17+，Windows PowerShell 可先临时指定 Android Studio 内置 JBR：
# $env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
# $env:PATH = "$env:JAVA_HOME\bin;$env:PATH"

.\gradlew.bat testDebugUnitTest assembleDebug
```

产物输出路径：`app/build/outputs/apk/debug/app-debug.apk`。

### 2. 多通道构建参数说明

`app/build.gradle.kts` 支持以下 Gradle 属性（`-P`）：

| Gradle 属性 | 默认值 | 说明 |
| :--- | :--- | :--- |
| `updateChannel` | `lan` | 更新通道：`lan`（局域网秒推）/ `github`（GitHub Releases）/ `store`（应用商店合规） |
| `appBuildId` | `""` | 本地迭代构建号，供局域网 OTA 在同 `versionCode` 下识别新包 |
| `githubUpdateRepo` | `LeurDeLis/AgyPocket` | `github` 通道查询 Releases 的目标仓库 |
| `storeUpdateUrl` | `""` | `store` 通道跳转的应用商店详情页链接 |

### 3. Store 合规渠道构建（自动移除 `REQUEST_INSTALL_PACKAGES`）

当传入 `-PupdateChannel=store` 时，Gradle 会在 `release` 变体中自动合入 [`app/src/store_overlay/AndroidManifest.xml`](./app/src/store_overlay/AndroidManifest.xml)，通过 `tools:node="remove"` **彻底剥离 `android.permission.REQUEST_INSTALL_PACKAGES` 敏感权限**，应用内仅保留跳转商店指引：

```powershell
.\gradlew.bat assembleRelease -PupdateChannel=store -PstoreUpdateUrl="https://your-store-link"
```

如需构建 GitHub Releases 渠道包：

```powershell
.\gradlew.bat assembleRelease -PupdateChannel=github -PgithubUpdateRepo="LeurDeLis/AgyPocket"
```

---

## 配合根目录脚本：局域网免数据线秒推手机（LAN OTA）

日常开发修改 Android 代码后，**无需插拔 USB 数据线**，借助根目录的 [`scripts/publish_lan_update.ps1`](../../scripts/publish_lan_update.ps1) 即可一键编译并秒推到同 Wi-Fi 真机。

### 前置条件
1. 电脑已启动 Antigravity 并正常运行 AgyPocket 桌面插件（已生成 `%USERPROFILE%\.gemini\antigravity\plugin_data\agy-pocket\runtime.json`）；
2. 手机已安装开发版（`lan` 通道）AgyPocket，并与电脑处于同一局域网且保持配对连接。

### 一键构建并推送

在 `mobile/android` 目录下执行：

```powershell
..\..\scripts\publish_lan_update.ps1 -Abi universal -Notes "原生 Android 局域网更新"
```

（或直接在仓库根目录运行：`.\scripts\publish_lan_update.ps1 -Abi universal -Notes "原生 Android 局域网更新"`；`-Abi` 默认即为 `universal`，可直接省略）

常用可选参数：
- `-Mode release`：改为构建 Release 包（默认 `debug`）；
- `-SkipBuild`：跳过 Gradle 编译，直接将已有 APK 重新登记推送；
- `-SkipEmulatorInstall`：跳过自动向本机运行中的 Android 模拟器 `adb install -r` 直装。

### 自动执行流程
1. 自动探测 Android Studio 内置 JBR（如存在）并切入 `mobile/android` 执行 `.\gradlew.bat assembleDebug -PupdateChannel=lan -PappBuildId=<时间戳_git短哈希>`；
2. 读取本机 `runtime.json` 中的实际桥接端口（默认 `18766`）与 `hookSecret`，向 `http://127.0.0.1:<port>/internal/app-update/publish` 登记安装包并计算 **SHA-256**；
3. 桌面插件通过 WebSocket `app.update.available` 广播给在线手机，手机端顶部立即弹出更新横幅，点击即可在局域网高速下载、校验 SHA-256 并通过 `FileProvider` 一键覆盖安装；
4. 若本机正运行兼容架构的 Android 模拟器，脚本还会自动通过 `adb install -r` 直接安装并拉起最新包。

---

## 权限清单与安全边界

`app/src/main/AndroidManifest.xml` 仅声明业务必需权限：

| 权限 | 用途说明 |
| :--- | :--- |
| `INTERNET` / `ACCESS_NETWORK_STATE` | 局域网私网段 REST API、WebSocket 实时同步与图片加载 |
| `CAMERA` | 扫码配对与聊天页拍照传图（`hardware.camera` 标记 `required="false"`） |
| `POST_NOTIFICATIONS` | 电脑端 AI 任务完成时的系统通知提醒 |
| `REQUEST_INSTALL_PACKAGES` | 仅用于 `lan` / `github` 通道覆盖安装更新包；**`store` 渠道打包自动移除** |
| `WRITE_EXTERNAL_STORAGE` (`maxSdkVersion="28"`) | 仅兼容 Android 9 及以下版本保存聊天图片到系统相册 |

- **严守红线**：**不申请 `RECORD_AUDIO`（麦克风录音）权限**，不包含实时语音通话模块，不向任何公网中转服务器上传会话数据。
