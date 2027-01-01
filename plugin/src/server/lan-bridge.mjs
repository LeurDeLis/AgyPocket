import crypto from 'node:crypto';
import fs from 'node:fs';
import http from 'node:http';
import net from 'node:net';
import path from 'node:path';
import QRCode from 'qrcode';
import { WebSocketServer } from 'ws';
import { getPreferredLanIp, isAllowedLanIp, listLanInterfaces } from './network.mjs';
import { AppUpdaterManager } from './app-updater.mjs';
import { MediaManager } from './media.mjs';
import { TranscriptTailer } from './transcript.mjs';
import { UsageBridgeService } from './usage-bridge.mjs';

const PANEL_TTL_MS = 22_000;
const DISPATCH_LEASE_MS = 25_000;
const POST_DELIVERY_GRACE_MS = 4_500;
const IDLE_WATCH_INTERVAL_MS = 1_200;
const MAX_QUEUE_HISTORY = 80;
const MAX_MEDIA_UPLOAD_BYTES = 17 * 1024 * 1024;

function readRawBody(req, maxBytes = MAX_MEDIA_UPLOAD_BYTES) {
  return new Promise((resolve, reject) => {
    const chunks = [];
    let total = 0;
    req.on('data', (chunk) => {
      total += chunk.length;
      if (total > maxBytes) {
        reject(new Error('Payload too large'));
        req.destroy();
        return;
      }
      chunks.push(chunk);
    });
    req.on('end', () => resolve(Buffer.concat(chunks)));
    req.on('error', reject);
  });
}

function readJsonBody(req, maxBytes = 256 * 1024) {
  return new Promise((resolve, reject) => {
    const chunks = [];
    let total = 0;
    req.on('data', (chunk) => {
      total += chunk.length;
      if (total > maxBytes) {
        reject(new Error('Payload too large'));
        req.destroy();
        return;
      }
      chunks.push(chunk);
    });
    req.on('end', () => {
      const raw = Buffer.concat(chunks).toString('utf8').trim();
      if (!raw) return resolve({});
      try {
        resolve(JSON.parse(raw));
      } catch {
        reject(new Error('Invalid JSON body'));
      }
    });
    req.on('error', reject);
  });
}

function sendJson(res, status, data) {
  const payload = JSON.stringify(data);
  res.writeHead(status, {
    'Content-Type': 'application/json; charset=utf-8',
    'Cache-Control': 'no-store',
  });
  res.end(payload);
}

function extractBearerToken(req) {
  const auth = String(req.headers.authorization || '');
  if (auth.toLowerCase().startsWith('bearer ')) {
    return auth.slice(7).trim();
  }
  return '';
}

function getClientIp(req) {
  return String(req.socket?.remoteAddress || '');
}

/**
 * AgyPocket LAN HTTP + WebSocket Bridge Server.
 */
export class LanBridgeServer {
  /**
   * @param {{
   *   dataDir: string,
   *   webDir: string,
   *   auth: import('./auth.mjs').AuthManager,
   *   conversations: import('./conversations.mjs').ConversationStore,
   *   preferredPort?: number,
   * }} opts
   */
  constructor({ dataDir, webDir, auth, conversations, usageBridge = null, preferredPort = 18766 }) {
    this.dataDir = dataDir;
    this.webDir = webDir;
    this.auth = auth;
    this.conversations = conversations;
    this.preferredPort = preferredPort;
    this.port = 0;
    this.runtimeFile = path.join(dataDir, 'runtime.json');

    // Hybrid usage monitoring bridge: standalone native engine + coexistence with usage-monitor
    this.usageBridge =
      usageBridge ||
      new UsageBridgeService({
        dataDir: this.dataDir,
        getRuntimeEndpoint: () => this.conversations.getRuntimeServiceEndpoint?.() || null,
        getFallbackStats: () => ({
          activeConversationId: this.conversations.getActiveConversationId(),
          panelConnected: this.isPanelOnline(),
          connectedClientsCount: this.clients.size,
        }),
        getActiveConversationId: () => this.conversations.getActiveConversationId(),
        getRunningConversations: () => this.conversations.getRunningConversations(),
        onSessionsEnriched: () => this._maybeBroadcastUsageSnapshot(true),
      });
    this.lastBroadcastUsageTs = 0;
    this.lastBroadcastUsageSig = '';
    this.lastRunningIdsSig = null;

    /** @type {http.Server | null} */
    this.httpServer = null;
    /** @type {WebSocketServer | null} */
    this.wss = null;

    /** @type {Map<string, { id: string, ws: import('ws').WebSocket, clientName: string, deviceType: string, connectedAt: string, subscribedConvId: string }>} */
    this.clients = new Map();

    /** @type {Array<object>} */
    this.messageQueue = [];
    /** @type {Set<() => void>} */
    this.panelWaiters = new Set();

    // Per-conversation post-delivery startup grace window so sequential queued items for the SAME
    // conversation never collide before the just-injected task fires PreInvocation / flips DB to RUNNING,
    // while NEVER blocking unrelated conversations!
    this.deliveryGraceUntilMs = 0;
    this.deliveryGraceTimer = null;
    /** @type {Map<string, number>} */
    this.convDeliveryGraceUntilMs = new Map();
    /** @type {Map<string, NodeJS.Timeout>} */
    this.convDeliveryGraceTimers = new Map();
    this.lastKnownDesktopBusy = false;
    this.lastFocusedDesktopConvId = '';
    this.lastTaskNotifiedAt = new Map();

    // Desktop aux_pane MCP App live connection state
    this.panelState = {
      connected: false,
      panelId: '',
      canSendMessage: false,
      lastSeenAt: 0,
      hostTheme: '',
    };
    /** @type {Map<string, { lastSeenAt: number, canSendMessage: boolean, owningConvId: string, confirmedConvId: string, createdAtMs: number }>} */
    this.panelInstances = new Map();
    /** @type {Map<string, { dispatchedAtMs: number, targetConvId: string }>} */
    this.recentPanelDispatches = new Map();

    // Simple PIN rate limiting per IP
    /** @type {Map<string, { count: number, resetAt: number }>} */
    this.pinAttempts = new Map();

    // Secure media upload & transcript image registry
    this.media = new MediaManager(dataDir);

    // Local LAN OTA app update manager (whitelist APK/HAP registry + SHA-256)
    this.appUpdater = new AppUpdaterManager(dataDir);

    // Incremental transcript tailer (supports both append & revert/truncate full replace)
    this.tailer = new TranscriptTailer(
      (conversationId, items) => {
        this._broadcastToSubscribers(conversationId, {
          type: 'transcript.append',
          conversationId,
          items,
          timestamp: new Date().toISOString(),
        });
      },
      {
        mediaManager: this.media,
        onReplace: (conversationId) => {
          const fresh = this.conversations.getConversationTranscript(conversationId, {
            limit: 80,
            includeToolResults: false,
            mediaManager: this.media,
          });
          if (fresh?.ok) {
            this._broadcastToSubscribers(conversationId, {
              type: 'transcript.replace',
              conversationId,
              messages: fresh.messages || [],
              runState: fresh.runState || 'RUN_STATE_IDLE',
              totalParsed: fresh.totalParsed || 0,
              hasMore: Boolean(fresh.hasMore),
              timestamp: new Date().toISOString(),
            });
          }
          this._broadcastAll({ type: 'conversations.updated' });
          this._maybeBroadcastUsageSnapshot(true);
        },
      },
    );

    this.heartbeatTimer = setInterval(() => this._checkPanelLiveness(), 5000);
    this.heartbeatTimer.unref?.();

    this.idleWatchTimer = setInterval(() => {
      this._checkQueueIdleWake();
      this._watchDesktopStateChanges();
    }, IDLE_WATCH_INTERVAL_MS);
    this.idleWatchTimer.unref?.();

    this.usagePollTimer = setInterval(() => this._maybeBroadcastUsageSnapshot(), 8000);
    this.usagePollTimer.unref?.();
  }

  async start() {
    this.httpServer = http.createServer((req, res) => {
      this._handleHttp(req, res).catch((err) => {
        if (!res.headersSent) {
          sendJson(res, 500, { ok: false, error: err?.message || 'Internal error' });
        }
      });
    });

    this.wss = new WebSocketServer({ noServer: true });
    this.httpServer.on('upgrade', (req, socket, head) => {
      const url = new URL(req.url || '/', 'http://127.0.0.1');
      if (url.pathname !== '/ws' || !isAllowedLanIp(getClientIp(req))) {
        socket.write('HTTP/1.1 403 Forbidden\r\n\r\n');
        socket.destroy();
        return;
      }
      this.wss.handleUpgrade(req, socket, head, (ws) => {
        this._handleWsConnection(ws, req);
      });
    });

    this.port = await this._listenWithFallback(this.preferredPort, 16);
    this._writeRuntimeFile();
    return { port: this.port };
  }

  _probeLoopbackPort(port) {
    return new Promise((resolve) => {
      const probe = net.createServer();
      probe.unref?.();
      const done = (result) => {
        probe.removeAllListeners();
        resolve(result);
      };
      probe.once('error', (err) => {
        done({ ok: false, err });
      });
      probe.once('listening', () => {
        probe.close(() => done({ ok: true, err: null }));
      });
      try {
        probe.listen({ host: '127.0.0.1', port, exclusive: true });
      } catch (err) {
        done({ ok: false, err });
      }
    });
  }

