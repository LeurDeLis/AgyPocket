import assert from 'node:assert/strict';
import { spawn } from 'node:child_process';
import fs from 'node:fs';
import net from 'node:net';
import os from 'node:os';
import path from 'node:path';
import test from 'node:test';
import WebSocket from 'ws';
import { AuthManager } from '../src/server/auth.mjs';
import { ConversationStore } from '../src/server/conversations.mjs';
import { LanBridgeServer } from '../src/server/lan-bridge.mjs';
import { UsageBridgeService } from '../src/server/usage-bridge.mjs';
import { cleanUserContent, normalizeTranscriptRecord } from '../src/server/transcript.mjs';

function makeTempEnv() {
  const root = fs.mkdtempSync(path.join(os.tmpdir(), 'agypocket-test-'));
  const dataDir = path.join(root, 'plugin_data');
  const appDataDir = path.join(root, 'app_data');
  const convId = '11111111-2222-3333-4444-555555555555';
  const logsDir = path.join(appDataDir, 'brain', convId, '.system_generated', 'logs');
  fs.mkdirSync(logsDir, { recursive: true });
  const transcriptPath = path.join(logsDir, 'transcript.jsonl');

  const initialLines = [
    JSON.stringify({
      step_index: 0,
      source: 'USER_EXPLICIT',
      type: 'USER_INPUT',
      status: 'DONE',
      created_at: '2026-12-26T13:00:00Z',
      content: '<USER_REQUEST>\n你好，帮我看看项目结构\n</USER_REQUEST>\n<ADDITIONAL_METADATA>ignored</ADDITIONAL_METADATA>',
    }),
    JSON.stringify({
      step_index: 1,
      source: 'MODEL',
      type: 'PLANNER_RESPONSE',
      status: 'DONE',
      created_at: '2026-12-26T13:00:02Z',
      model: 'gemini-4-neon',
      thinking: 'Inspecting project files',
      content: '好的，我先检查一下当前目录结构。',
      tool_calls: [{ name: 'run_command', args: { CommandLine: '"dir"' } }],
    }),
  ];
  fs.writeFileSync(transcriptPath, `${initialLines.join('\n')}\n`, 'utf8');

  return { root, dataDir, appDataDir, convId, transcriptPath };
}

test('transcript cleaning extracts <USER_REQUEST> and normalizes model responses', () => {
  assert.equal(
    cleanUserContent('<USER_REQUEST>\n测试语音输入\n</USER_REQUEST>\n<ADDITIONAL_METADATA>x</ADDITIONAL_METADATA>'),
    '测试语音输入',
  );
  const rec = normalizeTranscriptRecord({
    step_index: 5,
    source: 'MODEL',
    type: 'PLANNER_RESPONSE',
    content: '收到！',
    thinking: 'reasoning',
    tool_calls: [{ name: 'read_file', args: { Path: '"a.txt"' } }],
  });
  assert.equal(rec.role, 'assistant');
  assert.equal(rec.text, '收到！');
  assert.equal(rec.toolCalls.length, 1);
  assert.equal(rec.toolCalls[0].name, 'read_file');
});

