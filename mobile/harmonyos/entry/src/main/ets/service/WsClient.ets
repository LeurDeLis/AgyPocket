import { buffer } from '@kit.ArkTS';
import { BusinessError } from '@kit.BasicServicesKit';
import { webSocket } from '@kit.NetworkKit';
import {
  BridgeStatus,
  DeliveryItem,
  JsonMap,
  ProtocolParsers,
  TaskCompletedBanner,
  TranscriptMessage,
  UsageLiveSnapshot,
  jsonArr,
  jsonObj,
  jsonStr,
  parseJsonObject,
} from '../model/Models';
import { PairingUrlParser } from './PairingUrlParser';

export interface WsEventListener {
  onConnectionChanged: (connected: boolean) => void;
  onAuthOk: (clientId: string, status: BridgeStatus, usageSnapshot: UsageLiveSnapshot | null) => void;
  onAuthRevoked: (reason: string) => void;
  onBridgeStatus: (status: BridgeStatus) => void;
  onUsageSnapshot: (snapshot: UsageLiveSnapshot) => void;
  onTranscriptAppend: (conversationId: string, items: TranscriptMessage[]) => void;
  onTranscriptReplace: (conversationId: string, messages: TranscriptMessage[], runState: string) => void;
  onDeliveryUpdated: (item: DeliveryItem) => void;
  onTaskCompleted: (banner: TaskCompletedBanner) => void;
  onConversationsUpdated: () => void;
}

const BACKOFF_MS: number[] = [1500, 2500, 4000, 6000, 10000, 15000];
const HEARTBEAT_INTERVAL_MS: number = 20000;

export class WsClient {
  private socket: webSocket.WebSocket | null = null;
  private listener: WsEventListener | null = null;
  private clientName: string = 'HarmonyOS App';
  private activeBaseUrl: string = '';
  private activeToken: string = '';
  private subscribedConversationId: string = '';
  private connected: boolean = false;
  private shouldReconnect: boolean = false;
  private autoReconnectEnabled: boolean = true;
  private reconnectAttempt: number = 0;
  private reconnectTimerId: number = -1;
  private heartbeatTimerId: number = -1;
  private generation: number = 0;

  setListener(listener: WsEventListener | null): void {
    this.listener = listener;
  }

  setClientName(name: string): void {
    if (name.trim().length > 0) {
      this.clientName = name.trim().slice(0, 48);
    }
  }

  isConnected(): boolean {
    return this.connected;
  }

  setAutoReconnectEnabled(enabled: boolean): void {
    this.autoReconnectEnabled = enabled;
    if (!enabled) {
      this.clearReconnectTimer();
    }
  }

  connect(baseUrl: string, token: string): void {
    this.activeBaseUrl = baseUrl;
    this.activeToken = token;
    this.shouldReconnect = true;
    this.reconnectAttempt = 0;
    this.clearReconnectTimer();
    this.openSocket();
  }

  disconnect(): void {
    this.shouldReconnect = false;
    this.clearReconnectTimer();
    this.clearHeartbeatTimer();
    this.generation += 1;
    const old = this.socket;
    this.socket = null;
    this.updateConnected(false);
    if (old !== null) {
      this.safeCloseSocket(old, 1000, 'Client disconnected');
    }
  }

  subscribe(conversationId: string): void {
    this.subscribedConversationId = conversationId;
    if (this.connected && conversationId.trim().length > 0) {
      const frame: Record<string, Object> = {};
      frame['type'] = 'subscribe';
      frame['conversationId'] = conversationId;
      this.sendFrame(frame);
    }
  }

  unsubscribe(): void {
    const prev = this.subscribedConversationId;
    this.subscribedConversationId = '';
    if (this.connected && prev.trim().length > 0) {
      const frame: Record<string, Object> = {};
      frame['type'] = 'unsubscribe';
      frame['conversationId'] = prev;
      this.sendFrame(frame);
    }
  }

  requestUsageRefresh(): boolean {
    if (!this.connected) {
      return false;
    }
    const frame: Record<string, Object> = {};
    frame['type'] = 'usage.refresh';
    return this.sendFrame(frame);
  }

  sendFrame(frame: Record<string, Object>): boolean {
    if (this.socket === null) {
      return false;
    }
    try {
      const text = JSON.stringify(frame);
      this.socket.send(text).catch((_err: BusinessError) => {
        // handled by close/error listeners
      });
      return true;
    } catch (_err) {
      return false;
    }
  }