  async _listenWithFallback(startPort, maxTries) {
    const isPortUnavailable = (err) => err?.code === 'EADDRINUSE' || err?.code === 'EACCES';
    const tries = startPort > 0 ? Math.max(1, maxTries) : 1;

    for (let attempt = 0; attempt < tries; attempt += 1) {
      const port = startPort > 0 ? startPort + attempt : 0;

      // On Windows, binding 0.0.0.0:port can silently succeed even when another process
      // already listens on 127.0.0.1:port, causing loopback calls to hit that process instead.
      // Probe 127.0.0.1:port exclusively first so any loopback conflict triggers port fallback.
      if (port > 0) {
        const probe = await this._probeLoopbackPort(port);
        if (!probe.ok) {
          if (isPortUnavailable(probe.err) && attempt + 1 < tries) {
            continue;
          }
          throw probe.err;
        }
      }

      try {
        const boundPort = await new Promise((resolve, reject) => {
          const onError = (err) => {
            this.httpServer.off('listening', onListening);
            reject(err);
          };
          const onListening = () => {
            this.httpServer.off('error', onError);
            const addr = this.httpServer.address();
            resolve(typeof addr === 'object' && addr ? addr.port : port);
          };
          this.httpServer.once('error', onError);
          this.httpServer.once('listening', onListening);
          this.httpServer.listen({ host: '0.0.0.0', port, exclusive: true });
        });
        return boundPort;
      } catch (err) {
        if (isPortUnavailable(err) && attempt + 1 < tries) {
          continue;
        }
        throw err;
      }
    }

    throw new Error(`Failed to bind LAN bridge port starting at ${startPort}`);
  }

  _writeRuntimeFile() {
    try {
      fs.mkdirSync(this.dataDir, { recursive: true });
      const payload = {
        pid: process.pid,
        port: this.port,
        hookSecret: this.auth.getHookSecret(),
        startedAt: new Date().toISOString(),
        lanInterfaces: listLanInterfaces(),
      };
      fs.writeFileSync(this.runtimeFile, JSON.stringify(payload, null, 2), {
        encoding: 'utf8',
        mode: 0o600,
      });
    } catch {
      // non-fatal
    }
  }

  isPanelOnline() {
    const now = Date.now();
    for (const [pid, info] of this.panelInstances.entries()) {
      if (now - info.lastSeenAt >= PANEL_TTL_MS * 2) {
        this.panelInstances.delete(pid);
      } else if (now - info.lastSeenAt < PANEL_TTL_MS) {
        return true;
      }
    }
    if (!this.panelState.lastSeenAt) return false;
    return now - this.panelState.lastSeenAt < PANEL_TTL_MS;
  }

  hasSendCapablePanel() {
    const now = Date.now();
    for (const info of this.panelInstances.values()) {
      if (info.canSendMessage && now - info.lastSeenAt < PANEL_TTL_MS) {
        return true;
      }
    }
    return this.isPanelOnline() && Boolean(this.panelState.canSendMessage);
  }

  _getOnlineSendPanels() {
    const now = Date.now();
    const out = [];
    for (const [pid, info] of this.panelInstances.entries()) {
      if (now - info.lastSeenAt >= PANEL_TTL_MS * 2) {
        this.panelInstances.delete(pid);
      } else if (info.canSendMessage && now - info.lastSeenAt < PANEL_TTL_MS) {
        out.push([pid, info]);
      }
    }
    return out;
  }

  _touchPanelInstance(panelId, canSendMessage, { owningConvId = '' } = {}) {
    const clean = String(panelId || '').trim();
    if (!clean) return null;
    const now = Date.now();
    const prev = this.panelInstances.get(clean);
    const explicit = String(owningConvId || '').trim();
    const focused = this._getFocusedDesktopConvId();

    if (!prev) {
      const initialConv = explicit || focused || this.conversations.getActiveConversationId() || '';
      const entry = {
        lastSeenAt: now,
        canSendMessage: Boolean(canSendMessage),
        owningConvId: initialConv,
        confirmedConvId: explicit,
        createdAtMs: now,
      };
      this.panelInstances.set(clean, entry);
      return entry;
    }

    const prevConv = prev.owningConvId;
    prev.lastSeenAt = now;
    prev.canSendMessage = Boolean(canSendMessage);
    if (explicit) {
      prev.owningConvId = explicit;
      prev.confirmedConvId = explicit;
    } else if (!prev.confirmedConvId && focused) {
      const onlineSend = this._getOnlineSendPanels();
      if (onlineSend.length <= 1 || now - prev.createdAtMs < 4000 || !prev.owningConvId) {
        prev.owningConvId = focused;
      }
    }
    if (prevConv !== prev.owningConvId) {
      this._recomputeQueueMeta({ broadcastChanges: true });
      this._wakePanelWaiters();
    }
    return prev;
  }

  _isPanelInstanceOnline(panelId) {
    const clean = String(panelId || '').trim();
    if (!clean) return false;
    const info = this.panelInstances.get(clean);
    if (!info) return false;
    return info.canSendMessage && Date.now() - info.lastSeenAt < PANEL_TTL_MS;
  }

  _getPanelOwningConvId(panelId) {
    const clean = String(panelId || '').trim();
    const info = clean ? this.panelInstances.get(clean) : null;
    return String(info?.owningConvId || '').trim();
  }

  _findOnlinePanelForConversation(convId) {
    const target = String(convId || '').trim();
    if (!target) return null;
    const onlineSend = this._getOnlineSendPanels();
    for (const [pid, info] of onlineSend) {
      if (info.owningConvId === target) {
        return { panelId: pid, info };
      }
    }
    // Fallback when panel has no owningConvId yet (e.g. usage-monitor disabled & no prior focus)
    const activeId = this.conversations.getActiveConversationId();
    for (const [pid, info] of onlineSend) {
      if (!info.owningConvId && (!activeId || activeId === target)) {
        return { panelId: pid, info };
      }
    }
    return null;
  }

  _confirmPanelBindingFromHook(convId) {
    const clean = String(convId || '').trim();
    if (!clean) return;
    const now = Date.now();
    for (const [pid, rec] of this.recentPanelDispatches.entries()) {
      if (now - rec.dispatchedAtMs > 8000) {
        this.recentPanelDispatches.delete(pid);
        continue;
      }
      if (!rec.targetConvId || rec.targetConvId === clean) {
        const info = this.panelInstances.get(pid);
        if (info) {
          info.owningConvId = clean;
          info.confirmedConvId = clean;
        }
        this.recentPanelDispatches.delete(pid);
        break;
      }
    }
  }

  _isStrictlyConversationBound(item) {
    if (!item?.conversationId) return false;
    if (item.target === 'new' || item.requestedTarget === 'new') return false;
    return item.requestedTarget !== 'current';
  }

  _canPanelClaimItem(cleanPanelId, item) {
    const pinned = String(item?.approvedPanelId || '').trim();
    if (pinned && pinned !== cleanPanelId) {
      if (this._isPanelInstanceOnline(pinned)) return false;
      // Never let an unrelated panel steal a direct-inject approved item
      if (item.target !== 'new') return false;
    }

    // Creating a new background conversation (`target: 'new'` / manual relay) never pollutes the panel's window
    if (item.target === 'new') {
      return true;
    }

    // User explicitly selected "电脑当前" on mobile -> inject into focused/active panel
    if (item.requestedTarget === 'current' && !this._isStrictlyConversationBound(item)) {
      const onlineSend = this._getOnlineSendPanels();
      if (onlineSend.length > 1) {
        const focused = this._getFocusedDesktopConvId();
        if (focused) {
          const focusedPanel = onlineSend.find(([, inf]) => inf.owningConvId === focused);
          if (focusedPanel && focusedPanel[0] !== cleanPanelId) {
            return false;
          }
        }
      }
      return true;
    }

    // Strict per-window isolation for conversation-bound messages:
    // NEVER allow Window A's panel to mis-inject a message belonging to Conversation B!
    const targetConvId = String(item?.conversationId || '').trim();
    if (!targetConvId) return true;

    const panelInfo = this.panelInstances.get(cleanPanelId);
    const panelConvId = String(panelInfo?.owningConvId || '').trim();
    if (panelConvId) {
      return panelConvId === targetConvId;
    }
    const activeId = this.conversations.getActiveConversationId();
    return !activeId || activeId === targetConvId;
  }

  _getFocusedDesktopConvId() {
    try {
      const snap = this.usageBridge?.readLiveSnapshotRaw?.();
      if (!snap || typeof snap !== 'object') return '';
      const updatedAtMs = Number(snap.updatedAtMs || 0);
      if (updatedAtMs > 0 && Date.now() - updatedAtMs > 60_000) return '';
      return String(snap.activeConversation?.cascadeId || '').trim();
    } catch {
      return '';
    }
  }

  _computeItemWaitReason(item) {
    const settings = this.auth.getSettings();
    if (item.status === 'dispatching') return '';
    if (!settings.autoInjectOnPanel && !item.manualApproved) return 'manual_approval';
    if (settings.waitUntilDesktopIdle && !item.manualApproved && this._isDesktopBusyForItem(item)) {
      return 'desktop_busy';
    }
    if (item.target === 'new') {
      return this.hasSendCapablePanel() || this.conversations.hasConversationService() ? '' : 'panel_offline';
    }
    if (this._isStrictlyConversationBound(item)) {
      return this._findOnlinePanelForConversation(item.conversationId) ? '' : 'target_panel_offline';
    }
    return this.hasSendCapablePanel() ? '' : 'panel_offline';
  }