test('full LAN bridge workflow: PIN pairing, live transcript tail, desktop panel long-poll, and hook', async () => {
  const tmp = makeTempEnv();
  const webDir = path.resolve('src/web');
  const auth = new AuthManager(tmp.dataDir);
  const conversations = new ConversationStore({
    dataDir: tmp.dataDir,
    appDataDir: tmp.appDataDir,
    env: {},
  });
  const bridge = new LanBridgeServer({
    dataDir: tmp.dataDir,
    webDir,
    auth,
    conversations,
    preferredPort: 28765,
  });

  await bridge.start();
  const baseUrl = `http://127.0.0.1:${bridge.port}`;

  try {
    // 1. Health & PIN pairing
    const health = await (await fetch(`${baseUrl}/api/health`)).json();
    assert.equal(health.ok, true);

    const badPair = await fetch(`${baseUrl}/api/pair`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ pin: '000000' }),
    });
    assert.equal(badPair.status, 401);

    const goodPair = await (
      await fetch(`${baseUrl}/api/pair`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ pin: auth.getPairingPin() }),
      })
    ).json();
    assert.equal(goodPair.ok, true);
    const token = goodPair.token;
    assert.ok(token.length >= 16);

    // 2. Conversations list & transcript read
    const convResp = await (
      await fetch(`${baseUrl}/api/conversations`, {
        headers: { Authorization: `Bearer ${token}` },
      })
    ).json();
    assert.equal(convResp.ok, true);
    assert.equal(convResp.conversations.length, 1);
    assert.equal(convResp.conversations[0].id, tmp.convId);

    const msgResp = await (
      await fetch(`${baseUrl}/api/conversations/${tmp.convId}/messages`, {
        headers: { Authorization: `Bearer ${token}` },
      })
    ).json();
    assert.equal(msgResp.ok, true);
    assert.equal(msgResp.messages.length, 2);
    assert.equal(msgResp.messages[0].text, '你好，帮我看看项目结构');

    // 3. Connect WebSocket & authenticate
    const ws = new WebSocket(`ws://127.0.0.1:${bridge.port}/ws`);
    const wsEvents = [];
    const waitEvent = (predicate, timeoutMs = 4000) =>
      new Promise((resolve, reject) => {
        const hit = wsEvents.find(predicate);
        if (hit) return resolve(hit);
        const timer = setTimeout(() => reject(new Error('Timeout waiting WS event')), timeoutMs);
        const listener = (raw) => {
          const parsed = JSON.parse(raw.toString('utf8'));
          if (predicate(parsed)) {
            clearTimeout(timer);
            ws.off('message', listener);
            resolve(parsed);
          }
        };
        ws.on('message', listener);
      });

    ws.on('message', (raw) => {
      try {
        wsEvents.push(JSON.parse(raw.toString('utf8')));
      } catch {
        // ignore
      }
    });

    await new Promise((resolve) => ws.once('open', resolve));
    ws.send(JSON.stringify({ type: 'auth', token, clientName: 'Test Phone' }));
    const authOk = await waitEvent((e) => e.type === 'auth.ok');
    assert.ok(authOk.clientId);

    // 4. Subscribe to live transcript updates and append a new record
    ws.send(JSON.stringify({ type: 'subscribe', conversationId: tmp.convId }));
    await waitEvent((e) => e.type === 'subscribed');

    const appendPromise = waitEvent((e) => e.type === 'transcript.append');
    fs.appendFileSync(
      tmp.transcriptPath,
      `${JSON.stringify({
        step_index: 2,
        source: 'MODEL',
        type: 'PLANNER_RESPONSE',
        content: '这是实时追加的电脑端回复！',
        created_at: '2026-12-26T13:01:00Z',
      })}\n`,
      'utf8',
    );
    const appended = await appendPromise;
    assert.equal(appended.items[0].text, '这是实时追加的电脑端回复！');

    // 5. Desktop panel long-poll wakes up immediately on mobile message send & ACKs back to phone
    const panelPollPromise = bridge.waitForPanelWork({
      panelId: 'test-pane',
      waitMs: 5000,
      canSendMessage: true,
    });

    const deliveryPromise = waitEvent((e) => e.type === 'message.delivery' && e.item?.status === 'delivered');

    const sendResp = await (
      await fetch(`${baseUrl}/api/messages/send`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${token}`,
        },
        body: JSON.stringify({
          text: '用手机输入法语音转文字发的测试问题',
          target: 'current',
        }),
      })
    ).json();
    assert.equal(sendResp.ok, true);

    const pollRes = await panelPollPromise;
    assert.equal(pollRes.toDeliver.length, 1);
    assert.equal(pollRes.toDeliver[0].text, '用手机输入法语音转文字发的测试问题');

    bridge.ackPanelMessage({ id: pollRes.toDeliver[0].id, ok: true });
    const deliveryEvt = await deliveryPromise;
    assert.equal(deliveryEvt.item.status, 'delivered');

    // 6. Hook endpoint updates workspace/project metadata & broadcasts status
    const hookStatusPromise = waitEvent((e) => e.type === 'conversation.status' && e.projectName === 'agy-pocket');
    const hookResp = await fetch(`${baseUrl}/internal/hook`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'x-agypocket-hook-secret': auth.getHookSecret(),
      },
      body: JSON.stringify({
        conversationId: tmp.convId,
        workspacePaths: ['f:\\10_AI_App\\agy-pocket'],
        transcriptPath: tmp.transcriptPath,
        hookEventName: 'PreInvocation',
      }),
    });
    assert.equal(hookResp.status, 200);
    const hookEvt = await hookStatusPromise;
    assert.equal(hookEvt.runState, 'RUN_STATE_RUNNING');

    // 7. Stop hook broadcasts `task.completed` notification event with cleaned assistant preview
    const taskCompletedPromise = waitEvent((e) => e.type === 'task.completed' && e.conversationId === tmp.convId);
    const stopResp = await fetch(`${baseUrl}/internal/hook`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'x-agypocket-hook-secret': auth.getHookSecret(),
      },
      body: JSON.stringify({
        conversationId: tmp.convId,
        hookEventName: 'Stop',
        fullyIdle: true,
        terminationReason: 'NO_TOOL_CALL',
      }),
    });
    assert.equal(stopResp.status, 200);
    const taskDoneEvt = await taskCompletedPromise;
    assert.equal(taskDoneEvt.conversationId, tmp.convId);
    assert.ok(taskDoneEvt.preview.includes('这是实时追加的电脑端回复'));

    ws.close();
  } finally {
    await bridge.close();
    fs.rmSync(tmp.root, { recursive: true, force: true });
  }
});

test('bundled MCP stdio server initializes, exposes open_panel aux_pane tool and ui:// panel resource', async () => {
  const bundlePath = path.resolve('dist/mcp-server.cjs');
  if (!fs.existsSync(bundlePath)) {
    assert.fail('dist/mcp-server.cjs not found — run npm run build first');
  }
  const tmpData = fs.mkdtempSync(path.join(os.tmpdir(), 'agypocket-mcp-'));
  const child = spawn(process.execPath, [bundlePath], {
    env: {
      ...process.env,
      AGY_POCKET_PLUGIN_DATA: tmpData,
      AGY_POCKET_PLUGIN_ROOT: path.resolve('.'),
      AGY_POCKET_PORT: '29765',
    },
    stdio: ['pipe', 'pipe', 'pipe'],
  });

  const responses = new Map();
  let buf = '';
  child.stdout.on('data', (chunk) => {
    buf += chunk.toString('utf8');
    const lines = buf.split('\n');
    buf = lines.pop() || '';
    for (const line of lines) {
      if (!line.trim()) continue;
      const msg = JSON.parse(line);
      if (msg.id !== undefined) {
        const resolver = responses.get(msg.id);
        if (resolver) {
          responses.delete(msg.id);
          resolver(msg);
        }
      }
    }
  });

  const rpc = (id, method, params = {}) =>
    new Promise((resolve, reject) => {
      const timer = setTimeout(() => reject(new Error(`RPC timeout: ${method}`)), 5000);
      responses.set(id, (msg) => {
        clearTimeout(timer);
        resolve(msg);
      });
      child.stdin.write(`${JSON.stringify({ jsonrpc: '2.0', id, method, params })}\n`);
    });

  try {
    const initRes = await rpc(1, 'initialize', {
      protocolVersion: '2025-03-26',
      capabilities: {},
      clientInfo: { name: 'test-host', version: '1.0.0' },
    });
    assert.ok(initRes.result?.serverInfo?.name === 'agy-pocket-bridge');
    child.stdin.write(`${JSON.stringify({ jsonrpc: '2.0', method: 'notifications/initialized' })}\n`);

    const toolsRes = await rpc(2, 'tools/list');
    const openPanel = toolsRes.result.tools.find((t) => t.name === 'open_panel');
    assert.ok(openPanel, 'open_panel tool should exist');
    assert.equal(openPanel._meta?.ui?.resourceUri, 'ui://agy-pocket/panel.html');
    assert.equal(openPanel._meta?.['com.google.antigravity/ui']?.entrypoints?.[0]?.type, 'aux_pane');

    const resRead = await rpc(3, 'resources/read', { uri: 'ui://agy-pocket/panel.html' });
    assert.equal(resRead.result.contents[0].mimeType, 'text/html;profile=mcp-app');
    assert.ok(resRead.result.contents[0].text.includes('AgyPocket'));
    assert.ok(resRead.result.contents[0].text.includes('掌上反重力'));

    const callRes = await rpc(4, 'tools/call', { name: 'open_panel', arguments: {} });
    assert.ok(callRes.result.structuredContent.qrSvg.includes('<svg'));
    assert.match(callRes.result.structuredContent.pairingPin, /^\d{6}$/);
  } finally {
    child.stdin.end();
    await new Promise((r) => child.once('exit', r));
    fs.rmSync(tmpData, { recursive: true, force: true });
  }
});

test('bidirectional image upload/download, transcript image extraction, and smart continuation relay', async () => {
  const tmp = makeTempEnv();
  const webDir = path.resolve('src/web');
  const auth = new AuthManager(tmp.dataDir);
  const conversations = new ConversationStore({
    dataDir: tmp.dataDir,
    appDataDir: tmp.appDataDir,
    env: {},
  });
  const bridge = new LanBridgeServer({
    dataDir: tmp.dataDir,
    webDir,
    auth,
    conversations,
    preferredPort: 28865,
  });

  // Create real tiny 1x1 PNG files in the conversation brain directory
  const tinyPng = Buffer.from(
    'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+a8b8AAAAASUVORK5CYII=',
    'base64',
  );
  const userImgDir = path.join(tmp.appDataDir, 'brain', tmp.convId, '.user_uploaded');
  fs.mkdirSync(userImgDir, { recursive: true });
  const pcUserImg = path.join(userImgDir, 'pc_capture.png');
  const aiGenImg = path.join(tmp.appDataDir, 'brain', tmp.convId, 'generated_chart.png');
  fs.writeFileSync(pcUserImg, tinyPng);
  fs.writeFileSync(aiGenImg, tinyPng);

  // Append PC user image upload (both with text and image-only via rec.media) + AI image read/markdown reply + noisy tool log
  const pcOnlyImg = path.join(userImgDir, 'pc_only_screenshot.png');
  fs.writeFileSync(pcOnlyImg, tinyPng);
  const extraLines = [
    JSON.stringify({
      step_index: 3,
      source: 'USER_EXPLICIT',
      type: 'USER_INPUT',
      status: 'DONE',
      created_at: '2026-12-26T13:02:00Z',
      content: `<USER_REQUEST>\n帮我看看这张电脑截图\n</USER_REQUEST>\n<ADDITIONAL_METADATA>\nThe current local time is: 2026-12-26.\n\nThe user has uploaded 1 image(s):\n- ${pcUserImg.replace(/\\/g, '/')}\n</ADDITIONAL_METADATA>`,
    }),
    JSON.stringify({
      step_index: 4,
      source: 'MODEL',
      type: 'PLANNER_RESPONSE',
      status: 'DONE',
      created_at: '2026-12-26T13:02:05Z',
      content: `这是我为你生成的效果图：\n![chart](${aiGenImg.replace(/\\/g, '/')})`,
      tool_calls: [{ name: 'read_file', args: { Path: `"${pcUserImg.replace(/\\/g, '/')}"` } }],
    }),
    JSON.stringify({
      step_index: 5,
      source: 'USER_EXPLICIT',
      type: 'USER_INPUT',
      status: 'DONE',
      created_at: '2026-12-26T13:02:10Z',
      content: '<USER_REQUEST>\n\n</USER_REQUEST>\n<ADDITIONAL_METADATA>truncated</ADDITIONAL_METADATA>',
      media: [{ mime_type: 'image/png', uri: pcOnlyImg.replace(/\\/g, '/') }],
    }),
    JSON.stringify({
      step_index: 6,
      source: 'MODEL',
      type: 'GENERIC',
      status: 'DONE',
      created_at: '2026-12-26T13:02:11Z',
      content: `Command output mentioned user upload: ${pcOnlyImg.replace(/\\/g, '/')}`,
    }),
  ];
  fs.appendFileSync(tmp.transcriptPath, `${extraLines.join('\n')}\n`, 'utf8');

  await bridge.start();
  const baseUrl = `http://127.0.0.1:${bridge.port}`;
  const token = auth.getAccessToken();
  const authHeaders = { Authorization: `Bearer ${token}` };

  try {
    // 1. Transcript API extracts both PC user-uploaded image (content & rec.media) and AI read/markdown images
    const msgResp = await (
      await fetch(`${baseUrl}/api/conversations/${tmp.convId}/messages`, { headers: authHeaders })
    ).json();
    assert.equal(msgResp.ok, true);
    const pcUserMsg = msgResp.messages.find((m) => m.stepIndex === 3);
    assert.equal(pcUserMsg.text, '帮我看看这张电脑截图');
    assert.equal(pcUserMsg.attachments.length, 1);
    assert.equal(pcUserMsg.attachments[0].source, 'user_upload');

    const aiMsg = msgResp.messages.find((m) => m.stepIndex === 4);
    // User-uploaded image read via read_file should NOT be duplicated as an AI attachment; only genuine aiGenImg remains
    assert.equal(aiMsg.attachments.length, 1);
    assert.equal(aiMsg.attachments[0].filename, 'generated_chart.png');

    const pcImgOnlyMsg = msgResp.messages.find((m) => m.stepIndex === 5);
    assert.ok(pcImgOnlyMsg, 'image-only PC message from rec.media should not be dropped');
    assert.equal(pcImgOnlyMsg.role, 'user');
    assert.equal(pcImgOnlyMsg.text, '');
    assert.equal(pcImgOnlyMsg.attachments.length, 1);
    assert.equal(pcImgOnlyMsg.attachments[0].filename, 'pc_only_screenshot.png');

    const phantomToolMsg = msgResp.messages.find((m) => m.stepIndex === 6);
    assert.equal(phantomToolMsg, undefined, 'MODEL/GENERIC mentioning .user_uploaded should not emit phantom AI image');

    // 2. Download registered image via /api/media/:id & reject unknown ID
    const dlResp = await fetch(`${baseUrl}${pcUserMsg.attachments[0].url}`, { headers: authHeaders });
    assert.equal(dlResp.status, 200);
    assert.equal(dlResp.headers.get('content-type'), 'image/png');
    const dlBuf = Buffer.from(await dlResp.arrayBuffer());
    assert.equal(dlBuf.length, tinyPng.length);

    const badMedia = await fetch(`${baseUrl}/api/media/..%2Fsecret.png`, { headers: authHeaders });
    assert.equal(badMedia.status, 404);

    // 3. Mobile binary image upload -> send message with mediaIds -> inspect injected prompt
    const upResp = await (
      await fetch(`${baseUrl}/api/media/upload`, {
        method: 'POST',
        headers: {
          ...authHeaders,
          'Content-Type': 'image/png',
          'X-File-Name': 'phone_photo.png',
        },
        body: tinyPng,
      })
    ).json();
    assert.equal(upResp.ok, true);
    assert.ok(upResp.media.id.startsWith('med_u_'));

    const sendWithImg = await (
      await fetch(`${baseUrl}/api/messages/send`, {
        method: 'POST',
        headers: { ...authHeaders, 'Content-Type': 'application/json' },
        body: JSON.stringify({
          text: '请帮我分析这张刚拍的照片',
          mediaIds: [upResp.media.id],
          target: 'current',
          conversationId: tmp.convId,
        }),
      })
    ).json();
    assert.equal(sendWithImg.ok, true);
    assert.equal(sendWithImg.item.attachments.length, 1);
    assert.ok(sendWithImg.item.text.includes('read_file'));
    assert.equal(cleanUserContent(`<USER_REQUEST>\n${sendWithImg.item.text}\n</USER_REQUEST>`), '请帮我分析这张刚拍的照片');

    // 4. Smart continuation stays strictly bound to target conversation (NEVER auto-spawns new or mis-injects into another PC window)
    conversations.setActiveConversation('aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee');
    const boundRes = await (
      await fetch(`${baseUrl}/api/messages/send`, {
        method: 'POST',
        headers: { ...authHeaders, 'Content-Type': 'application/json' },
        body: JSON.stringify({
          text: '接着刚才的问题，把按钮也改一下',
          target: 'continue',
          conversationId: tmp.convId,
        }),
      })
    ).json();
    assert.equal(boundRes.ok, true);
    assert.equal(boundRes.item.continuationMode, 'direct');
    assert.equal(boundRes.item.target, 'current');
    assert.equal(boundRes.item.conversationId, tmp.convId);
    assert.equal(boundRes.item.waitReason, 'target_panel_offline');
    assert.equal(boundRes.item.text, '接着刚才的问题，把按钮也改一下');
    // Optional relay payload is pre-built in case user explicitly chooses "新开续接"
    assert.ok(boundRes.item.relayText.includes(`conversation://${tmp.convId}`));
    assert.ok(boundRes.item.relayText.includes('接着刚才的问题，把按钮也改一下'));

    // 5. Smart continuation direct when target conversation IS active on desktop
    conversations.setActiveConversation(tmp.convId);
    const directRes = await (
      await fetch(`${baseUrl}/api/messages/send`, {
        method: 'POST',
        headers: { ...authHeaders, 'Content-Type': 'application/json' },
        body: JSON.stringify({
          text: '直接续发当前活跃对话',
          target: 'continue',
          conversationId: tmp.convId,
        }),
      })
    ).json();
    assert.equal(directRes.ok, true);
    assert.equal(directRes.item.continuationMode, 'direct');
    assert.equal(directRes.item.target, 'current');
  } finally {
    await bridge.close();
    fs.rmSync(tmp.root, { recursive: true, force: true });
  }
});