  private openSocket(): void {
    this.generation += 1;
    const currentGen = this.generation;
    this.clearHeartbeatTimer();

    const old = this.socket;
    this.socket = null;
    if (old !== null) {
      this.safeCloseSocket(old, 1000, 'Reconnecting');
    }

    if (this.activeBaseUrl.trim().length === 0 || this.activeToken.trim().length === 0) {
      return;
    }

    const wsUrl = PairingUrlParser.toWebSocketUrl(this.activeBaseUrl);
    const ws = webSocket.createWebSocket();
    this.socket = ws;

    ws.on('open', (err: BusinessError, _value: Object) => {
      if (currentGen !== this.generation) {
        this.safeCloseSocket(ws, 1000, 'Stale socket');
        return;
      }
      if (err !== undefined && err !== null && err.code !== 0) {
        this.handleDisconnect(currentGen, 0);
        return;
      }
      const authFrame: Record<string, Object> = {};
      authFrame['type'] = 'auth';
      authFrame['token'] = this.activeToken;
      authFrame['clientName'] = this.clientName;
      authFrame['deviceType'] = 'harmonyos';
      this.sendFrame(authFrame);
    });

    ws.on('message', (err: BusinessError, value: string | ArrayBuffer) => {
      if (currentGen !== this.generation) {
        return;
      }
      if (err !== undefined && err !== null && err.code !== 0) {
        return;
      }
      let text = '';
      if (typeof value === 'string') {
        text = value;
      } else if (value instanceof ArrayBuffer) {
        try {
          text = buffer.from(value).toString('utf8');
        } catch (_e) {
          return;
        }
      }
      this.handleIncomingText(text);
    });

    ws.on('close', (_err: BusinessError, value: webSocket.CloseResult) => {
      const code = value !== undefined && value !== null ? value.code : 0;
      this.handleDisconnect(currentGen, code);
    });

    ws.on('error', (_err: BusinessError) => {
      this.handleDisconnect(currentGen, 0);
    });

    ws.connect(wsUrl).catch((_err: BusinessError) => {
      this.handleDisconnect(currentGen, 0);
    });
  }

  private handleIncomingText(text: string): void {
    const msg = parseJsonObject(text);
    if (msg === null) {
      return;
    }
    const type = jsonStr(msg, 'type', '');
    if (type.length === 0) {
      return;
    }

    if (type === 'pong') {
      return;
    }

    if (type === 'auth.ok') {
      this.reconnectAttempt = 0;
      this.updateConnected(true);
      this.startHeartbeat();

      const statusObj: JsonMap = jsonObj(msg, 'status') ?? ({} as JsonMap);
      const status = ProtocolParsers.parseBridgeStatus(statusObj);
      const usageSnap = ProtocolParsers.parseUsageLiveSnapshot(jsonObj(msg, 'usageSnapshot'));
      const clientId = jsonStr(msg, 'clientId', '');

      if (this.listener !== null) {
        this.listener.onAuthOk(clientId, status, usageSnap);
      }

      if (this.subscribedConversationId.trim().length > 0) {
        const subFrame: Record<string, Object> = {};
        subFrame['type'] = 'subscribe';
        subFrame['conversationId'] = this.subscribedConversationId;
        this.sendFrame(subFrame);
      }
      return;
    }

    if (type === 'auth.error' || type === 'auth.revoked') {
      this.shouldReconnect = false;
      this.clearReconnectTimer();
      this.clearHeartbeatTimer();
      this.updateConnected(false);
      const errReason = jsonStr(msg, 'error', jsonStr(msg, 'reason', '电脑端已重置配对密钥，请重新连接'));
      if (this.listener !== null) {
        this.listener.onAuthRevoked(errReason);
      }
      return;
    }

    if (type === 'bridge.status') {
      const statusObj = jsonObj(msg, 'status');
      if (statusObj !== null && this.listener !== null) {
        this.listener.onBridgeStatus(ProtocolParsers.parseBridgeStatus(statusObj));
      }
      return;
    }

    if (type === 'usage.snapshot') {
      const snap = ProtocolParsers.parseUsageLiveSnapshot(jsonObj(msg, 'snapshot'));
      if (snap !== null && this.listener !== null) {
        this.listener.onUsageSnapshot(snap);
      }
      return;
    }

    if (type === 'transcript.append') {
      const convId = jsonStr(msg, 'conversationId', '');
      const items = ProtocolParsers.parseTranscriptList(jsonArr(msg, 'items'));
      if (convId.length > 0 && items.length > 0 && this.listener !== null) {
        this.listener.onTranscriptAppend(convId, items);
      }
      return;
    }

    if (type === 'transcript.replace') {
      const convId = jsonStr(msg, 'conversationId', '');
      const messages = ProtocolParsers.parseTranscriptList(jsonArr(msg, 'messages'));
      const runState = jsonStr(msg, 'runState', 'RUN_STATE_IDLE');
      if (convId.length > 0 && this.listener !== null) {
        this.listener.onTranscriptReplace(convId, messages, runState);
      }
      return;
    }

    if (type === 'message.queued' || type === 'message.delivery') {
      const item = ProtocolParsers.parseDeliveryItem(jsonObj(msg, 'item'));
      if (item !== null && this.listener !== null) {
        this.listener.onDeliveryUpdated(item);
      }
      return;
    }

    if (type === 'task.completed') {
      const banner = new TaskCompletedBanner();
      banner.conversationId = jsonStr(msg, 'conversationId', '');
      banner.title = jsonStr(msg, 'title', '电脑端任务');
      banner.projectName = jsonStr(msg, 'projectName', '');
      banner.preview = jsonStr(msg, 'preview', '任务已完成，点击查看最新回复');
      banner.terminationReason = jsonStr(msg, 'terminationReason', 'NO_TOOL_CALL');
      banner.completedAt = jsonStr(msg, 'completedAt', String(Date.now()));
      if (this.listener !== null) {
        this.listener.onTaskCompleted(banner);
      }
      return;
    }

    if (type === 'conversations.updated' || type === 'conversation.status') {
      if (this.listener !== null) {
        this.listener.onConversationsUpdated();
      }
    }
  }