  _recomputeQueueMeta({ broadcastChanges = false } = {}) {
    let pos = 0;
    for (const item of this.messageQueue) {
      if (item.status === 'queued' || item.status === 'dispatching') {
        pos += 1;
        const prevPos = item.queuePosition || 0;
        const prevReason = item.waitReason || '';
        item.queuePosition = pos;
        item.waitReason = this._computeItemWaitReason(item);
        if (broadcastChanges && (prevPos !== item.queuePosition || prevReason !== item.waitReason)) {
          this._broadcastAll({ type: 'message.delivery', item });
        }
      } else {
        item.queuePosition = 0;
        item.waitReason = '';
      }
    }
  }

  _isInPostDeliveryGrace(targetConvId = '') {
    const now = Date.now();
    const clean = String(targetConvId || '').trim();
    if (clean) {
      const until = this.convDeliveryGraceUntilMs.get(clean) || 0;
      if (until > now) return true;
      if (until > 0) this.convDeliveryGraceUntilMs.delete(clean);
      return false;
    }
    if (this.deliveryGraceUntilMs > now) return true;
    for (const [cid, until] of this.convDeliveryGraceUntilMs.entries()) {
      if (until > now) return true;
      this.convDeliveryGraceUntilMs.delete(cid);
    }
    return false;
  }

  getDesktopBusyState(targetConvId = '') {
    const clean = String(targetConvId || '').trim();
    if (clean) {
      if (this._isInPostDeliveryGrace(clean)) {
        return {
          busy: true,
          runningConversationId: clean,
          runningConversationTitle: '',
          source: 'post_delivery_grace',
        };
      }
      return this.conversations.getConversationBusyState(clean);
    }
    if (this._isInPostDeliveryGrace('')) {
      return {
        busy: true,
        runningConversationId: this.conversations.getActiveConversationId(),
        runningConversationTitle: '',
        source: 'post_delivery_grace',
      };
    }
    return this.conversations.getDesktopBusyState('');
  }

  _isDesktopBusyForItem(item) {
    if (item?.manualApproved) return false;
    if (!this.auth.getSettings().waitUntilDesktopIdle) return false;
    // Spawning a brand-new conversation never collides with an existing conversation's running task
    if (item?.target === 'new' || item?.requestedTarget === 'new') return false;
    const convId = String(item?.conversationId || '').trim();
    const busyState = this.getDesktopBusyState(convId);
    return Boolean(busyState.busy);
  }

  _armPostDeliveryGrace(convId = '') {
    const clean = String(convId || '').trim();
    const until = Date.now() + POST_DELIVERY_GRACE_MS;
    if (clean) {
      this.convDeliveryGraceUntilMs.set(clean, until);
      const prevTimer = this.convDeliveryGraceTimers.get(clean);
      if (prevTimer) clearTimeout(prevTimer);
      const t = setTimeout(() => {
        this.convDeliveryGraceTimers.delete(clean);
        this.convDeliveryGraceUntilMs.delete(clean);
        this._checkQueueIdleWake();
      }, POST_DELIVERY_GRACE_MS + 120);
      t.unref?.();
      this.convDeliveryGraceTimers.set(clean, t);
      return;
    }
    this.deliveryGraceUntilMs = until;
    if (this.deliveryGraceTimer) clearTimeout(this.deliveryGraceTimer);
    this.deliveryGraceTimer = setTimeout(() => {
      this.deliveryGraceTimer = null;
      this._checkQueueIdleWake();
    }, POST_DELIVERY_GRACE_MS + 120);
    this.deliveryGraceTimer.unref?.();
  }

  _clearPostDeliveryGrace(convId = '') {
    const clean = String(convId || '').trim();
    if (clean) {
      this.convDeliveryGraceUntilMs.delete(clean);
      const t = this.convDeliveryGraceTimers.get(clean);
      if (t) {
        clearTimeout(t);
        this.convDeliveryGraceTimers.delete(clean);
      }
      return;
    }
    this.deliveryGraceUntilMs = 0;
    if (this.deliveryGraceTimer) {
      clearTimeout(this.deliveryGraceTimer);
      this.deliveryGraceTimer = null;
    }
    this.convDeliveryGraceUntilMs.clear();
    for (const t of this.convDeliveryGraceTimers.values()) clearTimeout(t);
    this.convDeliveryGraceTimers.clear();
  }

  _checkQueueIdleWake() {
    const hasQueued = this.messageQueue.some((m) => m.status === 'queued');
    if (!hasQueued) {
      this.lastKnownDesktopBusy = false;
      return;
    }

    const busyInfo = this.getDesktopBusyState('');
    const busyNow = Boolean(busyInfo.busy);
    if (this.lastKnownDesktopBusy !== busyNow) {
      this.lastKnownDesktopBusy = busyNow;
      this._broadcastAll({
        type: 'bridge.status',
        status: this.getPublicStatus(),
      });
    }
    this._recomputeQueueMeta({ broadcastChanges: true });

    const settings = this.auth.getSettings();
    const blockedConvs = new Set();
    let shouldWakePanels = false;

    for (const item of this.messageQueue) {
      if (item.status === 'dispatching') {
        if (item.target !== 'new') {
          blockedConvs.add(item.conversationId || '__current__');
        }
        continue;
      }
      if (item.status !== 'queued') continue;

      const convKey = item.conversationId || '__current__';
      if (item.target !== 'new' && blockedConvs.has(convKey)) continue;
      if (!settings.autoInjectOnPanel && !item.manualApproved) {
        if (item.target !== 'new') blockedConvs.add(convKey);
        continue;
      }
      if (this._isDesktopBusyForItem(item)) {
        blockedConvs.add(convKey);
        continue;
      }

      if (item.target === 'new') {
        if (this.hasSendCapablePanel()) {
          shouldWakePanels = true;
        } else if (this.conversations.hasConversationService()) {
          this._dispatchViaConversationService(item).catch(() => {});
        }
      } else if (!this._isStrictlyConversationBound(item)) {
        if (this.hasSendCapablePanel()) {
          shouldWakePanels = true;
        }
      } else if (this._findOnlinePanelForConversation(item.conversationId)) {
        shouldWakePanels = true;
      }
    }

    if (shouldWakePanels) {
      this._wakePanelWaiters();
    }
  }

  _buildRelayTextForBackground(convId, promptBody) {
    if (!convId) return { text: promptBody, relayTitle: '', projectId: '', brief: null };
    const brief = this.conversations.getContinuationBrief(convId);
    if (!brief) return { text: promptBody, relayTitle: '', projectId: '', brief: null };
    const headerLines = [
      `[AgyPocket 智能续接历史对话]`,
      `- 原对话：${brief.title} (conversation://${brief.conversationId})`,
    ];
    if (brief.projectName) {
      headerLines.push(`- 所属项目：${brief.projectName}`);
    }
    if (brief.transcriptPath) {
      headerLines.push(`- 历史记录文件（如需深入回溯可按需读取）：${brief.transcriptPath.replace(/\\/g, '/')}`);
    }
    if (brief.snippet) {
      headerLines.push(`- 最近对话摘要：\n${brief.snippet}`);
    }
    const relayTitle = brief.title ? `续接：${brief.title}`.slice(0, 60) : '';
    return {
      text: `${headerLines.join('\n')}\n\n[用户本次续接消息]\n${promptBody}`,
      relayTitle,
      projectId: brief.projectId || '',
      brief,
    };
  }

  async _dispatchViaConversationService(item) {
    if (item.status !== 'queued') return;
    item.status = 'dispatching';
    item.dispatchedAtMs = Date.now();
    item.waitReason = '';
    this._broadcastAll({ type: 'message.delivery', item });

    let promptToSend = item.text;
    let titleToUse = item.relayTitle || '';
    let projectIdToUse = item.projectId || '';
    if (item.continuationMode !== 'relay' && item.target !== 'new' && item.conversationId) {
      const rel = this._buildRelayTextForBackground(item.conversationId, item.text);
      if (rel.brief) {
        promptToSend = rel.text;
        titleToUse = titleToUse || rel.relayTitle;
        projectIdToUse = projectIdToUse || rel.projectId;
        item.continuationMode = 'relay';
        item.continuedFromId = item.conversationId;
      }
    }

    const created = await this.conversations.createConversation({
      prompt: promptToSend,
      title: titleToUse || undefined,
      projectId: projectIdToUse,
    });
    if (created.ok) {
      item.status = 'delivered';
      item.deliveryChannel = 'conversation_service';
      item.conversationId = created.conversation?.id || item.conversationId;
      item.createdConversationId = created.conversation?.id || '';
      item.deliveredAt = new Date().toISOString();
      item.queuePosition = 0;
      this._armPostDeliveryGrace(created.conversation?.id || '');
      this._recomputeQueueMeta({ broadcastChanges: true });
      this._broadcastAll({ type: 'message.delivery', item });
      this._broadcastAll({ type: 'conversations.updated' });
    } else {
      item.status = 'queued';
      item.dispatchedAtMs = 0;
      this._recomputeQueueMeta({ broadcastChanges: true });
    }
  }