test('usage bridge fallback and live usage-monitor fixture integration', async () => {
  const tmp = makeTempEnv();
  const webDir = path.resolve('src/web');
  const auth = new AuthManager(tmp.dataDir);
  const conversations = new ConversationStore({
    dataDir: tmp.dataDir,
    appDataDir: tmp.appDataDir,
    env: {},
  });

  // 1. Verify graceful fallback when usage-monitor is disabled/missing
  const fallbackBridge = new UsageBridgeService({
    usageMonitorDir: 'disabled',
    snapshotDirs: [],
    getFallbackStats: () => ({ panelConnected: false }),
  });
  const fallbackRes = await fallbackBridge.getOverview({ range: '7d' });
  assert.equal(fallbackRes.ok, true);
  assert.equal(fallbackRes.installed, false);
  assert.equal(fallbackRes.source, 'fallback');

  // 2. Create a local usage-monitor fixture script + live snapshot
  const mockMonitorDir = path.join(tmp.root, 'mock-usage-monitor');
  const mockSnapDir = path.join(tmp.root, 'mock-usage-data');
  fs.mkdirSync(mockMonitorDir, { recursive: true });
  fs.mkdirSync(mockSnapDir, { recursive: true });

  const secondConvId = '22222222-3333-4444-5555-666666666666';
  const mockCliPath = path.join(mockMonitorDir, 'cli-usage.mjs');
  fs.writeFileSync(
    mockCliPath,
    `const args = process.argv.slice(2);
    const sessFlagIdx = args.indexOf('--session');
    const reqSess = sessFlagIdx >= 0 ? args[sessFlagIdx + 1] : '';
    const sess1 = {
      cascadeId: '${tmp.convId}',
      title: 'Fixture Session',
      workspaceName: 'AgyPocket',
      model: 'neon-4-xhigh',
      stepCount: 12,
      subagentCount: 1,
      inputTokens: 40000,
      cacheReadTokens: 160000,
      outputTokens: 15000,
      thinkingTokens: 5000,
      responseTokens: 10000,
      totalTokens: 215000,
      cacheHitPct: 80.0,
      latestTps: 62.4,
      avgTps: 58.1,
      latestTtftSec: 1.45,
      avgTtftSec: 1.62,
      costUsd: 0.42,
      savedCostUsd: 1.15,
      usedPct: 38.5,
      contextTokens: 77000,
      limitTokens: 200000,
      recentSteps: [{ index: 12, model: 'neon-4-xhigh', tps: 62.4, ttftSec: 1.45, cacheHitPct: 88.2, costUsd: 0.04 }]
    };
    const sess2 = {
      cascadeId: '${secondConvId}',
      title: 'LED Circuit Design',
      workspaceName: 'OLED_PRO',
      model: 'neon-4-high',
      stepCount: 7,
      subagentCount: 0,
      inputTokens: 20000,
      cacheReadTokens: 30000,
      outputTokens: 4000,
      thinkingTokens: 1500,
      responseTokens: 2500,
      totalTokens: 54000,
      cacheHitPct: 60.0,
      latestTps: 98.9,
      avgTps: 91.2,
      latestTtftSec: 4.7,
      avgTtftSec: 4.1,
      costUsd: 0.18,
      savedCostUsd: 0.35,
      usedPct: 7.4,
      contextTokens: 37900,
      limitTokens: 512000,
      recentSteps: [{ index: 7, model: 'neon-4-high', tps: 98.9, ttftSec: 4.7, cacheHitPct: 93.0, costUsd: 0.03 }]
    };
    const payload = {
      range: '7d',
      hasData: true,
      session: reqSess === '${secondConvId}' ? sess2 : sess1,
      windows: {
        today: { calls: 12, sessions: 1, totalTokens: 215000, cacheHitPct: 80.0, costUsd: 0.42, savedCostUsd: 1.15 },
        '7d': { calls: 85, sessions: 5, totalTokens: 1850000, cacheHitPct: 84.5, costUsd: 3.92, savedCostUsd: 9.8 }
      },
      daily14: [
        { date: '2026-12-26', calls: 30, totalTokens: 650000, costUsd: 1.2 },
        { date: '2026-12-27', calls: 12, totalTokens: 215000, costUsd: 0.42 }
      ],
      models: [{ label: 'Gemini Neon', shortName: 'neon-4-xhigh', calls: 80, totalTokens: 1700000, costUsd: 3.6, tokenSharePct: 91.9 }],
      workspaces: [{ workspaceName: 'AgyPocket', workspacePath: 'f:/11_AndroidStudioProject/AgyPocket', calls: 50, totalTokens: 1200000, costUsd: 2.5 }],
      quotas: { updatedAtMs: Date.now(), isStale: false, pools: [{ poolKey: 'Gemini', family: 'Gemini', remaining5hPct: 88, remainingWeeklyPct: 72 }] }
    };
    process.stdout.write(JSON.stringify(payload));
    `,
    'utf8',
  );

  fs.writeFileSync(
    path.join(mockSnapDir, 'cli-status-snapshot.json'),
    JSON.stringify({
      updatedAtMs: Date.now(),
      runningCount: 1,
      runningSubCount: 0,
      hasWaiting: false,
      activeConversation: {
        cascadeId: tmp.convId,
        isRunning: true,
        stepCount: 12,
        usedPct: 38.5,
        latestTokPerSec: 66.8,
        latestTtftSec: 1.22,
      },
      quotas: {
        meta: { fetchedAtMs: Date.now(), isStale: false },
        pools: [
          {
            poolKey: 'Gemini',
            poolName: 'Gemini 模型池',
            family: 'Gemini',
            remainingPct: 88,
            weeklyRemainingPct: 72,
            resetTime: '2026-12-27T08:00:00Z',
          },
        ],
      },
    }),
    'utf8',
  );

  const usageBridge = new UsageBridgeService({
    usageMonitorDir: mockMonitorDir,
    snapshotDirs: [mockSnapDir],
    getRunningConversations: () => [
      { id: tmp.convId, title: 'Fixture Session', projectId: 'p1', projectName: '反重力伴侣', runState: 'RUN_STATE_RUNNING', updatedMs: Date.now() },
      { id: secondConvId, title: 'LED Circuit Design', projectId: 'p2', projectName: 'OLED_PRO', runState: 'RUN_STATE_RUNNING', updatedMs: Date.now() - 1000 },
    ],
  });

  const bridge = new LanBridgeServer({
    dataDir: tmp.dataDir,
    webDir,
    auth,
    conversations,
    usageBridge,
    preferredPort: 28799,
  });

  await bridge.start();
  const baseUrl = `http://127.0.0.1:${bridge.port}`;
  const authHeaders = { Authorization: `Bearer ${auth.getAccessToken()}` };

  try {
    // Usage overview & quota endpoints
    const overview = await (await fetch(`${baseUrl}/api/usage/overview?range=7d`, { headers: authHeaders })).json();
    assert.equal(overview.ok, true);
    assert.equal(overview.installed, true);
    assert.equal(overview.session.usedPct, 38.5);
    assert.equal(overview.runningCount, 2);
    assert.equal(overview.activeSessions.length, 2);
    assert.equal(overview.activeSessions[0].cascadeId, tmp.convId);
    assert.equal(overview.activeSessions[1].cascadeId, secondConvId);
    assert.equal(overview.activeSessions[1].usedPct, 7.4);
    assert.equal(overview.activeSessions[1].projectName, 'OLED_PRO');
    assert.ok(overview.activeSessions[1].contextComposition.length >= 4);
    assert.equal(overview.health.tightestPoolPct, 72);
    assert.equal(overview.health.latestTps, 66.8);
    assert.equal(overview.heatmapDays.length, 42);
    assert.ok(overview.contextComposition.length >= 4);
    assert.equal(overview.models[0].label, 'Gemini Neon');
    assert.equal(overview.workspaces[0].workspaceName, 'AgyPocket');

    const quota = await (await fetch(`${baseUrl}/api/usage/quota`, { headers: authHeaders })).json();
    assert.equal(quota.ok, true);
    assert.equal(quota.runningCount, 2);
    assert.equal(quota.activeSessions.length, 2);
    assert.equal(quota.activeSessions[1].usedPct, 7.4);
    assert.equal(quota.quotas.pools[0].remaining5hPct, 88);

    // WS auth.ok carries usageSnapshot, and usage.refresh works
    const ws = new WebSocket(`ws://127.0.0.1:${bridge.port}/ws`);
    const wsMsgs = [];
    await new Promise((resolve) => ws.once('open', resolve));
    ws.on('message', (buf) => wsMsgs.push(JSON.parse(buf.toString('utf8'))));
    ws.send(JSON.stringify({ type: 'auth', token: auth.getAccessToken(), clientName: 'Usage Test Phone' }));
    await new Promise((r) => setTimeout(r, 150));
    const authOk = wsMsgs.find((m) => m.type === 'auth.ok');
    assert.ok(authOk);
    assert.equal(authOk.usageSnapshot.installed, true);

    ws.send(JSON.stringify({ type: 'usage.refresh' }));
    await new Promise((r) => setTimeout(r, 150));
    assert.ok(wsMsgs.some((m) => m.type === 'usage.snapshot'));
    ws.close();
  } finally {
    await bridge.close();
    fs.rmSync(tmp.root, { recursive: true, force: true });
  }
});

