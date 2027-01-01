# AgyPocket Plugin — AI Agent 自动安装手册（INSTALL_BY_AI）

> 本文档面向任意 **Antigravity AI Agent**（及命令行用户），对应 AgyPocket 桌面端插件当前版本 **`v1.2.0`**。当用户向你发送本手册或要求「帮我安装/升级 AgyPocket 掌上反重力插件」时，请严格按以下确定性步骤执行，**不要跳过校验，也不要修改宿主配置文件**。

---

## 前置条件

- 已安装 **Node.js >= 18**（推荐 Node 20 / 22+）与 `npm`
- 已安装 `git`（若当前工作区已在本地 `AgyPocket` 仓库内，则可直接跳至步骤 2）

---

## 步骤 1：获取 `plugin/` 源码到临时工作目录

如果当前工作区**不是**本地 `AgyPocket` 仓库，请使用 Git 稀疏检出（仅拉取 `plugin/` 目录，避免下载移动端大文件）到临时目录：

### Windows（PowerShell）

```powershell
$tmpDir = Join-Path $env:TEMP ("agy-pocket-install-" + [guid]::NewGuid().ToString("N").Substring(0, 8))
git clone --depth 1 --filter=blob:none --sparse https://github.com/LeurDeLis/AgyPocket.git $tmpDir
git -C $tmpDir sparse-checkout set plugin
Set-Location (Join-Path $tmpDir 'plugin')
```

### macOS / Linux（Bash / Zsh）

```bash
TMP_DIR="$(mktemp -d "${TMPDIR:-/tmp}/agy-pocket-install-XXXXXX")"
git clone --depth 1 --filter=blob:none --sparse https://github.com/LeurDeLis/AgyPocket.git "$TMP_DIR"
git -C "$TMP_DIR" sparse-checkout set plugin
cd "$TMP_DIR/plugin"
```

> 若 Git 版本过旧不支持 `--filter=blob:none --sparse`，可退回完整浅克隆：`git clone --depth 1 https://github.com/LeurDeLis/AgyPocket.git <tmpDir>`，再进入 `<tmpDir>/plugin`。
> 若用户本地已存在 `AgyPocket` 仓库，直接进入其中的 `plugin/` 目录即可，无需重新克隆。

---

## 步骤 2：运行跨平台安装脚本

在 `plugin/` 目录下执行（可先选跑 `--dry-run` 预检）：

```bash
node scripts/install.mjs --dry-run
node scripts/install.mjs
```

也可通过 npm script 执行：

```bash
npm run install:plugin
```

`scripts/install.mjs` 会自动完成：
1. 校验 `Node.js >= 18` 与 `npm` 可用；
2. 安装依赖（优先 `npm ci`，无 `package-lock.json` 或失败时自动回退 `npm install`）；
3. 执行 `npm run build` 打包 `dist/mcp-server.cjs`、`dist/panel.html`、`dist/web/mobile-app.html`；
4. 执行 `npm run deploy` 将产物部署到跨平台统一插件目录：
   - **Windows**：`%USERPROFILE%\.gemini\config\plugins\agy-pocket`
   - **macOS / Linux**：`~/.gemini/config/plugins/agy-pocket`
5. 自动校验目标目录下全部核心产物齐全。

---

## 步骤 3：验证安装产物并清理临时目录

1. 执行只读验收命令，确认退出码为 `0`：

   ```bash
   node scripts/install.mjs --check
   ```

   核对目标插件目录 `~/.gemini/config/plugins/agy-pocket` 下以下 5 个核心文件全部存在且非空：
   - `plugin.json`（当前版本 `1.2.0`）
   - `mcp_config.json`
   - `hooks.json`
   - `dist/mcp-server.cjs`
   - `dist/panel.html`

2. 如果步骤 1 创建了临时克隆目录，安装验证通过后可安全删除该临时目录（先切出目录再删除），**不要删除用户已有仓库或 `~/.gemini/` 下的任何文件**。

---

## 步骤 4：安全边界与用户启用指引（必须遵守）

1. **严禁手动编辑 `~/.gemini/config/config.json`** 或其它 Antigravity 内部状态文件（不要尝试通过脚本强行改写配置开启插件）。
2. **严禁删除或清空 `~/.gemini/antigravity/plugin_data/agy-pocket/`**：该目录保存用户的配对密钥（`auth.json`）、运行态（`runtime.json`）、会话元数据及 LAN OTA 清单，重装/升级必须完整保留。
3. 安装校验通过后，直接在回复中向用户提供以下可点击链接引导开启：
   - 请点击打开插件管理页启用插件：**[AgyPocket](customization://agy-pocket)**
   - 若列表中未立即出现，请提示用户重启/重载一次 Antigravity 窗口；启用后直接对 Antigravity 说「**打开 AgyPocket 手机连接面板**」即可展示配对二维码与 6 位配对码。

---

## 步骤 5：常见问题排查

| 现象 | 原因与处理方式 |
| :--- | :--- |
| 报错 `Node.js >= 18 is required` | 安装或切换至 Node.js 18+（推荐使用 Node 20/22 LTS；使用 `nvm` / `fnm` / `volta` 时需确保当前 shell 已切换到高版本）。注：原生本地用量 SQLite 账本建议 Node 22.5+，低版本会自动兼容回退。 |
| `npm ci` 失败或拉包超时 | 脚本会自动回退 `npm install`。若处于受限网络环境，可在 `plugin/` 目录先执行 `npm install --registry=https://registry.npmmirror.com`，再重新运行 `node scripts/install.mjs`。 |
| 默认端口 `18766` 被占用 / Windows 端口冲突 | 桥接服务默认尝试 **`18766`**，并在监听前先在 `127.0.0.1` 做独占回环探测，避免 Windows 下 `0.0.0.0` 与本机进程撞车；若 `18766` 不可用，会自动向上顺延最多 16 个端口（`18766`–`18781`）。实际端口会写入 `~/.gemini/antigravity/plugin_data/agy-pocket/runtime.json` 并体现在侧边栏二维码中，手机重新扫码即可自动适配。 |
| 手机扫二维码后无法访问局域网地址 | 确认手机与电脑处于同一局域网/Wi-Fi；Windows 需允许 Node.js 通过「专用网络」防火墙；若本机存在 VMware / VPN / 虚拟网卡，可在 AgyPocket 侧边栏下拉菜单手动切换为真实局域网 IP。 |
| 需要升级到最新版本 | 重新执行步骤 1–3 覆盖部署即可，不会丢失 `~/.gemini/antigravity/plugin_data/agy-pocket/` 中已有的配对信息。 |