  _checkPanelLiveness() {
    const onlineNow = this.isPanelOnline();
    if (this.panelState.connected !== onlineNow) {
      this.panelState.connected = onlineNow;
      this._recomputeQueueMeta({ broadcastChanges: true });
      this._broadcastAll({
        type: 'bridge.status',
        status: this.getPublicStatus(),
      });
    }
    // Reclaim stale dispatching items if panel closed mid-flight
    const now = Date.now();
    let reclaimed = false;
    for (const item of this.messageQueue) {
      if (item.status === 'dispatching' && item.dispatchedAtMs && now - item.dispatchedAtMs > DISPATCH_LEASE_MS) {
        item.status = 'queued';
        item.dispatchedAtMs = 0;
        reclaimed = true;
      }
    }
    if (reclaimed) {
      this._recomputeQueueMeta({ broadcastChanges: true });
      this._checkQueueIdleWake();
    }
  }

  _watchDesktopStateChanges() {
    try {
      const focused = this._getFocusedDesktopConvId();
      if (focused && focused !== this.lastFocusedDesktopConvId) {
        this.lastFocusedDesktopConvId = focused;
        const onlineSend = this._getOnlineSendPanels();
        if (onlineSend.length === 1) {
          const [, info] = onlineSend[0];
          if (!info.confirmedConvId && info.owningConvId !== focused) {
            info.owningConvId = focused;
            this._recomputeQueueMeta({ broadcastChanges: true });
            this._wakePanelWaiters();
          }
        }
      }
      if (this.clients.size === 0) return;
      const running = this.conversations.getRunningConversations(10);
      const sig = running
        .map((r) => r.id)
        .sort()
        .join(',');
      if (sig !== this.lastRunningIdsSig) {
        const hadPrev = this.lastRunningIdsSig !== null;
        this.lastRunningIdsSig = sig;
        if (hadPrev) {
          this._broadcastAll({ type: 'conversations.updated' });
          this._broadcastAll({
            type: 'bridge.status',
            status: this.getPublicStatus(),
          });
          this._maybeBroadcastUsageSnapshot(true);
        }
      }
    } catch {
      // non-fatal desktop state poll
    }
  }

  _maybeBroadcastUsageSnapshot(force = false) {
    if (this.clients.size === 0) return;
    try {
      const snap = this.usageBridge.getFastLiveSnapshot();
      if (!snap.installed && !force) return;
      const ts = Number(snap.updatedAtMs || 0);
      const sig = `${ts}|${snap.runningCount}|${snap.planTier?.displayLabel || ''}|${(snap.activeSessions || []).map((s) => `${s.cascadeId}:${s.isRunning ? 1 : 0}:${s.usedPct ?? ''}:${s.contextTokens ?? ''}:${s.limitTokens ?? ''}:${s.latestTps ?? ''}`).join(',')}`;
      if (force || (sig && sig !== this.lastBroadcastUsageSig)) {
        this.lastBroadcastUsageTs = ts;
        this.lastBroadcastUsageSig = sig;
        this._broadcastAll({
          type: 'usage.snapshot',
          snapshot: snap,
        });
      }
    } catch {
      // non-fatal telemetry poll failure
    }
  }

  _wakePanelWaiters() {
    const waiters = [...this.panelWaiters];
    this.panelWaiters.clear();
    for (const wake of waiters) {
      try {
        wake();
      } catch {
        // ignore
      }
    }
  }

  _emitTaskCompleted(convId, { projectName = '', terminationReason = 'NO_TOOL_CALL' } = {}) {
    if (!convId) return;
    const now = Date.now();
    const prev = this.lastTaskNotifiedAt.get(convId) || 0;
    if (now - prev < 2500) return;
    this.lastTaskNotifiedAt.set(convId, now);

    let title = '';
    let preview = '';
    try {
      const brief = this.conversations.getContinuationBrief(convId);
      if (brief?.title) title = brief.title;
      const tr = this.conversations.getConversationTranscript(convId, { limit: 12 });
      const lastAssistant = [...(tr?.messages || [])]
        .reverse()
        .find((m) => m.role === 'assistant' && m.text && m.text.trim());
      if (lastAssistant?.text) {
        preview = lastAssistant.text
          .replace(/```[\s\S]*?```/g, '[代码片段]')
          .replace(/\[([^\]]+)\]\((?:file|https?|conversation):\/\/[^)]+\)/g, '$1')
          .replace(/[#>*_`~]/g, '')
          .replace(/\s+/g, ' ')
          .trim()
          .slice(0, 120);
      }
    } catch {
      // non-fatal preview fallback
    }

    this._broadcastAll({
      type: 'task.completed',
      conversationId: convId,
      title: title || `会话 ${convId.slice(0, 8)}`,
      projectName: projectName || this.conversations.meta?.conversations?.[convId]?.projectName || '',
      preview: preview || '电脑端任务已执行完成，点击查看最新回复',
      terminationReason,
      completedAt: new Date().toISOString(),
    });
  }

  getPublicStatus() {
    const settings = this.auth.getSettings();
    const interfaces = listLanInterfaces();
    const ip = getPreferredLanIp(settings.preferredIp);
    const pendingCount = this.messageQueue.filter(
      (m) => m.status === 'queued' || m.status === 'dispatching',
    ).length;
    const queuedCount = this.messageQueue.filter((m) => m.status === 'queued').length;
    const busyInfo = this.getDesktopBusyState();

    const hasConvSvc = this.conversations.hasConversationService();
    return {
      version: '1.2.0',
      port: this.port,
      preferredIp: ip,
      baseUrl: `http://${ip}:${this.port}`,
      interfaces,
      panelConnected: this.isPanelOnline(),
      panelCanSendMessage: this.hasSendCapablePanel(),
      allowMobileSend: settings.allowMobileSend,
      autoInjectOnPanel: settings.autoInjectOnPanel,
      waitUntilDesktopIdle: settings.waitUntilDesktopIdle,
      desktopBusy: Boolean(busyInfo.busy),
      runningConversationId: busyInfo.runningConversationId || '',
      hasConversationService: hasConvSvc,
      backgroundSendReady: hasConvSvc,
      activeConversationId: this.conversations.getActiveConversationId(),
      connectedClients: [...this.clients.values()].map((c) => ({
        id: c.id,
        clientName: c.clientName,
        deviceType: c.deviceType,
        connectedAt: c.connectedAt,
        subscribedConvId: c.subscribedConvId,
      })),
      pendingCount,
      queuedCount,
      usageMonitorInstalled: this.usageBridge.isInstalled(),
      appUpdates: this.appUpdater.listReleases(),
      serverTime: new Date().toISOString(),
    };
  }

  async getDesktopPanelSnapshot({ includeQr = true, panelId = '' } = {}) {
    const status = this.getPublicStatus();
    const accessToken = this.auth.getAccessToken();
    const pairingPin = this.auth.getPairingPin();
    const pairingUrl = `${status.baseUrl}/#token=${encodeURIComponent(accessToken)}`;
    let qrSvg = '';
    if (includeQr) {
      qrSvg = await QRCode.toString(pairingUrl, {
        type: 'svg',
        margin: 1,
        width: 220,
        color: {
          dark: '#0f172a',
          light: '#ffffff',
        },
      });
    }

    const panelOwningConvId =
      this._getPanelOwningConvId(panelId) ||
      this._getFocusedDesktopConvId() ||
      status.activeConversationId ||
      '';
    const panelOwningConvTitle = panelOwningConvId
      ? this.conversations.getContinuationBrief(panelOwningConvId)?.title || ''
      : '';

    return {
      ...status,
      panelOwningConvId,
      panelOwningConvTitle,
      pairingPin,
      pairingUrl,
      qrSvg,
      queue: this.messageQueue.slice(-25).reverse(),
    };
  }