test('local conversation_summaries.db merges renamed workspaces under one Antigravity project_id and filters archived/subagents', async () => {
  const { DatabaseSync } = await import('node:sqlite');
  const tmp = makeTempEnv();
  const dbPath = path.join(tmp.appDataDir, 'conversation_summaries.db');
  const db = new DatabaseSync(dbPath);
  db.exec(`
    CREATE TABLE conversation_summaries (
      conversation_id TEXT PRIMARY KEY,
      title TEXT NOT NULL DEFAULT '',
      preview TEXT NOT NULL DEFAULT '',
      project_id TEXT NOT NULL DEFAULT '',
      workspace_uris TEXT NOT NULL DEFAULT '',
      status TEXT NOT NULL DEFAULT '',
      parent_conversation_id TEXT NOT NULL DEFAULT '',
      nesting_depth INTEGER NOT NULL DEFAULT 0,
      last_modified_time TEXT NOT NULL DEFAULT '',
      not_fully_idle INTEGER NOT NULL DEFAULT 0
    );
    CREATE TABLE conversations_fts (
      conversation_id TEXT,
      project TEXT,
      archived INTEGER DEFAULT 0
    );
  `);
  const pid = '6040efe3-70e5-4b99-89e6-48fe54c25d79';
  const insSum = db.prepare(`
    INSERT INTO conversation_summaries
      (conversation_id, title, preview, project_id, workspace_uris, status, parent_conversation_id, nesting_depth, last_modified_time, not_fully_idle)
    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
  `);
  const insFts = db.prepare(`INSERT INTO conversations_fts (conversation_id, project, archived) VALUES (?, ?, ?)`);

  insSum.run('aaaaaaaa-1111-2222-3333-444444444441', 'App UI Design', 'UI preview', pid, '["file:///f%3A/11_AndroidStudioProject/AgyPocket","file:///f%3A/10_AI_App/agy-pocket-plugin"]', 'CASCADE_RUN_STATUS_RUNNING', '', 0, '2026-12-27 05:29:49+00:00', 1);
  insFts.run('aaaaaaaa-1111-2222-3333-444444444441', '反重力伴侣', 0);

  insSum.run('aaaaaaaa-1111-2222-3333-444444444442', 'Android Studio 添加虚拟设备', 'AVD setup', pid, '["file:///f%3A/10_AI_App/agy-pocket","file:///f%3A/11_AndroidStudioProject/AgyPocket"]', 'CASCADE_RUN_STATUS_IDLE', '', 0, '2026-12-26 17:43:31+00:00', 0);
  insFts.run('aaaaaaaa-1111-2222-3333-444444444442', '反重力伴侣', 0);

  // Archived conversation should be excluded
  insSum.run('aaaaaaaa-1111-2222-3333-444444444443', 'Archived Chat', '', pid, '', 'CASCADE_RUN_STATUS_IDLE', '', 0, '2026-12-25 10:00:00+00:00', 0);
  insFts.run('aaaaaaaa-1111-2222-3333-444444444443', '反重力伴侣', 1);

  // Subagent conversation should be excluded
  insSum.run('aaaaaaaa-1111-2222-3333-444444444444', 'Subagent Run', '', pid, '', 'CASCADE_RUN_STATUS_IDLE', 'aaaaaaaa-1111-2222-3333-444444444441', 1, '2026-12-27 05:29:00+00:00', 0);
  db.close();

  try {
    const store = new ConversationStore({
      dataDir: tmp.dataDir,
      appDataDir: tmp.appDataDir,
      env: {},
    });
    const result = await store.listConversations({ limit: 50 });
    const companionProj = result.projects.find((p) => p.id === pid);
    assert.ok(companionProj, 'Expected unified 反重力伴侣 project');
    assert.equal(companionProj.name, '反重力伴侣');
    assert.equal(companionProj.count, 2);
    assert.equal(result.conversations.some((c) => c.id === 'aaaaaaaa-1111-2222-3333-444444444443'), false);
    assert.equal(result.conversations.some((c) => c.id === 'aaaaaaaa-1111-2222-3333-444444444444'), false);
    const activeConv = result.conversations.find((c) => c.id === 'aaaaaaaa-1111-2222-3333-444444444441');
    assert.equal(activeConv.runState, 'RUN_STATE_RUNNING');
    assert.ok(activeConv.updateTime.includes('T'), 'Timestamp should be ISO-8601 for Android Instant.parse');
  } finally {
    fs.rmSync(tmp.root, { recursive: true, force: true });
  }
});