  private handleDisconnect(socketGen: number, closeCode: number): void {
    if (socketGen !== this.generation) {
      return;
    }
    this.clearHeartbeatTimer();
    this.socket = null;
    this.updateConnected(false);

    if (closeCode === 4001 || closeCode === 4003) {
      this.shouldReconnect = false;
      return;
    }

    if (
      this.shouldReconnect &&
      this.autoReconnectEnabled &&
      this.activeBaseUrl.trim().length > 0 &&
      this.activeToken.trim().length > 0
    ) {
      this.scheduleReconnect(socketGen);
    }
  }

  private scheduleReconnect(expectedGen: number): void {
    this.clearReconnectTimer();
    const idx = Math.min(this.reconnectAttempt, BACKOFF_MS.length - 1);
    const delayMs = BACKOFF_MS[idx];
    this.reconnectAttempt += 1;

    this.reconnectTimerId = setTimeout(() => {
      this.reconnectTimerId = -1;
      if (this.shouldReconnect && this.autoReconnectEnabled && expectedGen === this.generation) {
        this.openSocket();
      }
    }, delayMs);
  }

  private startHeartbeat(): void {
    this.clearHeartbeatTimer();
    this.heartbeatTimerId = setInterval(() => {
      if (this.connected) {
        const pingFrame: Record<string, Object> = {};
        pingFrame['type'] = 'ping';
        this.sendFrame(pingFrame);
      }
    }, HEARTBEAT_INTERVAL_MS);
  }

  private clearReconnectTimer(): void {
    if (this.reconnectTimerId >= 0) {
      clearTimeout(this.reconnectTimerId);
      this.reconnectTimerId = -1;
    }
  }

  private clearHeartbeatTimer(): void {
    if (this.heartbeatTimerId >= 0) {
      clearInterval(this.heartbeatTimerId);
      this.heartbeatTimerId = -1;
    }
  }

  private updateConnected(next: boolean): void {
    if (this.connected === next) {
      return;
    }
    this.connected = next;
    if (this.listener !== null) {
      this.listener.onConnectionChanged(next);
    }
  }

  private safeCloseSocket(ws: webSocket.WebSocket, code: number, reason: string): void {
    try {
      const opts: webSocket.WebSocketCloseOptions = { code: code, reason: reason };
      ws.close(opts).catch((_err: BusinessError) => {
        // ignore close failure
      });
    } catch (_err) {
      // ignore
    }
  }
}