  /**
   * Queue a message (text and/or uploaded images) from mobile.
   * Supports target modes:
   * - `current`: inject into active desktop conversation
   * - `new`: start a new conversation
   * - `continue`: smart continuation (direct inject if conversationId matches active desktop conversation;
   *   otherwise relay-continue in a new conversation with original conversation reference + recent context)
   */
  async enqueueMobileMessage({
    text,
    target = 'current',
    conversationId = '',
    projectId = '',
    mediaIds = [],
    clientName = 'Mobile Web',
    source = 'mobile_web',
  }) {
    const cleanText = String(text || '').trim();
    const rawMediaIds = Array.isArray(mediaIds) ? mediaIds.filter(Boolean).slice(0, 8) : [];
    const resolvedMedia = [];
    for (const mid of rawMediaIds) {
      const rec = this.media.getById(mid);
      if (rec) resolvedMedia.push(rec);
    }

    if (!cleanText && resolvedMedia.length === 0) {
      return { ok: false, error: '消息内容和图片不能同时为空' };
    }
    if (cleanText.length > 16000) {
      return { ok: false, error: '单条消息超过 16000 字上限' };
    }
    if (!this.auth.getSettings().allowMobileSend) {
      return { ok: false, error: '电脑端已暂停接收手机消息（可在 AgyPocket 侧边栏重新开启）' };
    }

    const activeId = this.conversations.getActiveConversationId();
    const focusedDesktopConvId = this._getFocusedDesktopConvId();
    const requestedConvId = String(conversationId || '').trim();
    const requestedTarget =
      target === 'new' ? 'new' : target === 'continue' ? 'continue' : 'current';

    // Always bind to the exact target conversation opened on mobile; NEVER auto-redirect to another
    // active PC window and NEVER silently spawn a new conversation when user wants to continue in-place.
    const normalizedTarget = requestedTarget === 'new' ? 'new' : 'current';
    const continuationMode = normalizedTarget === 'new' ? 'new' : 'direct';
    const continuedFromId = '';

    const targetConvIdForMeta =
      requestedTarget === 'current'
        ? requestedConvId || focusedDesktopConvId || activeId
        : requestedConvId || activeId;
    const targetBrief = targetConvIdForMeta
      ? this.conversations.getContinuationBrief(targetConvIdForMeta)
      : null;
    const conversationTitle = targetBrief?.title || '';

    const baseUserText = cleanText || '请先查看以下图片并回复。';
    const attachments = resolvedMedia.map((rec) => this.media.toPublicAttachment(rec));

    // Compose final prompt delivered to Antigravity Agent
    let promptBody = baseUserText;
    if (resolvedMedia.length > 0) {
      const pathLines = resolvedMedia
        .map((rec) => `- ${rec.filePath.replace(/\\/g, '/')}`)
        .join('\n');
      promptBody = `${baseUserText}\n\n[AgyPocket 手机上传图片，请先使用 read_file 查看以下图片再回答]\n${pathLines}`;
    }

    // Pre-build optional relay prompt ONLY used if the user explicitly clicks "新开续接"
    const relayPack =
      targetConvIdForMeta && normalizedTarget !== 'new'
        ? this._buildRelayTextForBackground(targetConvIdForMeta, promptBody)
        : null;
    const relayText = relayPack?.brief ? relayPack.text : '';
    const relayTitle = relayPack?.relayTitle || '';
    const finalInjectText = promptBody;

    const resolvedProjectId = projectId || targetBrief?.projectId || '';
    const displayText = cleanText || (attachments.length > 0 ? `[图片 ×${attachments.length}]` : '');

    const settings = this.auth.getSettings();
    // Strictly per-conversation busy check: ONLY block when THIS target conversation itself is running!
    // Creating a brand-new conversation (`target === 'new'`) is NEVER blocked by other conversations.
    const busyInfo =
      normalizedTarget === 'new'
        ? { busy: false, runningConversationId: '', runningConversationTitle: '', source: 'idle' }
        : this.getDesktopBusyState(targetConvIdForMeta);

    // Explicit `new` conversation: dispatch immediately via official ConversationService when no send-capable panel is open
    if (
      normalizedTarget === 'new' &&
      !this.hasSendCapablePanel() &&
      settings.autoInjectOnPanel &&
      this.conversations.hasConversationService()
    ) {
      const created = await this.conversations.createConversation({
        prompt: finalInjectText,
        title: undefined,
        projectId: resolvedProjectId,
      });
      if (created.ok) {
        const deliveredItem = {
          id: `msg_${crypto.randomBytes(6).toString('hex')}`,
          text: finalInjectText,
          rawText: promptBody,
          relayText: '',
          displayText,
          target: 'new',
          requestedTarget,
          continuationMode: 'new',
          continuedFromId: '',
          conversationId: created.conversation?.id || '',
          createdConversationId: created.conversation?.id || '',
          conversationTitle: created.conversation?.annotations?.title || '',
          projectId: resolvedProjectId,
          attachments,
          clientName,
          source,
          status: 'delivered',
          waitReason: '',
          queuePosition: 0,
          deliveryChannel: 'conversation_service',
          createdAt: new Date().toISOString(),
          deliveredAt: new Date().toISOString(),
        };
        this._pushQueueItem(deliveredItem);
        this._armPostDeliveryGrace(created.conversation?.id || '');
        this._broadcastAll({ type: 'message.delivery', item: deliveredItem });
        this._broadcastAll({ type: 'conversations.updated' });
        return {
          ok: true,
          item: deliveredItem,
          panelConnected: this.isPanelOnline(),
          backgroundDelivered: true,
        };
      }
    }

    const item = {
      id: `msg_${crypto.randomBytes(6).toString('hex')}`,
      text: finalInjectText,
      rawText: promptBody,
      relayText,
      displayText,
      target: normalizedTarget,
      requestedTarget,
      relayTitle,
      continuationMode,
      continuedFromId,
      conversationId: targetConvIdForMeta,
      conversationTitle,
      projectId: resolvedProjectId,
      attachments,
      clientName,
      source,
      status: 'queued',
      waitReason: '',
      queuePosition: 0,
      manualApproved: false,
      approvedPanelId: '',
      dispatchedPanelId: '',
      deliveryChannel: 'mcp_app_send_message',
      createdAt: new Date().toISOString(),
      dispatchedAtMs: 0,
      deliveredAt: '',
      error: '',
    };

    item.waitReason = this._computeItemWaitReason(item);
    this._pushQueueItem(item);
    this._recomputeQueueMeta({ broadcastChanges: false });
    this._broadcastAll({ type: 'message.queued', item });
    this._wakePanelWaiters();

    return {
      ok: true,
      item,
      panelConnected: this.isPanelOnline(),
      desktopBusy: Boolean(busyInfo.busy),
      autoInjectOnPanel: settings.autoInjectOnPanel,
      waitUntilDesktopIdle: settings.waitUntilDesktopIdle,
    };
  }

  _pushQueueItem(item) {
    this.messageQueue.push(item);
    if (this.messageQueue.length > MAX_QUEUE_HISTORY) {
      this.messageQueue.splice(0, this.messageQueue.length - MAX_QUEUE_HISTORY);
    }
  }

  /**
   * Called by the Antigravity aux_pane MCP App via app-only tool `pocket_poll_queue`.
   * Long-polls up to `waitMs` and returns immediately when messages are ready to inject.
   */
  async waitForPanelWork({ panelId = 'default', waitMs = 12000, canSendMessage = false, hostTheme = '', owningConvId = '' }) {
    const cleanPanelId = String(panelId || 'default').trim() || 'default';
    const wasOnline = this.isPanelOnline();
    this.panelState.panelId = cleanPanelId;
    this.panelState.canSendMessage = Boolean(canSendMessage);
    this.panelState.lastSeenAt = Date.now();
    this.panelState.connected = true;
    if (hostTheme) this.panelState.hostTheme = hostTheme;
    this._touchPanelInstance(cleanPanelId, canSendMessage, { owningConvId });

    if (!wasOnline) {
      this._recomputeQueueMeta({ broadcastChanges: true });
      this._broadcastAll({
        type: 'bridge.status',
        status: this.getPublicStatus(),
      });
    }

    const claimItem = (item) => {
      item.status = 'dispatching';
      item.dispatchedAtMs = Date.now();
      item.dispatchedPanelId = cleanPanelId;
      item.waitReason = '';
      if (item.target !== 'new') {
        this.recentPanelDispatches.set(cleanPanelId, {
          dispatchedAtMs: Date.now(),
          targetConvId: item.conversationId || '',
        });
      }
      this._broadcastAll({ type: 'message.delivery', item });
      return {
        id: item.id,
        text: item.text,
        displayText: item.displayText || item.text,
        target: item.target,
        continuationMode: item.continuationMode || 'direct',
        conversationId: item.conversationId || '',
        conversationTitle: item.conversationTitle || '',
        attachments: item.attachments || [],
        clientName: item.clientName,
        source: item.source,
        createdAt: item.createdAt,
      };
    };

    const claimReady = () => {
      if (!canSendMessage) return [];
      const settings = this.auth.getSettings();
      const autoInject = settings.autoInjectOnPanel;
      const waitIdle = settings.waitUntilDesktopIdle;

      // Never claim a second item on this SAME panel while it already has one mid-flight
      if (this.messageQueue.some((m) => m.status === 'dispatching' && m.dispatchedPanelId === cleanPanelId)) {
        return [];
      }

      const dispatchingConvs = new Set(
        this.messageQueue
          .filter((m) => m.status === 'dispatching' && m.target !== 'new')
          .map((m) => m.conversationId || '__current__'),
      );

      // Pass 1: Manually approved ("立即注入" / "新开续接") items jump the busy wait
      // and route STRICTLY to the owning/approved panel (never stolen by another window)
      for (const item of this.messageQueue) {
        if (item.status !== 'queued' || !item.manualApproved) continue;
        if (!this._canPanelClaimItem(cleanPanelId, item)) continue;
        const payload = claimItem(item);
        this._recomputeQueueMeta({ broadcastChanges: false });
        return [payload];
      }

      // Pass 2: Per-conversation FIFO auto-injection (Conversation A being busy NEVER blocks idle Conversation B!)
      const blockedConvs = new Set(dispatchingConvs);
      for (const item of this.messageQueue) {
        if (item.status !== 'queued') continue;
        const convKey = item.conversationId || '__current__';
        if (item.target !== 'new' && blockedConvs.has(convKey)) continue;
        if (!autoInject && !item.manualApproved) {
          if (item.target !== 'new') blockedConvs.add(convKey);
          continue;
        }
        if (waitIdle && !item.manualApproved && this._isDesktopBusyForItem(item)) {
          blockedConvs.add(convKey);
          continue;
        }
        if (!this._canPanelClaimItem(cleanPanelId, item)) {
          continue;
        }
        const payload = claimItem(item);
        this._recomputeQueueMeta({ broadcastChanges: false });
        return [payload];
      }
      return [];
    };

    const buildPanelMeta = () => {
      const panelOwningConvId =
        this._getPanelOwningConvId(cleanPanelId) ||
        this._getFocusedDesktopConvId() ||
        this.conversations.getActiveConversationId() ||
        '';
      const panelOwningConvTitle = panelOwningConvId
        ? this.conversations.getContinuationBrief(panelOwningConvId)?.title || ''
        : '';
      return { panelOwningConvId, panelOwningConvTitle };
    };

    let toDeliver = claimReady();
    if (toDeliver.length > 0) {
      return {
        toDeliver,
        ...buildPanelMeta(),
        status: this.getPublicStatus(),
        queue: this.messageQueue.slice(-25).reverse(),
      };
    }

    const boundedWait = Math.min(Math.max(Number(waitMs) || 10000, 1000), 20000);
    await new Promise((resolve) => {
      const done = () => {
        clearTimeout(timer);
        this.panelWaiters.delete(done);
        resolve();
      };
      const timer = setTimeout(done, boundedWait);
      this.panelWaiters.add(done);
    });

    this._touchPanelInstance(cleanPanelId, canSendMessage, { owningConvId });
    this.panelState.lastSeenAt = Date.now();
    toDeliver = claimReady();
    return {
      toDeliver,
      ...buildPanelMeta(),
      status: this.getPublicStatus(),
      queue: this.messageQueue.slice(-25).reverse(),
    };
  }