test('desktop busy-aware FIFO queue holds mobile tasks until running task finishes and dispatches one by one', async () => {
  const { DatabaseSync } = await import('node:sqlite');
  const tmp = makeTempEnv();
  const webDir = path.resolve('src/web');
  const auth = new AuthManager(tmp.dataDir);
  const conversations = new ConversationStore({
    dataDir: tmp.dataDir,
    appDataDir: tmp.appDataDir,
    env: {},
  });
  const bridge = new LanBridgeServer({
    dataDir: tmp.dataDir,
    webDir,
    auth,
    conversations,
    usageBridge: new UsageBridgeService({ usageMonitorDir: 'disabled', snapshotDirs: [] }),
    preferredPort: 28995,
  });

  await bridge.start();
  const baseUrl = `http://127.0.0.1:${bridge.port}`;
  const token = auth.getAccessToken();
  const authHeaders = {
    Authorization: `Bearer ${token}`,
    'Content-Type': 'application/json',
  };
  const hookHeaders = {
    'Content-Type': 'application/json',
    'x-agypocket-hook-secret': auth.getHookSecret(),
  };

  try {
    // 1. Desktop starts executing a task (PreInvocation hook)
    const preRes = await fetch(`${baseUrl}/internal/hook`, {
      method: 'POST',
      headers: hookHeaders,
      body: JSON.stringify({
        conversationId: tmp.convId,
        hookEventName: 'PreInvocation',
      }),
    });
    assert.equal(preRes.status, 200);
    assert.equal(bridge.getPublicStatus().desktopBusy, true);

    // 2. Phone sends Task A and Task B while desktop is busy
    const sendA = await (
      await fetch(`${baseUrl}/api/messages/send`, {
        method: 'POST',
        headers: authHeaders,
        body: JSON.stringify({ text: '手机任务 A', target: 'current', conversationId: tmp.convId }),
      })
    ).json();
    assert.equal(sendA.ok, true);
    assert.equal(sendA.item.status, 'queued');
    assert.equal(sendA.item.waitReason, 'desktop_busy');
    assert.equal(sendA.item.queuePosition, 1);

    const sendB = await (
      await fetch(`${baseUrl}/api/messages/send`, {
        method: 'POST',
        headers: authHeaders,
        body: JSON.stringify({ text: '手机任务 B', target: 'current', conversationId: tmp.convId }),
      })
    ).json();
    assert.equal(sendB.ok, true);
    assert.equal(sendB.item.status, 'queued');
    assert.equal(sendB.item.waitReason, 'desktop_busy');
    assert.equal(sendB.item.queuePosition, 2);

    // 3. Panel polls while desktop is busy -> MUST NOT claim either task yet
    const busyPoll = await bridge.waitForPanelWork({
      panelId: 'test-pane',
      waitMs: 1000,
      canSendMessage: true,
    });
    assert.equal(busyPoll.toDeliver.length, 0);

    // 4. Desktop finishes current task (Stop hook) -> long-poll wakes IMMEDIATELY with ONLY Task A (FIFO 1-by-1)
    const pollForA = bridge.waitForPanelWork({
      panelId: 'test-pane',
      waitMs: 5000,
      canSendMessage: true,
    });
    await fetch(`${baseUrl}/internal/hook`, {
      method: 'POST',
      headers: hookHeaders,
      body: JSON.stringify({
        conversationId: tmp.convId,
        hookEventName: 'Stop',
      }),
    });
    const deliveredA = await pollForA;
    assert.equal(deliveredA.toDeliver.length, 1);
    assert.equal(deliveredA.toDeliver[0].text, '手机任务 A');

    // 5. Panel ACKs Task A -> post-delivery grace holds Task B so it does not collide before Task A starts
    bridge.ackPanelMessage({ id: deliveredA.toDeliver[0].id, ok: true });
    const gracePoll = await bridge.waitForPanelWork({
      panelId: 'test-pane',
      waitMs: 1000,
      canSendMessage: true,
    });
    assert.equal(gracePoll.toDeliver.length, 0);

    // 6. Task A begins (PreInvocation) and finishes (Stop) -> Task B is automatically dispatched next
    await fetch(`${baseUrl}/internal/hook`, {
      method: 'POST',
      headers: hookHeaders,
      body: JSON.stringify({ conversationId: tmp.convId, hookEventName: 'PreInvocation' }),
    });
    const pollForB = bridge.waitForPanelWork({
      panelId: 'test-pane',
      waitMs: 5000,
      canSendMessage: true,
    });
    await fetch(`${baseUrl}/internal/hook`, {
      method: 'POST',
      headers: hookHeaders,
      body: JSON.stringify({ conversationId: tmp.convId, hookEventName: 'Stop' }),
    });
    const deliveredB = await pollForB;
    assert.equal(deliveredB.toDeliver.length, 1);
    assert.equal(deliveredB.toDeliver[0].text, '手机任务 B');
    bridge.ackPanelMessage({ id: deliveredB.toDeliver[0].id, ok: true });

    // 7. Per-conversation SQLite busy isolation:
    //    (a) An unrelated conversation `convOther` running in DB MUST NOT block idle `tmp.convId`!
    //    (b) `tmp.convId` ITSELF running in DB queues as `desktop_busy`, and manual approve overrides!
    const dbPath = path.join(tmp.appDataDir, 'conversation_summaries.db');
    const db = new DatabaseSync(dbPath);
    db.exec(`
      CREATE TABLE conversation_summaries (
        conversation_id TEXT PRIMARY KEY,
        title TEXT NOT NULL DEFAULT '',
        status TEXT NOT NULL DEFAULT '',
        parent_conversation_id TEXT NOT NULL DEFAULT '',
        nesting_depth INTEGER NOT NULL DEFAULT 0,
        last_modified_time TEXT NOT NULL DEFAULT '',
        not_fully_idle INTEGER NOT NULL DEFAULT 0
      );
    `);
    const convOther = 'bbbbbbbb-1111-2222-3333-444444444441';
    db.prepare(`
      INSERT INTO conversation_summaries (conversation_id, title, status, parent_conversation_id, nesting_depth, last_modified_time, not_fully_idle)
      VALUES (?, ?, ?, '', 0, ?, 1)
    `).run(convOther, 'Long Build', 'CASCADE_RUN_STATUS_RUNNING', new Date().toISOString());

    bridge._clearPostDeliveryGrace();
    const pollIdleDirect = bridge.waitForPanelWork({
      panelId: 'test-pane',
      waitMs: 3000,
      canSendMessage: true,
      owningConvId: tmp.convId,
    });
    const sendWhileOtherBusy = await (
      await fetch(`${baseUrl}/api/messages/send`, {
        method: 'POST',
        headers: authHeaders,
        body: JSON.stringify({ text: '其他会话在跑但不阻塞我', target: 'continue', conversationId: tmp.convId }),
      })
    ).json();
    assert.equal(sendWhileOtherBusy.item.waitReason, '');
    const gotImmediate = await pollIdleDirect;
    assert.equal(gotImmediate.toDeliver.length, 1);
    assert.equal(gotImmediate.toDeliver[0].text, '其他会话在跑但不阻塞我');
    bridge.ackPanelMessage({ id: gotImmediate.toDeliver[0].id, ok: true });

    // Now mark tmp.convId ITSELF as RUNNING in SQLite (clearing previous recent Stop override) -> MUST queue as desktop_busy
    db.prepare(`
      INSERT INTO conversation_summaries (conversation_id, title, status, parent_conversation_id, nesting_depth, last_modified_time, not_fully_idle)
      VALUES (?, ?, ?, '', 0, ?, 1)
    `).run(tmp.convId, 'Target Running', 'CASCADE_RUN_STATUS_RUNNING', new Date().toISOString());
    db.close();

    if (conversations.meta.conversations[tmp.convId]) {
      conversations.meta.conversations[tmp.convId].lastStopAtMs = 0;
    }
    bridge._clearPostDeliveryGrace();
    const sendC = await (
      await fetch(`${baseUrl}/api/messages/send`, {
        method: 'POST',
        headers: authHeaders,
        body: JSON.stringify({ text: '手机任务 C', target: 'continue', conversationId: tmp.convId }),
      })
    ).json();
    assert.equal(sendC.item.waitReason, 'desktop_busy');

    // Manual desktop "立即注入" override from matching panel dispatches even while busy
    const pollForce = bridge.waitForPanelWork({
      panelId: 'test-pane',
      waitMs: 4000,
      canSendMessage: true,
      owningConvId: tmp.convId,
    });
    const approveRes = bridge.approveQueuedMessage(sendC.item.id, {
      panelId: 'test-pane',
      canSendMessage: true,
    });
    assert.equal(approveRes.ok, true);
    const forced = await pollForce;
    assert.equal(forced.toDeliver.length, 1);
    assert.equal(forced.toDeliver[0].text, '手机任务 C');
    bridge.ackPanelMessage({ id: forced.toDeliver[0].id, ok: true });
  } finally {
    await bridge.close();
    fs.rmSync(tmp.root, { recursive: true, force: true });
  }
});

