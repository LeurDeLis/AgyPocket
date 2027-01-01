import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { McpServer } from '@modelcontextprotocol/sdk/server/mcp.js';
import { StdioServerTransport } from '@modelcontextprotocol/sdk/server/stdio.js';
import {
  registerAppResource,
  registerAppTool,
  RESOURCE_MIME_TYPE,
} from '@modelcontextprotocol/ext-apps/server';
import { z } from 'zod';
import { AuthManager } from './server/auth.mjs';
import { ConversationStore } from './server/conversations.mjs';
import { LanBridgeServer } from './server/lan-bridge.mjs';

const PANEL_URI = 'ui://agy-pocket/panel.html';

function resolvePluginPaths() {
  // Works both in ESM dev (`src/mcp-server.mjs`) and bundled CJS (`dist/mcp-server.cjs`)
  const explicitRoot = String(process.env.AGY_POCKET_PLUGIN_ROOT || process.env.PLUGIN_ROOT || '').trim();
  const baseDir = explicitRoot && !explicitRoot.includes('${')
    ? explicitRoot
    : path.resolve(path.dirname(process.argv[1] || process.cwd()), '..');

  const explicitData = String(process.env.AGY_POCKET_PLUGIN_DATA || process.env.PLUGIN_DATA || '').trim();
  const dataDir = explicitData && !explicitData.includes('${')
    ? explicitData
    : path.join(os.homedir(), '.gemini', 'antigravity', 'plugin_data', 'agy-pocket');

  const distWebDir = path.join(baseDir, 'dist', 'web');
  const srcWebDir = path.join(baseDir, 'src', 'web');
  const webDir = fs.existsSync(distWebDir) ? distWebDir : srcWebDir;

  const panelHtmlPath =
    String(process.env.AGY_POCKET_PANEL_HTML || '').trim() ||
    path.join(baseDir, 'dist', 'panel.html');

  return { baseDir, dataDir, webDir, panelHtmlPath };
}

function readPanelHtml(panelHtmlPath) {
  if (fs.existsSync(panelHtmlPath)) {
    return fs.readFileSync(panelHtmlPath, 'utf8');
  }
  return `<!DOCTYPE html><html><body style="font-family:sans-serif;padding:16px;"><h3>AgyPocket Panel HTML 未构建</h3><p>未找到 ${panelHtmlPath}，请先运行 npm run build。</p></body></html>`;
}