  ackPanelMessage({ id, ok, error = '', createdConversationId = '' }) {
    const item = this.messageQueue.find((m) => m.id === id);
    if (!item) return { ok: false, error: 'Message not found' };

    item.status = ok ? 'delivered' : 'failed';
    item.deliveredAt = new Date().toISOString();
    item.error = ok ? '' : String(error || 'Delivery failed');
    item.waitReason = '';
    item.queuePosition = 0;
    if (createdConversationId) {
      item.createdConversationId = createdConversationId;
    }

    // Hold a short per-conversation startup grace window after successful injection so the next queued task
    // FOR THIS SAME CONVERSATION waits until it begins and finishes (without blocking unrelated conversations!)
    if (ok && this.auth.getSettings().waitUntilDesktopIdle) {
      const graceConvId = createdConversationId || (item.target === 'new' ? '' : item.conversationId || '');
      if (graceConvId) {
        this._armPostDeliveryGrace(graceConvId);
      }
    }

    this._recomputeQueueMeta({ broadcastChanges: true });
    this._broadcastAll({ type: 'message.delivery', item });
    if (ok && createdConversationId) {
      this._broadcastAll({ type: 'conversations.updated' });
    }
    this._checkQueueIdleWake();
    return { ok: true, item };
  }

  approveQueuedMessage(id, { panelId = '', canSendMessage = true, forceRelay = false } = {}) {
    const item = this.messageQueue.find((m) => m.id === id);
    if (!item) return { ok: false, error: 'Message not found' };
    const cleanPanelId = String(panelId || '').trim();
    if (cleanPanelId) {
      this._touchPanelInstance(cleanPanelId, canSendMessage);
    }
    if (item.status === 'failed' || item.status === 'queued') {
      // Strictly forbid mis-injecting Conversation B's message into Conversation A's window!
      if (!forceRelay && this._isStrictlyConversationBound(item) && cleanPanelId) {
        const panelOwningConvId = this._getPanelOwningConvId(cleanPanelId);
        if (panelOwningConvId && panelOwningConvId !== item.conversationId) {
          return {
            ok: false,
            code: 'window_mismatch',
            error: `当前面板窗口与目标会话「${item.conversationTitle || item.conversationId.slice(0, 8)}」不一致，已拦截防误注入！请切到目标会话并打开 AgyPocket 面板即可原位注入，或点「新开续接」。`,
          };
        }
      }

      item.status = 'queued';
      item.manualApproved = true;
      item.approvedPanelId = cleanPanelId && canSendMessage ? cleanPanelId : '';
      item.waitReason = '';
      item.error = '';

      if (forceRelay) {
        item.target = 'new';
        item.continuationMode = 'relay';
        if (item.relayText) {
          item.text = item.relayText;
          item.continuedFromId = item.conversationId || item.continuedFromId;
        } else if (item.conversationId) {
          const rel = this._buildRelayTextForBackground(item.conversationId, item.rawText || item.text);
          if (rel.brief) {
            item.text = rel.text;
            item.relayText = rel.text;
            item.continuedFromId = item.conversationId;
          }
        }
      } else if (item.requestedTarget !== 'new') {
        item.target = 'current';
        item.continuationMode = 'direct';
        item.continuedFromId = '';
        if (item.rawText) {
          item.text = item.rawText;
        }
      }

      this._recomputeQueueMeta({ broadcastChanges: true });
      this._broadcastAll({ type: 'message.delivery', item });
      if (forceRelay && !this.hasSendCapablePanel() && this.conversations.hasConversationService()) {
        this._dispatchViaConversationService(item).catch(() => {});
      } else {
        this._wakePanelWaiters();
      }
      return { ok: true, item };
    }
    return { ok: false, error: `Message already ${item.status}` };
  }

  cancelQueuedMessage(id) {
    const item = this.messageQueue.find((m) => m.id === id);
    if (!item) return { ok: false, error: 'Message not found' };
    if (item.status === 'queued' || item.status === 'dispatching') {
      item.status = 'cancelled';
      item.waitReason = '';
      item.queuePosition = 0;
      item.error = 'Cancelled on desktop';
      this._recomputeQueueMeta({ broadcastChanges: true });
      this._broadcastAll({ type: 'message.delivery', item });
      this._checkQueueIdleWake();
      return { ok: true, item };
    }
    return { ok: false, error: `Cannot cancel message in state ${item.status}` };
  }

  rotateCredentialsAndKickClients() {
    const rotated = this.auth.rotateCredentials();
    for (const client of this.clients.values()) {
      try {
        client.ws.send(JSON.stringify({ type: 'auth.revoked', reason: 'Credentials rotated on desktop' }));
        client.ws.close(4003, 'Credentials rotated');
      } catch {
        // ignore
      }
    }
    this.clients.clear();
    this._wakePanelWaiters();
    return rotated;
  }

  _broadcastAll(payload) {
    const msg = JSON.stringify(payload);
    for (const client of this.clients.values()) {
      if (client.ws.readyState === 1) {
        try {
          client.ws.send(msg);
        } catch {
          // ignore
        }
      }
    }
  }

  _broadcastToSubscribers(conversationId, payload) {
    const msg = JSON.stringify(payload);
    for (const client of this.clients.values()) {
      if (client.ws.readyState === 1 && client.subscribedConvId === conversationId) {
        try {
          client.ws.send(msg);
        } catch {
          // ignore
        }
      }
    }
  }

  _handleWsConnection(ws, req) {
    const clientId = `cli_${crypto.randomBytes(6).toString('hex')}`;
    let authenticated = false;

    const authTimeout = setTimeout(() => {
      if (!authenticated) {
        try {
          ws.close(4001, 'Auth timeout');
        } catch {
          // ignore
        }
      }
    }, 6000);

    const emitToClient = (obj) => {
      if (ws.readyState === 1) {
        try {
          ws.send(JSON.stringify(obj));
        } catch {
          // ignore
        }
      }
    };

    ws.on('message', async (rawBuf) => {
      let msg = null;
      try {
        msg = JSON.parse(rawBuf.toString('utf8'));
      } catch {
        emitToClient({ type: 'error', error: 'Invalid JSON frame' });
        return;
      }

      if (!authenticated) {
        if (msg?.type !== 'auth' || !this.auth.verifyAccessToken(String(msg.token || ''))) {
          emitToClient({ type: 'auth.error', error: '配对凭证无效或已重置，请重新扫码或输入配对码' });
          ws.close(4001, 'Unauthorized');
          return;
        }
        authenticated = true;
        clearTimeout(authTimeout);
        const clientRec = {
          id: clientId,
          ws,
          clientName: String(msg.clientName || 'Mobile Browser').slice(0, 48),
          deviceType: String(msg.deviceType || 'mobile-web').slice(0, 24),
          connectedAt: new Date().toISOString(),
          subscribedConvId: '',
        };
        this.clients.set(clientId, clientRec);
        emitToClient({
          type: 'auth.ok',
          clientId,
          status: this.getPublicStatus(),
          usageSnapshot: this.usageBridge.getFastLiveSnapshot(),
        });
        this._wakePanelWaiters();
        return;
      }

      const clientRec = this.clients.get(clientId);
      if (!clientRec) return;

      switch (msg.type) {
        case 'ping':
          emitToClient({ type: 'pong', ts: Date.now() });
          break;

        case 'usage.refresh': {
          const fast = this.usageBridge.getFastLiveSnapshot();
          emitToClient({
            type: 'usage.snapshot',
            snapshot: fast,
          });
          const needsEnrich =
            !fast.quotas ||
            (fast.activeSessions || []).some((s) => s.usedPct == null || s.limitTokens == null);
          if (needsEnrich && this.usageBridge.isInstalled()) {
            this.usageBridge
              .getQuotaSnapshot({ force: false })
              .then((fresh) => {
                if (fresh?.ok) {
                  emitToClient({ type: 'usage.snapshot', snapshot: fresh });
                }
              })
              .catch(() => {});
          }
          break;
        }

        case 'subscribe': {
          const nextId = String(msg.conversationId || '').trim();
          if (clientRec.subscribedConvId && clientRec.subscribedConvId !== nextId) {
            this.tailer.unsubscribe(clientRec.subscribedConvId);
          }
          clientRec.subscribedConvId = nextId;
          if (nextId) {
            const tPath = this.conversations.resolveTranscriptPath(nextId);
            this.tailer.subscribe(nextId, tPath);
          }
          emitToClient({ type: 'subscribed', conversationId: nextId });
          break;
        }

        case 'unsubscribe': {
          if (clientRec.subscribedConvId) {
            this.tailer.unsubscribe(clientRec.subscribedConvId);
            clientRec.subscribedConvId = '';
          }
          break;
        }

        case 'chat.send': {
          const res = await this.enqueueMobileMessage({
            text: msg.text,
            target: msg.target,
            conversationId: msg.conversationId || clientRec.subscribedConvId,
            projectId: msg.projectId || '',
            mediaIds: msg.mediaIds || [],
            clientName: msg.clientName || clientRec.clientName,
            source: msg.inputSource || 'mobile_web_ws',
          });
          emitToClient({ type: 'chat.send.ack', requestId: msg.requestId || '', ...res });
          break;
        }

        default:
          emitToClient({ type: 'error', error: `Unknown message type: ${msg.type}` });
      }
    });

    ws.on('close', () => {
      clearTimeout(authTimeout);
      const clientRec = this.clients.get(clientId);
      if (clientRec?.subscribedConvId) {
        this.tailer.unsubscribe(clientRec.subscribedConvId);
      }
      this.clients.delete(clientId);
      this._wakePanelWaiters();
    });
  }