test('background zero-sidepane delivery: ConversationService when idle and Stop-hook continuation when busy', async () => {
  const http = await import('node:http');
  const tmp = makeTempEnv();
  const webDir = path.resolve('src/web');
  const auth = new AuthManager(tmp.dataDir);
  const conversations = new ConversationStore({
    dataDir: tmp.dataDir,
    appDataDir: tmp.appDataDir,
    env: {},
  });
  const bridge = new LanBridgeServer({
    dataDir: tmp.dataDir,
    webDir,
    auth,
    conversations,
    usageBridge: new UsageBridgeService({ usageMonitorDir: 'disabled', snapshotDirs: [] }),
    preferredPort: 29095,
  });

  // Mock official Antigravity Language Server ConversationService
  const createdRequests = [];
  const mockCsrf = 'mock-csrf-secret-token-xyz';
  const mockLs = http.createServer((req, res) => {
    let raw = '';
    req.on('data', (c) => (raw += c));
    req.on('end', () => {
      if (req.headers['x-antigravity-csrf-token'] !== mockCsrf) {
        res.writeHead(401, { 'Content-Type': 'application/json' });
        res.end(JSON.stringify({ error: 'unauthorized' }));
        return;
      }
      if (req.url === '/product.v1.ConversationService/CreateConversation') {
        const body = JSON.parse(raw || '{}');
        createdRequests.push(body);
        res.writeHead(200, { 'Content-Type': 'application/json' });
        res.end(
          JSON.stringify({
            conversation: {
              id: `99999999-8888-7777-6666-00000000000${createdRequests.length}`,
              annotations: { title: body.title || 'Background Conv' },
            },
          }),
        );
        return;
      }
      res.writeHead(404);
      res.end();
    });
  });
  await new Promise((resolve) => mockLs.listen(0, '127.0.0.1', resolve));
  const lsPort = mockLs.address().port;

  await bridge.start();
  const baseUrl = `http://127.0.0.1:${bridge.port}`;
  const token = auth.getAccessToken();
  const authHeaders = {
    Authorization: `Bearer ${token}`,
    'Content-Type': 'application/json',
  };
  const hookHeaders = {
    'Content-Type': 'application/json',
    'x-agypocket-hook-secret': auth.getHookSecret(),
  };

  try {
    // 1. Daemon hub_*.json auto-discovery supplies ConversationService endpoint even without env/hook!
    assert.equal(bridge.getPublicStatus().hasConversationService, false);
    const daemonDir = path.join(tmp.appDataDir, 'daemon');
    fs.mkdirSync(daemonDir, { recursive: true });
    fs.writeFileSync(
      path.join(daemonDir, `hub_${lsPort}.json`),
      JSON.stringify({ pid: process.pid, httpPort: lsPort, httpsPort: 0, csrfToken: mockCsrf }),
      'utf8',
    );
    assert.equal(bridge.getPublicStatus().hasConversationService, true);
    assert.equal(bridge.getPublicStatus().panelConnected, false);

    // Also verify hook endpoint updates in-memory without persisting CSRF token to disk
    const initHook = await fetch(`${baseUrl}/internal/hook`, {
      method: 'POST',
      headers: hookHeaders,
      body: JSON.stringify({
        conversationId: tmp.convId,
        hookEventName: 'SessionStart',
        lsAddress: `127.0.0.1:${lsPort}`,
        csrfToken: mockCsrf,
      }),
    });
    assert.equal(initHook.status, 200);
    const metaRaw = fs.readFileSync(path.join(tmp.dataDir, 'sessions-meta.json'), 'utf8');
    assert.equal(metaRaw.includes(mockCsrf), false);

    // 2. Explicit `target: 'new'` when panel is closed -> delivered immediately via ConversationService
    const bgSend = await (
      await fetch(`${baseUrl}/api/messages/send`, {
        method: 'POST',
        headers: authHeaders,
        body: JSON.stringify({
          text: '无需打开侧边栏直接新建的测试任务',
          target: 'new',
          conversationId: tmp.convId,
        }),
      })
    ).json();
    assert.equal(bgSend.ok, true);
    assert.equal(bgSend.backgroundDelivered, true);
    assert.equal(bgSend.item.status, 'delivered');
    assert.equal(bgSend.item.deliveryChannel, 'conversation_service');
    assert.ok(bgSend.item.createdConversationId.startsWith('99999999-'));
    assert.equal(createdRequests.length, 1);
    assert.ok(createdRequests[0].prompt[0].text.includes('无需打开侧边栏直接新建的测试任务'));

    // 3. Target conversation is BUSY while ANOTHER window has an AgyPocket panel open ->
    //    queued for tmp.convId, other window's panel CANNOT steal it, and tmp.convId's Stop hook injects 100% IN-PLACE!
    bridge._clearPostDeliveryGrace();
    const otherConvId = 'aaaaaaaa-1111-2222-3333-444444444444';
    bridge._touchPanelInstance('other-window-panel', true, { owningConvId: otherConvId });
    await fetch(`${baseUrl}/internal/hook`, {
      method: 'POST',
      headers: hookHeaders,
      body: JSON.stringify({
        conversationId: tmp.convId,
        hookEventName: 'PreInvocation',
      }),
    });
    const busySend = await (
      await fetch(`${baseUrl}/api/messages/send`, {
        method: 'POST',
        headers: authHeaders,
        body: JSON.stringify({
          text: '等当前任务完结后继续执行的任务',
          target: 'continue',
          conversationId: tmp.convId,
        }),
      })
    ).json();
    assert.equal(busySend.ok, true);
    assert.equal(busySend.item.status, 'queued');
    assert.equal(busySend.item.waitReason, 'desktop_busy');

    // Other window's panel polling MUST NOT steal tmp.convId's message
    const otherPoll = await bridge.waitForPanelWork({
      panelId: 'other-window-panel',
      waitMs: 120,
      canSendMessage: true,
      owningConvId: otherConvId,
    });
    assert.equal(otherPoll.toDeliver.length, 0);

    // Stop hook fires on tmp.convId -> returns stopHookOutput to continue IN-PLACE even though other-window-panel is open!
    const stopResp = await (
      await fetch(`${baseUrl}/internal/hook`, {
        method: 'POST',
        headers: hookHeaders,
        body: JSON.stringify({
          conversationId: tmp.convId,
          hookEventName: 'Stop',
          fullyIdle: true,
          terminationReason: 'NO_TOOL_CALL',
        }),
      })
    ).json();
    assert.equal(stopResp.ok, true);
    assert.equal(stopResp.stopHookOutput?.decision, 'continue');
    assert.ok(stopResp.stopHookOutput?.reason.includes('等当前任务完结后继续执行的任务'));

    const qRes = await (await fetch(`${baseUrl}/api/queue`, { headers: authHeaders })).json();
    const hit = qRes.queue.find((q) => q.id === busySend.item.id);
    assert.equal(hit.status, 'delivered');
    assert.equal(hit.deliveryChannel, 'stop_hook_continue');
  } finally {
    await bridge.close();
    await new Promise((r) => mockLs.close(() => r()));
    fs.rmSync(tmp.root, { recursive: true, force: true });
  }
});

test('desktop cancel/revert reconciles stale RUNNING hook state against SQLite and emits transcript.replace on rollback', async () => {
  const tmp = makeTempEnv();
  const webDir = path.resolve('src/web');
  const auth = new AuthManager(tmp.dataDir);
  const { DatabaseSync } = await import('node:sqlite');

  // Seed conversation_summaries.db where the conversation is ALREADY IDLE with an older reverted timestamp
  const dbPath = path.join(tmp.appDataDir, 'conversation_summaries.db');
  const db = new DatabaseSync(dbPath);
  db.exec(`
    CREATE TABLE conversation_summaries (
      conversation_id TEXT PRIMARY KEY,
      title TEXT,
      status TEXT,
      not_fully_idle INTEGER,
      last_modified_time TEXT,
      nesting_depth INTEGER,
      parent_conversation_id TEXT,
      project_id TEXT,
      workspace_uris TEXT
    );
  `);
  db.prepare(`
    INSERT INTO conversation_summaries VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
  `).run(
    tmp.convId,
    'Reverted Conversation',
    'CASCADE_RUN_STATUS_IDLE',
    0,
    '2026-12-26 10:00:00+00:00',
    0,
    '',
    'proj-1',
    JSON.stringify(['file:///f:/11_AndroidStudioProject/AgyPocket']),
  );
  db.close();

  const conversations = new ConversationStore({
    dataDir: tmp.dataDir,
    appDataDir: tmp.appDataDir,
    env: {},
  });

  // Simulate stale PreInvocation hook from 10 seconds ago with NO Stop hook (user cancelled & reverted on desktop!)
  conversations.ingestHookEvent({
    conversationId: tmp.convId,
    hookEventName: 'PreInvocation',
    workspacePaths: ['f:/11_AndroidStudioProject/AgyPocket'],
  });
  conversations.meta.conversations[tmp.convId].lastRunningAtMs = Date.now() - 10_000;
  conversations.meta.conversations[tmp.convId].updatedAt = new Date(Date.now() - 10_000).toISOString();

  // Reconciled listConversations & getRunningConversations must immediately report IDLE and self-heal meta!
  const runningNow = conversations.getRunningConversations();
  assert.equal(runningNow.length, 0);
  const dir = await conversations.listConversations({ limit: 20 });
  const convItem = dir.conversations.find((c) => c.id === tmp.convId);
  assert.ok(convItem);
  assert.equal(convItem.runState, 'RUN_STATE_IDLE');
  assert.equal(conversations.meta.conversations[tmp.convId].runState, 'RUN_STATE_IDLE');

  // Now verify transcript truncation/revert triggers WebSocket `transcript.replace`!
  const bridge = new LanBridgeServer({
    dataDir: tmp.dataDir,
    webDir,
    auth,
    conversations,
    usageBridge: new UsageBridgeService({ usageMonitorDir: 'disabled', snapshotDirs: [] }),
    preferredPort: 28821,
  });
  await bridge.start();
  const wsUrl = `ws://127.0.0.1:${bridge.port}/ws`;
  const token = auth.getAccessToken();
  const ws = new WebSocket(wsUrl);
  const frames = [];

  try {
    await new Promise((resolve, reject) => {
      ws.on('open', () => ws.send(JSON.stringify({ type: 'auth', token, clientName: 'RevertTest' })));
      ws.on('message', (buf) => {
        const m = JSON.parse(buf.toString('utf8'));
        frames.push(m);
        if (m.type === 'auth.ok') {
          ws.send(JSON.stringify({ type: 'subscribe', conversationId: tmp.convId }));
        } else if (m.type === 'subscribed') {
          resolve();
        }
      });
      ws.on('error', reject);
    });

    // Simulate desktop reverting transcript.jsonl back to ONLY step 1 (removing step 2 AI reply!)
    const revertedLine = JSON.stringify({
      step_index: 1,
      source: 'USER_EXPLICIT',
      type: 'USER_INPUT',
      status: 'DONE',
      created_at: '2026-12-26T12:00:00Z',
      content: '<USER_REQUEST>\n回退后的第一句\n</USER_REQUEST>',
    });
    fs.writeFileSync(tmp.transcriptPath, `${revertedLine}\n`, 'utf8');
    bridge.tailer.nudge(tmp.convId);

    const replaceFrame = await new Promise((resolve, reject) => {
      const deadline = Date.now() + 3000;
      const poll = () => {
        const hit = frames.find((f) => f.type === 'transcript.replace');
        if (hit) return resolve(hit);
        if (Date.now() > deadline) return reject(new Error('Timeout waiting for transcript.replace'));
        setTimeout(poll, 40);
      };
      poll();
    });
    assert.ok(replaceFrame, 'Expected transcript.replace WebSocket frame on desktop revert');
    assert.equal(replaceFrame.conversationId, tmp.convId);
    assert.equal(replaceFrame.messages.length, 1);
    assert.equal(replaceFrame.messages[0].text, '回退后的第一句');
    assert.equal(replaceFrame.runState, 'RUN_STATE_IDLE');
  } finally {
    try { ws.close(); } catch {}
    await bridge.close();
    fs.rmSync(tmp.root, { recursive: true, force: true });
  }
});