async function main() {
  const { dataDir, webDir, panelHtmlPath } = resolvePluginPaths();
  const preferredPort = Number(process.env.AGY_POCKET_PORT || 18766) || 18766;

  const auth = new AuthManager(dataDir);
  const conversations = new ConversationStore({ dataDir, env: process.env });
  const bridge = new LanBridgeServer({
    dataDir,
    webDir,
    auth,
    conversations,
    preferredPort,
  });

  await bridge.start();

  const server = new McpServer(
    {
      name: 'agy-pocket-bridge',
      version: '1.2.0',
    },
    {
      capabilities: {
        resources: {},
        tools: {},
      },
    },
  );

  // 1. Register MCP App HTML Resource
  registerAppResource(
    server,
    'AgyPocket Panel',
    PANEL_URI,
    {
      description: 'AgyPocket LAN mobile bridge pairing & real-time message injection panel',
      mimeType: RESOURCE_MIME_TYPE,
      _meta: {
        ui: {
          prefersBorder: false,
        },
      },
    },
    async () => ({
      contents: [
        {
          uri: PANEL_URI,
          mimeType: RESOURCE_MIME_TYPE,
          text: readPanelHtml(panelHtmlPath),
          _meta: {
            ui: {
              prefersBorder: false,
            },
          },
        },
      ],
    }),
  );

  // 2. Entrypoint Tool: opens the Antigravity side pane (`aux_pane`) with QR pairing & live injection bridge
  registerAppTool(
    server,
    'open_panel',
    {
      title: 'AgyPocket',
      description:
        'Open the AgyPocket (掌上反重力) LAN mobile companion side pane to display the QR code, 6-digit pairing PIN, connected phones, and enable real-time mobile-to-desktop message injection.',
      inputSchema: z.object({}),
      _meta: {
        ui: {
          resourceUri: PANEL_URI,
        },
        'com.google.antigravity/ui': {
          entrypoints: [
            {
              type: 'aux_pane',
              title: 'AgyPocket',
            },
          ],
        },
      },
    },
    async () => {
      const snapshot = await bridge.getDesktopPanelSnapshot({ includeQr: true });
      const summaryLines = [
        `AgyPocket 局域网服务已运行在端口 ${snapshot.port}。`,
        `- 推荐手机访问地址: ${snapshot.baseUrl}`,
        `- 6 位配对码: ${snapshot.pairingPin}`,
        `- 已连接手机数: ${snapshot.connectedClients.length}`,
        `- 桌面侧边栏直连注入: ${snapshot.panelCanSendMessage ? '已就绪' : '打开右侧 AgyPocket 面板后自动激活'}`,
      ];
      return {
        content: [{ type: 'text', text: summaryLines.join('\n') }],
        structuredContent: snapshot,
      };
    },
  );

  // 3. Model-callable status inspection tool
  server.registerTool(
    'pocket_get_status',
    {
      title: 'Get AgyPocket Status',
      description:
        'Check AgyPocket LAN server URL, pairing PIN, connected mobile devices, and message queue counts.',
      inputSchema: z.object({}),
    },
    async () => {
      const status = bridge.getPublicStatus();
      const pin = auth.getPairingPin();
      const info = {
        ...status,
        pairingPin: pin,
      };
      return {
        content: [{ type: 'text', text: JSON.stringify(info, null, 2) }],
        structuredContent: info,
      };
    },
  );

  // ---- App-Only Tools (hidden from model, callable ONLY by the aux_pane panel) ----

  server.registerTool(
    'pocket_panel_snapshot',
    {
      title: 'Panel Snapshot',
      description: 'App-only tool returning QR SVG, pairing PIN, LAN interfaces, settings, and queue.',
      inputSchema: z.object({
        includeQr: z.boolean().optional(),
        panelId: z.string().optional(),
      }),
      _meta: {
        ui: {
          visibility: ['app'],
        },
      },
    },
    async (args = {}) => {
      const snapshot = await bridge.getDesktopPanelSnapshot({
        includeQr: args.includeQr !== false,
        panelId: args.panelId || '',
      });
      return {
        content: [{ type: 'text', text: 'ok' }],
        structuredContent: snapshot,
      };
    },
  );

  server.registerTool(
    'pocket_poll_queue',
    {
      title: 'Poll Mobile Message Queue',
      description: 'App-only long-poll tool waking up immediately when a mobile device sends a prompt.',
      inputSchema: z.object({
        panelId: z.string().optional(),
        waitMs: z.number().optional(),
        canSendMessage: z.boolean().optional(),
        hostTheme: z.string().optional(),
      }),
      _meta: {
        ui: {
          visibility: ['app'],
        },
      },
    },
    async (args = {}) => {
      const result = await bridge.waitForPanelWork({
        panelId: args.panelId || 'aux-pane',
        waitMs: args.waitMs ?? 12000,
        canSendMessage: Boolean(args.canSendMessage),
        hostTheme: args.hostTheme || '',
      });
      return {
        content: [{ type: 'text', text: 'ok' }],
        structuredContent: result,
      };
    },
  );

  server.registerTool(
    'pocket_ack_message',
    {
      title: 'Acknowledge Delivered Mobile Message',
      description: 'App-only tool confirming whether app.sendMessage() delivered a queued mobile prompt.',
      inputSchema: z.object({
        id: z.string(),
        ok: z.boolean(),
        error: z.string().optional(),
        createdConversationId: z.string().optional(),
      }),
      _meta: {
        ui: {
          visibility: ['app'],
        },
      },
    },
    async (args) => {
      const result = bridge.ackPanelMessage({
        id: args.id,
        ok: args.ok,
        error: args.error || '',
        createdConversationId: args.createdConversationId || '',
      });
      return {
        content: [{ type: 'text', text: result.ok ? 'acked' : result.error || 'failed' }],
        structuredContent: result,
      };
    },
  );

  server.registerTool(
    'pocket_update_settings',
    {
      title: 'Update Bridge Settings',
      description: 'App-only tool updating allowMobileSend, autoInjectOnPanel, waitUntilDesktopIdle, or preferred LAN IP.',
      inputSchema: z.object({
        allowMobileSend: z.boolean().optional(),
        autoInjectOnPanel: z.boolean().optional(),
        waitUntilDesktopIdle: z.boolean().optional(),
        preferredIp: z.string().optional(),
      }),
      _meta: {
        ui: {
          visibility: ['app'],
        },
      },
    },
    async (args = {}) => {
      auth.updateSettings(args);
      bridge._recomputeQueueMeta({ broadcastChanges: true });
      bridge._checkQueueIdleWake();
      bridge._wakePanelWaiters();
      const snapshot = await bridge.getDesktopPanelSnapshot({ includeQr: true });
      return {
        content: [{ type: 'text', text: 'updated' }],
        structuredContent: snapshot,
      };
    },
  );

  server.registerTool(
    'pocket_rotate_credentials',
    {
      title: 'Rotate Pairing Credentials',
      description: 'App-only tool rotating pairing token & PIN and disconnecting existing mobile sessions.',
      inputSchema: z.object({}),
      _meta: {
        ui: {
          visibility: ['app'],
        },
      },
    },
    async () => {
      bridge.rotateCredentialsAndKickClients();
      const snapshot = await bridge.getDesktopPanelSnapshot({ includeQr: true });
      return {
        content: [{ type: 'text', text: 'rotated' }],
        structuredContent: snapshot,
      };
    },
  );

  server.registerTool(
    'pocket_queue_action',
    {
      title: 'Manage Queued Message',
      description: 'App-only tool to manually approve (inject into current window or spawn relay) or cancel a queued mobile message.',
      inputSchema: z.object({
        id: z.string(),
        action: z.enum(['approve', 'approve_relay', 'cancel']),
        panelId: z.string().optional(),
        canSendMessage: z.boolean().optional(),
      }),
      _meta: {
        ui: {
          visibility: ['app'],
        },
      },
    },
    async (args) => {
      const res =
        args.action === 'cancel'
          ? bridge.cancelQueuedMessage(args.id)
          : bridge.approveQueuedMessage(args.id, {
              panelId: args.panelId || '',
              canSendMessage: args.canSendMessage !== false,
              forceRelay: args.action === 'approve_relay',
            });
      const snapshot = await bridge.getDesktopPanelSnapshot({ includeQr: false, panelId: args.panelId || '' });
      return {
        content: [{ type: 'text', text: res.ok ? 'done' : res.error || 'failed' }],
        structuredContent: { actionResult: res, snapshot },
      };
    },
  );

  server.registerTool(
    'pocket_test_enqueue',
    {
      title: 'Enqueue Local Loopback Test Message',
      description: 'App-only tool to enqueue a synthetic test prompt to verify app.sendMessage() delivery.',
      inputSchema: z.object({
        text: z.string().optional(),
      }),
      _meta: {
        ui: {
          visibility: ['app'],
        },
      },
    },
    async (args = {}) => {
      const text =
        String(args.text || '').trim() ||
        '【AgyPocket 通路测试】请用一句话回复：已收到来自 AgyPocket 桥接的测试消息。';
      const res = await bridge.enqueueMobileMessage({
        text,
        target: 'current',
        clientName: 'Desktop Self-Test',
        source: 'desktop_self_test',
      });
      return {
        content: [{ type: 'text', text: res.ok ? 'queued' : res.error || 'failed' }],
        structuredContent: res,
      };
    },
  );

  server.registerTool(
    'pocket_notify_app_update',
    {
      title: 'Broadcast Staged LAN App Update',
      description: 'App-only tool to re-broadcast the latest staged local APK/HAP update to connected mobile clients.',
      inputSchema: z.object({
        releaseId: z.string().optional(),
      }),
      _meta: {
        ui: {
          visibility: ['app'],
        },
      },
    },
    async (args = {}) => {
      const list = bridge.appUpdater.listReleases();
      const target = args.releaseId
        ? list.find((r) => r.releaseId === args.releaseId)
        : list[0];
      if (!target) {
        return {
          content: [{ type: 'text', text: 'no_staged_release' }],
          structuredContent: { ok: false, error: '当前没有已登记的局域网安装包' },
        };
      }
      bridge._broadcastAll({
        type: 'app.update.available',
        release: target,
        timestamp: new Date().toISOString(),
      });
      return {
        content: [{ type: 'text', text: 'notified' }],
        structuredContent: { ok: true, release: target, clients: bridge.clients.size },
      };
    },
  );

  const transport = new StdioServerTransport();
  await server.connect(transport);

  let shuttingDown = false;
  const shutdown = async () => {
    if (shuttingDown) return;
    shuttingDown = true;
    await bridge.close().catch(() => {});
    process.exit(0);
  };

  process.stdin.on('end', shutdown);
  process.stdin.on('close', shutdown);
  process.on('SIGINT', shutdown);
  process.on('SIGTERM', shutdown);
}

main().catch((err) => {
  console.error('[agy-pocket] fatal error:', err);
  process.exit(1);
});