  async _handleHttp(req, res) {
    const clientIp = getClientIp(req);
    if (!isAllowedLanIp(clientIp)) {
      sendJson(res, 403, { ok: false, error: 'LAN access only' });
      return;
    }

    const url = new URL(req.url || '/', 'http://127.0.0.1');
    const pathname = url.pathname;

    // 1. Internal loopback-only hook endpoint
    if (req.method === 'POST' && pathname === '/internal/hook') {
      const normalizedIp = clientIp.replace(/^::ffff:/, '');
      if (normalizedIp !== '127.0.0.1' && normalizedIp !== '::1') {
        sendJson(res, 403, { ok: false, error: 'Loopback only' });
        return;
      }
      const secret = String(req.headers['x-agypocket-hook-secret'] || '');
      if (!this.auth.verifyHookSecret(secret)) {
        sendJson(res, 401, { ok: false, error: 'Invalid hook secret' });
        return;
      }
      const body = await readJsonBody(req);
      const endpointRes = this.conversations.updateRuntimeServiceEndpoint({
        lsAddress: body.lsAddress,
        csrfToken: body.csrfToken,
      });
      const meta = this.conversations.ingestHookEvent(body);
      let stopHookOutput = null;

      if (meta) {
        this.tailer.nudge(meta.conversationId);
        if (meta.lastHookEvent === 'PreInvocation' || meta.lastHookEvent === 'PostToolUse') {
          this._clearPostDeliveryGrace(meta.conversationId);
          this._confirmPanelBindingFromHook(meta.conversationId);
          this.lastKnownDesktopBusy = true;
          this._recomputeQueueMeta({ broadcastChanges: true });
        } else if (meta.lastHookEvent === 'Stop') {
          const fullyIdle = body.fullyIdle !== false;
          const userCanceled = String(body.terminationReason || '').toUpperCase() === 'USER_CANCELED';

          // Guaranteed 100%-exact in-place continuation: whenever THIS exact conversation finishes its
          // running task and does NOT have its own matching side panel open (even if another window A
          // has an AgyPocket panel open!), hand its own queued message directly to Antigravity's Stop hook!
          const settings = this.auth.getSettings();
          const hasMatchingPanel = Boolean(this._findOnlinePanelForConversation(meta.conversationId));
          if (fullyIdle && !userCanceled && !hasMatchingPanel && settings.autoInjectOnPanel) {
            const targetItem = this.messageQueue.find(
              (m) =>
                m.status === 'queued' &&
                m.requestedTarget !== 'new' &&
                m.target !== 'new' &&
                (settings.autoInjectOnPanel || m.manualApproved) &&
                (!m.conversationId || m.conversationId === meta.conversationId),
            );
            if (targetItem) {
              targetItem.status = 'delivered';
              targetItem.target = 'current';
              targetItem.continuationMode = 'direct';
              if (targetItem.rawText) targetItem.text = targetItem.rawText;
              targetItem.deliveryChannel = 'stop_hook_continue';
              targetItem.deliveredAt = new Date().toISOString();
              targetItem.waitReason = '';
              targetItem.queuePosition = 0;
              this._clearPostDeliveryGrace(meta.conversationId);
              // Keep conversation marked running since Stop hook will immediately resume this turn
              meta.runState = 'RUN_STATE_RUNNING';
              meta.lastRunningAtMs = Date.now();
              this._recomputeQueueMeta({ broadcastChanges: true });
              this._broadcastAll({ type: 'message.delivery', item: targetItem });
              stopHookOutput = {
                decision: 'continue',
                reason: `[AgyPocket 手机排队消息，请直接执行以下用户请求]\n${targetItem.rawText || targetItem.text}`,
              };
            }
          }

          if (!stopHookOutput && fullyIdle) {
            // Only clear grace window for THIS finished conversation; other running conversations remain unaffected
            this._clearPostDeliveryGrace(meta.conversationId);
            this._recomputeQueueMeta({ broadcastChanges: true });
            this._checkQueueIdleWake();
            this._wakePanelWaiters();
            if (!userCanceled) {
              this._emitTaskCompleted(meta.conversationId, {
                projectName: meta.projectName,
                terminationReason: body.terminationReason || 'NO_TOOL_CALL',
              });
            }
          }
        } else if (endpointRes.changed) {
          this._recomputeQueueMeta({ broadcastChanges: true });
          this._checkQueueIdleWake();
        }

        this._broadcastAll({
          type: 'conversation.status',
          conversationId: meta.conversationId,
          runState: meta.runState,
          hookEventName: meta.lastHookEvent,
          projectName: meta.projectName,
          workspacePaths: meta.workspacePaths,
          updatedAt: meta.updatedAt,
        });
        this._broadcastAll({
          type: 'bridge.status',
          status: this.getPublicStatus(),
        });
        if (meta.lastHookEvent === 'SessionStart' || meta.lastHookEvent === 'Stop') {
          this._broadcastAll({ type: 'conversations.updated' });
        }
      } else if (endpointRes.changed) {
        this._recomputeQueueMeta({ broadcastChanges: true });
        this._checkQueueIdleWake();
        this._broadcastAll({
          type: 'bridge.status',
          status: this.getPublicStatus(),
        });
      }
      sendJson(res, 200, stopHookOutput ? { ok: true, stopHookOutput } : { ok: true });
      return;
    }

    // 1.5 Internal loopback-only local APK/HAP LAN OTA publish endpoint
    if (req.method === 'POST' && pathname === '/internal/app-update/publish') {
      const normalizedIp = clientIp.replace(/^::ffff:/, '');
      if (normalizedIp !== '127.0.0.1' && normalizedIp !== '::1') {
        sendJson(res, 403, { ok: false, error: 'Loopback only' });
        return;
      }
      const secret = String(req.headers['x-agypocket-hook-secret'] || '');
      if (!this.auth.verifyHookSecret(secret)) {
        sendJson(res, 401, { ok: false, error: 'Invalid hook secret' });
        return;
      }
      const body = await readJsonBody(req);
      const published = await this.appUpdater.publishRelease(body);
      if (!published.ok) {
        sendJson(res, 400, published);
        return;
      }
      this._broadcastAll({
        type: 'app.update.available',
        release: published.release,
        timestamp: new Date().toISOString(),
      });
      this._broadcastAll({
        type: 'bridge.status',
        status: this.getPublicStatus(),
      });
      this._wakePanelWaiters();
      sendJson(res, 200, published);
      return;
    }

    // 2. Public health & pairing routes
    if (req.method === 'GET' && pathname === '/api/health') {
      sendJson(res, 200, {
        ok: true,
        name: 'AgyPocket',
        version: '1.2.0',
        requiresAuth: true,
        capabilities: {
          usageMonitor: true,
          scheme3Web: true,
          idleAwareQueue: true,
          backgroundDirectSend: true,
          taskNotifications: true,
          lanAppUpdate: true,
        },
      });
      return;
    }

    if (req.method === 'POST' && pathname === '/api/pair') {
      const now = Date.now();
      const rec = this.pinAttempts.get(clientIp) || { count: 0, resetAt: now + 60_000 };
      if (now > rec.resetAt) {
        rec.count = 0;
        rec.resetAt = now + 60_000;
      }
      if (rec.count >= 8) {
        sendJson(res, 429, { ok: false, error: '尝试次数过多，请 1 分钟后再试' });
        return;
      }

      const body = await readJsonBody(req);
      const token = this.auth.exchangePinForToken(body.pin);
      if (!token) {
        rec.count += 1;
        this.pinAttempts.set(clientIp, rec);
        sendJson(res, 401, { ok: false, error: '6 位配对码不正确，请核对电脑端 AgyPocket 侧边栏' });
        return;
      }
      this.pinAttempts.delete(clientIp);
      sendJson(res, 200, {
        ok: true,
        token,
        serverName: 'AgyPocket',
      });
      return;
    }

    // 3. Static Mobile Web Verification App (no secrets served here)
    if (req.method === 'GET' && (pathname === '/' || pathname === '/index.html')) {
      this._serveStaticFile(res, path.join(this.webDir, 'mobile-app.html'), 'text/html; charset=utf-8');
      return;
    }
    if (req.method === 'GET' && pathname === '/manifest.json') {
      sendJson(res, 200, {
        name: 'AgyPocket 掌上反重力',
        short_name: 'AgyPocket',
        start_url: '/',
        display: 'standalone',
        background_color: '#0b1220',
        theme_color: '#0f766e',
      });
      return;
    }

    // 4. Authenticated Mobile API routes
    if (pathname.startsWith('/api/')) {
      const token = extractBearerToken(req);
      if (!this.auth.verifyAccessToken(token)) {
        sendJson(res, 401, { ok: false, error: 'Unauthorized: invalid or expired pairing token' });
        return;
      }

      if (req.method === 'GET' && pathname === '/api/status') {
        sendJson(res, 200, { ok: true, ...this.getPublicStatus() });
        return;
      }

      if (req.method === 'GET' && pathname === '/api/conversations') {
        const projectId = url.searchParams.get('projectId') || '';
        const limit = Number(url.searchParams.get('limit') || 50);
        const data = await this.conversations.listConversations({ projectId, limit });
        sendJson(res, 200, { ok: true, ...data });
        return;
      }

      if (req.method === 'POST' && pathname === '/api/media/upload') {
        const contentType = String(req.headers['content-type'] || '').toLowerCase();
        let saveRes;
        if (contentType.startsWith('image/')) {
          const rawBuf = await readRawBody(req, MAX_MEDIA_UPLOAD_BYTES);
          const rawHeaderName = String(req.headers['x-file-name'] || '');
          let decodedName = rawHeaderName;
          try {
            decodedName = decodeURIComponent(rawHeaderName);
          } catch {
            // keep raw
          }
          saveRes = this.media.saveUpload({
            buffer: rawBuf,
            mimeType: contentType,
            filename: decodedName,
          });
        } else {
          const body = await readJsonBody(req, 22 * 1024 * 1024);
          const b64 = String(body.data || '').replace(/^data:[^;]+;base64,/i, '');
          const buf = Buffer.from(b64, 'base64');
          saveRes = this.media.saveUpload({
            buffer: buf,
            mimeType: body.mimeType || 'image/jpeg',
            filename: body.filename || '',
          });
        }
        sendJson(res, saveRes.ok ? 200 : 400, saveRes.ok ? { ok: true, media: saveRes.media } : saveRes);
        return;
      }

      const mediaMatch = pathname.match(/^\/api\/media\/([^/]+)$/);
      if (req.method === 'GET' && mediaMatch) {
        const mediaId = decodeURIComponent(mediaMatch[1]);
        const rec = this.media.getById(mediaId);
        if (!rec) {
          sendJson(res, 404, { ok: false, error: 'Media not found' });
          return;
        }
        const st = fs.statSync(rec.filePath);
        const etag = `"${rec.id}-${st.size}-${Math.floor(st.mtimeMs)}"`;
        if (req.headers['if-none-match'] === etag) {
          res.writeHead(304, { ETag: etag, 'Cache-Control': 'private, max-age=3600' });
          res.end();
          return;
        }
        res.writeHead(200, {
          'Content-Type': rec.mimeType,
          'Content-Length': st.size,
          ETag: etag,
          'Cache-Control': 'private, max-age=3600',
        });
        fs.createReadStream(rec.filePath).pipe(res);
        return;
      }

      const msgMatch = pathname.match(/^\/api\/conversations\/([^/]+)\/messages$/);
      if (req.method === 'GET' && msgMatch) {
        const convId = decodeURIComponent(msgMatch[1]);
        const limit = Number(url.searchParams.get('limit') || 80);
        const includeToolResults = url.searchParams.get('includeToolResults') === '1';
        const data = this.conversations.getConversationTranscript(convId, {
          limit,
          includeToolResults,
          mediaManager: this.media,
        });
        sendJson(res, data.ok ? 200 : 400, data);
        return;
      }

      if (req.method === 'POST' && pathname === '/api/messages/send') {
        const body = await readJsonBody(req);
        const result = await this.enqueueMobileMessage({
          text: body.text,
          target: body.target,
          conversationId: body.conversationId,
          projectId: body.projectId,
          mediaIds: body.mediaIds,
          clientName: body.clientName || 'Mobile Web',
          source: body.inputSource || 'mobile_web_http',
        });
        sendJson(res, result.ok ? 200 : 400, result);
        return;
      }

      if (req.method === 'GET' && pathname === '/api/queue') {
        sendJson(res, 200, {
          ok: true,
          queue: this.messageQueue.slice(-30).reverse(),
        });
        return;
      }

      if (req.method === 'GET' && pathname === '/api/usage/overview') {
        const range = url.searchParams.get('range') || '7d';
        const sessionId = url.searchParams.get('sessionId') || '';
        const force = url.searchParams.get('force') === '1';
        const data = await this.usageBridge.getOverview({ range, sessionId, force });
        sendJson(res, 200, data);
        return;
      }

      if (req.method === 'GET' && pathname === '/api/usage/quota') {
        const force = url.searchParams.get('force') === '1';
        const data = await this.usageBridge.getQuotaSnapshot({ force });
        sendJson(res, 200, data);
        return;
      }

      if (req.method === 'GET' && pathname === '/api/app/update/check') {
        const result = this.appUpdater.checkForUpdate({
          platform: url.searchParams.get('platform') || 'android',
          appId: url.searchParams.get('appId') || '',
          abi: url.searchParams.get('abi') || '',
          supportedAbis: url.searchParams.get('supportedAbis') || '',
          versionCode: url.searchParams.get('versionCode') || '0',
          versionName: url.searchParams.get('versionName') || '',
          buildId: url.searchParams.get('buildId') || '',
        });
        sendJson(res, 200, result);
        return;
      }

      const appDlMatch = pathname.match(/^\/api\/app\/update\/download\/([^/]+)$/);
      if (req.method === 'GET' && appDlMatch) {
        const releaseId = decodeURIComponent(appDlMatch[1]);
        const rec = this.appUpdater.getDownloadRecord(releaseId);
        if (!rec) {
          sendJson(res, 404, { ok: false, error: 'Update package not found' });
          return;
        }
        const etag = `"${rec.releaseId}-${rec.sha256.slice(0, 12)}"`;
        const rangeHeader = String(req.headers.range || '').trim();
        const rangeMatch = rangeHeader.match(/^bytes=(\d+)-(\d*)$/);
        const baseHeaders = {
          'Content-Type': rec.mimeType,
          'Content-Disposition': `attachment; filename="${rec.filename}"`,
          'Accept-Ranges': 'bytes',
          'X-Content-SHA256': rec.sha256,
          ETag: etag,
          'Cache-Control': 'no-store',
        };
        if (rangeMatch) {
          const start = Number.parseInt(rangeMatch[1], 10);
          const end = rangeMatch[2] ? Math.min(Number.parseInt(rangeMatch[2], 10), rec.sizeBytes - 1) : rec.sizeBytes - 1;
          if (Number.isNaN(start) || start >= rec.sizeBytes || end < start) {
            res.writeHead(416, { 'Content-Range': `bytes */${rec.sizeBytes}` });
            res.end();
            return;
          }
          res.writeHead(206, {
            ...baseHeaders,
            'Content-Range': `bytes ${start}-${end}/${rec.sizeBytes}`,
            'Content-Length': end - start + 1,
          });
          fs.createReadStream(rec.filePath, { start, end }).pipe(res);
          return;
        }
        res.writeHead(200, {
          ...baseHeaders,
          'Content-Length': rec.sizeBytes,
        });
        fs.createReadStream(rec.filePath).pipe(res);
        return;
      }

      sendJson(res, 404, { ok: false, error: 'API route not found' });
      return;
    }

    sendJson(res, 404, { ok: false, error: 'Not found' });
  }