test('telemetry isolates desktop clicked window from target conversation and filters subagents out of running list', async () => {
  const { DatabaseSync } = await import('node:sqlite');
  const tmp = makeTempEnv();
  const convA = '1a44d041-fc69-4007-9d62-f4dfae0b5dbb';
  const convBClicked = 'b004f1a8-3509-47e5-a0bc-ec6c12683fa2';
  const subAgentId = '33c77c88-285f-434e-a23f-72d09118a1ab';

  const dbPath = path.join(tmp.appDataDir, 'conversation_summaries.db');
  const db = new DatabaseSync(dbPath);
  db.exec(`
    CREATE TABLE conversation_summaries (
      conversation_id TEXT PRIMARY KEY,
      title TEXT NOT NULL DEFAULT '',
      preview TEXT NOT NULL DEFAULT '',
      project_id TEXT NOT NULL DEFAULT '',
      workspace_uris TEXT NOT NULL DEFAULT '',
      status TEXT NOT NULL DEFAULT '',
      parent_conversation_id TEXT NOT NULL DEFAULT '',
      nesting_depth INTEGER NOT NULL DEFAULT 0,
      last_modified_time TEXT NOT NULL DEFAULT '',
      not_fully_idle INTEGER NOT NULL DEFAULT 0
    );
  `);
  const ins = db.prepare(`
    INSERT INTO conversation_summaries
      (conversation_id, title, preview, project_id, workspace_uris, status, parent_conversation_id, nesting_depth, last_modified_time, not_fully_idle)
    VALUES (?, ?, '', 'proj-1', '["file:///f:/11_AndroidStudioProject/AgyPocket"]', ?, ?, ?, ?, ?)
  `);
  ins.run(convA, 'App 语音通话功能实现', 'CASCADE_RUN_STATUS_RUNNING', '', 0, new Date().toISOString(), 1);
  ins.run(convBClicked, '临时对话', 'CASCADE_RUN_STATUS_IDLE', '', 0, new Date().toISOString(), 0);
  ins.run(subAgentId, '', 'CASCADE_RUN_STATUS_RUNNING', convA, 1, new Date().toISOString(), 1);
  db.close();

  const fakeMonitorDir = path.join(tmp.root, 'fake-usage-monitor');
  const fakeSnapDir = path.join(tmp.root, 'fake-usage-snap');
  fs.mkdirSync(fakeMonitorDir, { recursive: true });
  fs.mkdirSync(fakeSnapDir, { recursive: true });

  // Desktop usage-monitor snapshot currently points at clicked unrelated window B (13.4%, 96.4 tok/s)
  fs.writeFileSync(
    path.join(fakeSnapDir, 'cli-status-snapshot.json'),
    JSON.stringify({
      updatedAtMs: Date.now(),
      runningCount: 1,
      quotas: {
        meta: { fetchedAtMs: Date.now(), isStale: false },
        pools: [{ poolKey: 'Gemini', poolName: 'Gemini 模型池', family: 'Gemini', remainingPct: 95, weeklyRemainingPct: 71 }],
      },
      activeConversation: {
        cascadeId: convBClicked,
        isRunning: false,
        stepCount: 7,
        usedPct: 13.4,
        latestPromptTokens: 60969,
        latestTokPerSec: 96.4,
        avgTokPerSec: 87.8,
        latestTtftSec: 4.14,
      },
    }),
    'utf8',
  );

  // Mock cli-usage.mjs returning exact per-session stats for convA (480k/512k = 93.8%, 18.5 tok/s)
  fs.writeFileSync(
    path.join(fakeMonitorDir, 'cli-usage.mjs'),
    `
const args = process.argv.slice(2);
const cmd = args[0];
const sessIdx = args.indexOf('--session');
const sid = sessIdx >= 0 ? args[sessIdx + 1] : '';
const sessions = {
  '${convA}': {
    cascadeId: '${convA}',
    title: 'App 语音通话功能实现',
    workspaceName: 'AgyPocket',
    model: 'neon-4-xhigh',
    stepCount: 42,
    subagentCount: 1,
    inputTokens: 40000,
    cacheReadTokens: 440000,
    outputTokens: 3200,
    thinkingTokens: 2000,
    responseTokens: 1200,
    totalTokens: 483200,
    cacheHitPct: 91.7,
    latestTps: 18.5,
    avgTps: 24.0,
    latestTtftSec: 2.3,
    avgTtftSec: 2.8,
    costUsd: 1.5,
    savedCostUsd: 4.2,
    usedPct: 93.8,
    contextTokens: 480000,
    limitTokens: 512000,
    recentSteps: [],
  },
  '${convBClicked}': {
    cascadeId: '${convBClicked}',
    title: '临时对话',
    workspaceName: 'AgyPocket',
    model: 'neon-4-xhigh',
    stepCount: 7,
    subagentCount: 0,
    totalTokens: 68000,
    latestTps: 96.4,
    avgTps: 87.8,
    latestTtftSec: 4.14,
    usedPct: 13.4,
    contextTokens: 60969,
    limitTokens: 512000,
    recentSteps: [],
  },
};
if (cmd === 'steps') {
  console.log(JSON.stringify({ session: sessions[sid] || null }));
} else if (cmd === 'overview') {
  console.log(JSON.stringify({ hasData: true, range: '7d', session: sessions[sid] || sessions['${convBClicked}'], daily14: [], history: [], models: [], workspaces: [], sources: [] }));
} else {
  console.log(JSON.stringify({ quotas: null }));
}
`,
    'utf8',
  );

  try {
    const store = new ConversationStore({
      dataDir: tmp.dataDir,
      appDataDir: tmp.appDataDir,
      env: {},
    });

    // Subagent PreInvocation hook must NOT hijack activeConversationId or pollute getRunningConversations()
    store.ingestHookEvent({ conversationId: convA, hookEventName: 'PreInvocation' });
    store.ingestHookEvent({ conversationId: subAgentId, hookEventName: 'PreInvocation' });
    assert.equal(store.getActiveConversationId(), convA);
    const running = store.getRunningConversations(6);
    assert.equal(running.length, 1);
    assert.equal(running[0].id, convA);

    const usageBridge = new UsageBridgeService({
      dataDir: tmp.dataDir,
      usageMonitorDir: fakeMonitorDir,
      snapshotDirs: [fakeSnapDir],
      enableNative: false,
      getActiveConversationId: () => store.getActiveConversationId(),
      getRunningConversations: () => store.getRunningConversations(6),
    });

    // 1. Quota snapshot enriches convA with its OWN stats (93.8%, 480k/512k, 18.5 tok/s), never clicked window B
    const quota = await usageBridge.getQuotaSnapshot({ force: true });
    const entryA = quota.activeSessions.find((s) => s.cascadeId === convA);
    assert.ok(entryA, 'convA must exist in activeSessions');
    assert.equal(entryA.usedPct, 93.8);
    assert.equal(entryA.contextTokens, 480000);
    assert.equal(entryA.limitTokens, 512000);
    assert.equal(entryA.latestTps, 18.5);
    assert.equal(quota.health.contextUsedPct, 93.8);
    assert.equal(quota.health.latestTps, 18.5);

    // 2. Overview health & primary session belong to convA (never leaked 96.4 tok/s from clicked window B)
    const overview = await usageBridge.getOverview({ range: '7d', force: true });
    assert.equal(overview.session.cascadeId, convA);
    assert.equal(overview.session.usedPct, 93.8);
    assert.equal(overview.health.contextUsedPct, 93.8);
    assert.equal(overview.health.latestTps, 18.5);
    assert.equal(overview.health.latestTtftSec, 2.3);

    // 3. Same-conversation post-compaction live update drops stale contextTokens instead of mixing 480k/512k with 13%
    usageBridge._putCachedSession({
      cascadeId: convBClicked,
      stepCount: 5,
      usedPct: 93.8,
      contextTokens: 480000,
      limitTokens: 512000,
      latestTps: 18.5,
    });
    const fast = usageBridge.getFastLiveSnapshot();
    assert.equal(fast.activeConversation.cascadeId, convBClicked);
    assert.equal(fast.activeConversation.usedPct, 13.4);
    assert.equal(fast.activeConversation.contextTokens, 60969);
    assert.equal(fast.activeConversation.limitTokens, 512000);
  } finally {
    fs.rmSync(tmp.root, { recursive: true, force: true });
  }
});

test('manual approve ("立即注入") injects into owning chat window without spawning new conversation and routes to approving panel', async () => {
  const tmp = makeTempEnv();
  const webDir = path.resolve('src/web');
  const auth = new AuthManager(tmp.dataDir);
  const conversations = new ConversationStore({
    dataDir: tmp.dataDir,
    appDataDir: tmp.appDataDir,
    env: {},
  });
  const bridge = new LanBridgeServer({
    dataDir: tmp.dataDir,
    webDir,
    auth,
    conversations,
    usageBridge: new UsageBridgeService({ usageMonitorDir: 'disabled', snapshotDirs: [] }),
    preferredPort: 29155,
  });

  await bridge.start();
  const baseUrl = `http://127.0.0.1:${bridge.port}`;
  const token = auth.getAccessToken();
  const authHeaders = {
    Authorization: `Bearer ${token}`,
    'Content-Type': 'application/json',
  };
  const hookHeaders = {
    'Content-Type': 'application/json',
    'x-agypocket-hook-secret': auth.getHookSecret(),
  };

  try {
    // Another conversation convB is currently busy on desktop; panel-B is open in convB (Window A)
    const convB = 'bbbbbbbb-2222-3333-4444-555555555555';
    await fetch(`${baseUrl}/internal/hook`, {
      method: 'POST',
      headers: hookHeaders,
      body: JSON.stringify({ conversationId: convB, hookEventName: 'PreInvocation' }),
    });
    bridge._touchPanelInstance('panel-B', true, { owningConvId: convB });

    // 1. Mobile sends message inside idle tmp.convId while ONLY panel-B (convB) is open ->
    //    MUST NOT be marked desktop_busy (convB busy doesn't affect tmp.convId!), MUST NOT be stolen by panel-B,
    //    and MUST reject manual "立即注入" from mismatched panel-B!
    const send1 = await (
      await fetch(`${baseUrl}/api/messages/send`, {
        method: 'POST',
        headers: authHeaders,
        body: JSON.stringify({
          text: '严禁误注入A窗口，只发往原窗口',
          target: 'continue',
          conversationId: tmp.convId,
        }),
      })
    ).json();
    assert.equal(send1.ok, true);
    assert.equal(send1.item.status, 'queued');
    assert.equal(send1.item.requestedTarget, 'continue');
    assert.equal(send1.item.continuationMode, 'direct');
    assert.equal(send1.item.target, 'current');
    assert.equal(send1.item.waitReason, 'target_panel_offline');

    // Mismatched panel-B polling MUST NOT claim send1
    const resBRefused = await bridge.waitForPanelWork({
      panelId: 'panel-B',
      waitMs: 120,
      canSendMessage: true,
      owningConvId: convB,
    });
    assert.equal(resBRefused.toDeliver.length, 0, 'Mismatched panel-B must NEVER steal tmp.convId message');

    // Clicking "立即注入" from mismatched panel-B MUST be rejected with window_mismatch!
    const badApprove = bridge.approveQueuedMessage(send1.item.id, {
      panelId: 'panel-B',
      canSendMessage: true,
    });
    assert.equal(badApprove.ok, false);
    assert.equal(badApprove.code, 'window_mismatch');

    // 2. Now user opens panel-A inside tmp.convId -> IMMEDIATELY delivers send1 into panel-A even while convB is still busy!
    const resA = await bridge.waitForPanelWork({
      panelId: 'panel-A',
      waitMs: 1500,
      canSendMessage: true,
      owningConvId: tmp.convId,
    });
    assert.equal(resA.toDeliver.length, 1);
    assert.equal(resA.toDeliver[0].target, 'current');
    assert.equal(resA.toDeliver[0].continuationMode, 'direct');
    assert.equal(resA.toDeliver[0].text, '严禁误注入A窗口，只发往原窗口');
    bridge.ackPanelMessage({ id: resA.toDeliver[0].id, ok: true });

    // 3. Explicit 'new' request is NEVER blocked by convB being busy and delivers immediately with target='new'
    const sendExplicitNew = await (
      await fetch(`${baseUrl}/api/messages/send`, {
        method: 'POST',
        headers: authHeaders,
        body: JSON.stringify({
          text: '这是用户明确点的新建对话',
          target: 'new',
          conversationId: tmp.convId,
        }),
      })
    ).json();
    assert.equal(sendExplicitNew.item.requestedTarget, 'new');
    const resNew = await bridge.waitForPanelWork({
      panelId: 'panel-A',
      waitMs: 1500,
      canSendMessage: true,
      owningConvId: tmp.convId,
    });
    assert.equal(resNew.toDeliver.length, 1);
    assert.equal(resNew.toDeliver[0].target, 'new');
    bridge.ackPanelMessage({ id: resNew.toDeliver[0].id, ok: true });

    // 4. Optional explicit "新开续接" (forceRelay=true) from panel-B works safely via target='new' without touching convB
    const sendRelayOpt = await (
      await fetch(`${baseUrl}/api/messages/send`, {
        method: 'POST',
        headers: authHeaders,
        body: JSON.stringify({
          text: '用户主动选择新开续接',
          target: 'continue',
          conversationId: 'cccccccc-3333-4444-5555-666666666666',
        }),
      })
    ).json();
    assert.equal(sendRelayOpt.item.waitReason, 'target_panel_offline');
    const relayApprove = bridge.approveQueuedMessage(sendRelayOpt.item.id, {
      panelId: 'panel-B',
      canSendMessage: true,
      forceRelay: true,
    });
    assert.equal(relayApprove.ok, true);
    assert.equal(relayApprove.item.target, 'new');
    assert.equal(relayApprove.item.continuationMode, 'relay');
    const resRelay = await bridge.waitForPanelWork({
      panelId: 'panel-B',
      waitMs: 1500,
      canSendMessage: true,
      owningConvId: convB,
    });
    assert.equal(resRelay.toDeliver.length, 1);
    assert.equal(resRelay.toDeliver[0].target, 'new');
    bridge.ackPanelMessage({ id: resRelay.toDeliver[0].id, ok: true });

    // 5. When target conversation tmp.convId ITSELF is running -> waits in queue (desktop_busy),
    //    and manual approve from matching panel-A injects directly into tmp.convId!
    bridge._clearPostDeliveryGrace();
    await fetch(`${baseUrl}/internal/hook`, {
      method: 'POST',
      headers: hookHeaders,
      body: JSON.stringify({ conversationId: tmp.convId, hookEventName: 'PreInvocation' }),
    });
    const sendWhileRunning = await (
      await fetch(`${baseUrl}/api/messages/send`, {
        method: 'POST',
        headers: authHeaders,
        body: JSON.stringify({
          text: '目标对话本身就在运行中',
          target: 'continue',
          conversationId: tmp.convId,
        }),
      })
    ).json();
    assert.equal(sendWhileRunning.ok, true);
    assert.equal(sendWhileRunning.item.target, 'current');
    assert.equal(sendWhileRunning.item.continuationMode, 'direct');
    assert.equal(sendWhileRunning.item.waitReason, 'desktop_busy');
    assert.equal(sendWhileRunning.item.text, '目标对话本身就在运行中');

    const okApprove = bridge.approveQueuedMessage(sendWhileRunning.item.id, {
      panelId: 'panel-A',
      canSendMessage: true,
    });
    assert.equal(okApprove.ok, true);
    const resForced = await bridge.waitForPanelWork({
      panelId: 'panel-A',
      waitMs: 1500,
      canSendMessage: true,
      owningConvId: tmp.convId,
    });
    assert.equal(resForced.toDeliver.length, 1);
    assert.equal(resForced.toDeliver[0].text, '目标对话本身就在运行中');
    bridge.ackPanelMessage({ id: resForced.toDeliver[0].id, ok: true });
  } finally {
    await bridge.close();
    fs.rmSync(tmp.root, { recursive: true, force: true });
  }
});

test('LanBridgeServer defaults to port 18766 and avoids Windows 0.0.0.0 vs 127.0.0.1 loopback collision', async () => {
  const tmp = makeTempEnv();
  const webDir = path.resolve('src/web');
  const auth = new AuthManager(tmp.dataDir);
  const conversations = new ConversationStore({
    dataDir: tmp.dataDir,
    appDataDir: tmp.appDataDir,
    env: {},
  });

  // Verify default preferredPort was updated to 18766
  const defaultBridge = new LanBridgeServer({
    dataDir: tmp.dataDir,
    webDir,
    auth,
    conversations,
    usageBridge: new UsageBridgeService({ usageMonitorDir: 'disabled', snapshotDirs: [] }),
  });
  assert.equal(defaultBridge.preferredPort, 18766);
  await defaultBridge.close();

  // Occupy a random port strictly on 127.0.0.1 (non-exclusive, reproducing Windows loopback collision)
  let blockerConnections = 0;
  const blocker = net.createServer((socket) => {
    blockerConnections += 1;
    socket.end('BLOCKER_OK');
  });
  await new Promise((resolve, reject) => {
    blocker.once('error', reject);
    blocker.listen(0, '127.0.0.1', () => resolve());
  });
  const occupiedPort = blocker.address().port;

  const bridge = new LanBridgeServer({
    dataDir: tmp.dataDir,
    webDir,
    auth,
    conversations,
    usageBridge: new UsageBridgeService({ usageMonitorDir: 'disabled', snapshotDirs: [] }),
    preferredPort: occupiedPort,
  });

  try {
    await bridge.start();
    assert.notEqual(bridge.port, occupiedPort, 'LanBridgeServer must skip a port occupied on 127.0.0.1');
    assert.ok(
      bridge.port > occupiedPort && bridge.port < occupiedPort + 16,
      `Expected fallback port in (${occupiedPort}, ${occupiedPort + 16}), got ${bridge.port}`,
    );

    // Loopback 127.0.0.1 must reach LanBridgeServer cleanly on the fallback port
    const healthResp = await fetch(`http://127.0.0.1:${bridge.port}/api/health`);
    assert.equal(healthResp.status, 200);
    const health = await healthResp.json();
    assert.equal(health.ok, true);

    // runtime.json must reflect the actual fallback port
    const runtime = JSON.parse(fs.readFileSync(path.join(tmp.dataDir, 'runtime.json'), 'utf8'));
    assert.equal(runtime.port, bridge.port);

    // Existing 127.0.0.1 occupant remains intact and reachable
    const blockerReply = await new Promise((resolve, reject) => {
      const sock = net.connect({ host: '127.0.0.1', port: occupiedPort });
      let data = '';
      sock.on('data', (chunk) => {
        data += chunk.toString('utf8');
      });
      sock.once('end', () => resolve(data));
      sock.once('error', reject);
    });
    assert.equal(blockerReply, 'BLOCKER_OK');
    assert.equal(blockerConnections, 1);
  } finally {
    await bridge.close();
    await new Promise((resolve) => blocker.close(() => resolve()));
    fs.rmSync(tmp.root, { recursive: true, force: true });
  }
});