  _serveStaticFile(res, filePath, contentType) {
    if (!fs.existsSync(filePath)) {
      sendJson(res, 404, { ok: false, error: 'Asset not found' });
      return;
    }
    const content = fs.readFileSync(filePath);
    res.writeHead(200, {
      'Content-Type': contentType,
      'Cache-Control': 'no-cache',
    });
    res.end(content);
  }

  async close() {
    clearInterval(this.heartbeatTimer);
    clearInterval(this.idleWatchTimer);
    clearInterval(this.usagePollTimer);
    this._clearPostDeliveryGrace();
    this.usageBridge.flush?.();
    this.tailer.close();
    this._wakePanelWaiters();
    for (const c of this.clients.values()) {
      try {
        c.ws.close(1001, 'Server shutting down');
      } catch {
        // ignore
      }
    }
    this.clients.clear();
    if (this.wss) {
      await new Promise((r) => this.wss.close(() => r()));
    }
    if (this.httpServer) {
      await new Promise((r) => this.httpServer.close(() => r()));
    }
    try {
      if (fs.existsSync(this.runtimeFile)) {
        const cur = JSON.parse(fs.readFileSync(this.runtimeFile, 'utf8'));
        if (cur?.pid === process.pid) fs.unlinkSync(this.runtimeFile);
      }
    } catch {
      // ignore
    }
  }
}
