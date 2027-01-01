/**
 * AgyPocket Pure Native HarmonyOS NEXT Data Models & Strict ArkTS Protocol Parsers
 */

export type JsonMap = Record<string, Object>;

export function asJsonMap(val: Object | null | undefined): JsonMap | null {
  if (val === null || val === undefined) {
    return null;
  }
  if (typeof val !== 'object' || Array.isArray(val)) {
    return null;
  }
  return val as JsonMap;
}

export function parseJsonObject(raw: string): JsonMap | null {
  const trimmed = raw.trim();
  if (trimmed.length === 0) {
    return null;
  }
  try {
    const parsed: Object = JSON.parse(trimmed) as Object;
    return asJsonMap(parsed);
  } catch (_err) {
    return null;
  }
}

export function jsonStr(obj: JsonMap | null | undefined, key: string, fallback: string = ''): string {
  if (obj === null || obj === undefined) {
    return fallback;
  }
  const v: Object | undefined = obj[key];
  if (v === undefined || v === null) {
    return fallback;
  }
  if (typeof v === 'string') {
    return v;
  }
  if (typeof v === 'number' || typeof v === 'boolean') {
    return String(v);
  }
  return fallback;
}

export function jsonNum(obj: JsonMap | null | undefined, key: string, fallback: number = 0): number {
  if (obj === null || obj === undefined) {
    return fallback;
  }
  const v: Object | undefined = obj[key];
  if (v === undefined || v === null) {
    return fallback;
  }
  if (typeof v === 'number') {
    return isNaN(v) || !isFinite(v) ? fallback : v;
  }
  if (typeof v === 'string' && v.trim().length > 0) {
    const n = Number(v);
    return isNaN(n) || !isFinite(n) ? fallback : n;
  }
  return fallback;
}

export function jsonNullableNum(obj: JsonMap | null | undefined, key: string): number | null {
  if (obj === null || obj === undefined) {
    return null;
  }
  const v: Object | undefined = obj[key];
  if (v === undefined || v === null) {
    return null;
  }
  if (typeof v === 'number') {
    return isNaN(v) || !isFinite(v) ? null : v;
  }
  if (typeof v === 'string' && v.trim().length > 0) {
    const n = Number(v);
    return isNaN(n) || !isFinite(n) ? null : n;
  }
  return null;
}

export function jsonBool(obj: JsonMap | null | undefined, key: string, fallback: boolean = false): boolean {
  if (obj === null || obj === undefined) {
    return fallback;
  }
  const v: Object | undefined = obj[key];
  if (v === undefined || v === null) {
    return fallback;
  }
  if (typeof v === 'boolean') {
    return v;
  }
  if (typeof v === 'number') {
    return v !== 0;
  }
  if (typeof v === 'string') {
    const low = v.trim().toLowerCase();
    if (low === 'true' || low === '1') {
      return true;
    }
    if (low === 'false' || low === '0') {
      return false;
    }
  }
  return fallback;
}

export function jsonObj(obj: JsonMap | null | undefined, key: string): JsonMap | null {
  if (obj === null || obj === undefined) {
    return null;
  }
  const v: Object | undefined = obj[key];
  return asJsonMap(v);
}

export function jsonArr(obj: JsonMap | null | undefined, key: string): Object[] {
  if (obj === null || obj === undefined) {
    return [];
  }
  const v: Object | undefined = obj[key];
  if (v !== undefined && v !== null && Array.isArray(v)) {
    return v as Object[];
  }
  return [];
}

export function jsonStrArr(obj: JsonMap | null | undefined, key: string): string[] {
  const arr = jsonArr(obj, key);
  const out: string[] = [];
  for (let i = 0; i < arr.length; i++) {
    const item = arr[i];
    if (typeof item === 'string' && item.length > 0) {
      out.push(item);
    }
  }
  return out;
}

// ==================== Enums ====================

export enum HomeNavigationMode {
  DRAWER = 'drawer',
  WORKSPACE = 'workspace',
}

export enum MainTab {
  MESSAGES = 'messages',
  MONITOR = 'monitor',
  SETTINGS = 'settings',
}

export enum AppDestination {
  PAIRING = 'pairing',
  HOME = 'home',
  PROJECT_DETAIL = 'project_detail',
  CHAT = 'chat',
}

export enum ThemeMode {
  LIGHT = 'light',
  DARK = 'dark',
  SYSTEM = 'system',
}

export enum ChatFontSize {
  SMALL = 'sm',
  MEDIUM = 'md',
  LARGE = 'lg',
}

export enum TargetMode {
  CONTINUE = 'continue',
  CURRENT = 'current',
  NEW = 'new',
}

export enum PlanBadgeStyle {
  PRISM = 'prism',
  AURORA = 'aurora',
  GOLD = 'gold',
  CUTOUT = 'cutout',
}

export enum MonitorModule {
  QUOTA = 'quota',
  CONTEXT = 'context',
  KPI = 'kpi',
  CHART = 'chart',
  RANK = 'rank',
}

export enum ChatNotchSide {
  LEFT = 'left',
  RIGHT = 'right',
}

export enum ChatNotchVertical {
  TOP = 'top',
  CENTER = 'center',
  BOTTOM = 'bottom',
}

// ==================== Enum Helpers ====================

export function homeNavModeFromWire(raw: string): HomeNavigationMode {
  return raw.trim().toLowerCase() === 'workspace' ? HomeNavigationMode.WORKSPACE : HomeNavigationMode.DRAWER;
}

export function homeNavModeLabel(mode: HomeNavigationMode): string {
  return mode === HomeNavigationMode.WORKSPACE ? '工作台优先' : '抽屉直达';
}

export function homeNavTabLabel(mode: HomeNavigationMode): string {
  return mode === HomeNavigationMode.WORKSPACE ? '工作台' : '对话';
}

export function themeModeFromWire(raw: string): ThemeMode {
  const low = raw.trim().toLowerCase();
  if (low === 'dark') {
    return ThemeMode.DARK;
  }
  if (low === 'system') {
    return ThemeMode.SYSTEM;
  }
  return ThemeMode.LIGHT;
}

export function themeModeLabel(mode: ThemeMode): string {
  if (mode === ThemeMode.DARK) {
    return '深色';
  }
  if (mode === ThemeMode.SYSTEM) {
    return '跟随系统';
  }
  return '浅色';
}

export function chatFontSizeFromWire(raw: string): ChatFontSize {
  const low = raw.trim().toLowerCase();
  if (low === 'sm') {
    return ChatFontSize.SMALL;
  }
  if (low === 'lg') {
    return ChatFontSize.LARGE;
  }
  return ChatFontSize.MEDIUM;
}

export function chatFontSizeLabel(size: ChatFontSize): string {
  if (size === ChatFontSize.SMALL) {
    return '小';
  }
  if (size === ChatFontSize.LARGE) {
    return '大';
  }
  return '标准';
}

export function chatFontBodyFp(size: ChatFontSize): number {
  if (size === ChatFontSize.SMALL) {
    return 14;
  }
  if (size === ChatFontSize.LARGE) {
    return 17;
  }
  return 15.5;
}

export function chatFontLineHeightFp(size: ChatFontSize): number {
  if (size === ChatFontSize.SMALL) {
    return 22;
  }
  if (size === ChatFontSize.LARGE) {
    return 27;
  }
  return 25;
}

export function targetModeFromWire(raw: string): TargetMode {
  const low = raw.trim().toLowerCase();
  if (low === 'current') {
    return TargetMode.CURRENT;
  }
  if (low === 'new') {
    return TargetMode.NEW;
  }
  return TargetMode.CONTINUE;
}

export function targetModeLabel(mode: TargetMode): string {
  if (mode === TargetMode.CURRENT) {
    return '电脑当前';
  }
  if (mode === TargetMode.NEW) {
    return '新建';
  }
  return '接力续写';
}

export function targetModeShortLabel(mode: TargetMode): string {
  if (mode === TargetMode.CURRENT) {
    return '当前';
  }
  if (mode === TargetMode.NEW) {
    return '新建';
  }
  return '接力';
}

export function planBadgeStyleFromWire(raw: string): PlanBadgeStyle {
  const low = raw.trim().toLowerCase();
  if (low === 'aurora') {
    return PlanBadgeStyle.AURORA;
  }
  if (low === 'gold') {
    return PlanBadgeStyle.GOLD;
  }
  if (low === 'cutout') {
    return PlanBadgeStyle.CUTOUT;
  }
  return PlanBadgeStyle.PRISM;
}

export function planBadgeStyleLabel(style: PlanBadgeStyle): string {
  if (style === PlanBadgeStyle.AURORA) {
    return '极光青紫';
  }
  if (style === PlanBadgeStyle.GOLD) {
    return '珍珠虹金';
  }
  if (style === PlanBadgeStyle.CUTOUT) {
    return '悬浮彩字';
  }
  return '虹彩流光';
}

export function defaultMonitorModules(): MonitorModule[] {
  return [
    MonitorModule.QUOTA,
    MonitorModule.CONTEXT,
    MonitorModule.KPI,
    MonitorModule.CHART,
    MonitorModule.RANK,
  ];
}

export function monitorModuleLabel(m: MonitorModule): string {
  if (m === MonitorModule.QUOTA) {
    return '配额池';
  }
  if (m === MonitorModule.CONTEXT) {
    return '实时上下文';
  }
  if (m === MonitorModule.KPI) {
    return '指标汇总';
  }
  if (m === MonitorModule.CHART) {
    return '消耗走势';
  }
  return '消耗排行';
}

export function monitorModuleFromWire(raw: string): MonitorModule | null {
  const low = raw.trim().toLowerCase();
  if (low === 'quota') {
    return MonitorModule.QUOTA;
  }
  if (low === 'context') {
    return MonitorModule.CONTEXT;
  }
  if (low === 'kpi') {
    return MonitorModule.KPI;
  }
  if (low === 'chart') {
    return MonitorModule.CHART;
  }
  if (low === 'rank') {
    return MonitorModule.RANK;
  }
  return null;
}

export function chatNotchSideFromWire(raw: string): ChatNotchSide {
  return raw.trim().toLowerCase() === 'left' ? ChatNotchSide.LEFT : ChatNotchSide.RIGHT;
}

export function chatNotchVerticalFromWire(raw: string): ChatNotchVertical {
  const low = raw.trim().toLowerCase();
  if (low === 'top') {
    return ChatNotchVertical.TOP;
  }
  if (low === 'bottom') {
    return ChatNotchVertical.BOTTOM;
  }
  return ChatNotchVertical.CENTER;
}

// ==================== Preferences & Pairing ====================

export class SavedPairing {
  baseUrl: string = '';
  accessToken: string = '';

  constructor(baseUrl: string = '', accessToken: string = '') {
    this.baseUrl = baseUrl;
    this.accessToken = accessToken;
  }
}

export class AppPreferences {
  homeNavigationMode: HomeNavigationMode = HomeNavigationMode.DRAWER;
  themeMode: ThemeMode = ThemeMode.LIGHT;
  chatFontSize: ChatFontSize = ChatFontSize.MEDIUM;
  planBadgeStyle: PlanBadgeStyle = PlanBadgeStyle.PRISM;
  collapseThinkingByDefault: boolean = true;
  collapseToolsByDefault: boolean = true;
  defaultTargetMode: TargetMode = TargetMode.CONTINUE;
  hapticFeedbackEnabled: boolean = true;
  keepScreenAwakeInChat: boolean = false;
  autoReconnectEnabled: boolean = true;
  usageAutoRefreshSec: number = 15;
  enabledMonitorModules: MonitorModule[] = defaultMonitorModules();
  chatNotchEnabled: boolean = true;
  chatNotchAlwaysVisible: boolean = true;
  chatNotchAutoHide: boolean = true;
  chatNotchIdleSec: number = 5;
  chatNotchSide: ChatNotchSide = ChatNotchSide.RIGHT;
  chatNotchVertical: ChatNotchVertical = ChatNotchVertical.CENTER;
  taskCompleteNotifyEnabled: boolean = true;
  enterToSend: boolean = false;

  clone(): AppPreferences {
    const p = new AppPreferences();
    p.homeNavigationMode = this.homeNavigationMode;
    p.themeMode = this.themeMode;
    p.chatFontSize = this.chatFontSize;
    p.planBadgeStyle = this.planBadgeStyle;
    p.collapseThinkingByDefault = this.collapseThinkingByDefault;
    p.collapseToolsByDefault = this.collapseToolsByDefault;
    p.defaultTargetMode = this.defaultTargetMode;
    p.hapticFeedbackEnabled = this.hapticFeedbackEnabled;
    p.keepScreenAwakeInChat = this.keepScreenAwakeInChat;
    p.autoReconnectEnabled = this.autoReconnectEnabled;
    p.usageAutoRefreshSec = this.usageAutoRefreshSec;
    p.enabledMonitorModules = this.enabledMonitorModules.slice();
    p.chatNotchEnabled = this.chatNotchEnabled;
    p.chatNotchAlwaysVisible = this.chatNotchAlwaysVisible;
    p.chatNotchAutoHide = this.chatNotchAutoHide;
    p.chatNotchIdleSec = this.chatNotchIdleSec;
    p.chatNotchSide = this.chatNotchSide;
    p.chatNotchVertical = this.chatNotchVertical;
    p.taskCompleteNotifyEnabled = this.taskCompleteNotifyEnabled;
    p.enterToSend = this.enterToSend;
    return p;
  }

  hasMonitorModule(m: MonitorModule): boolean {
    return this.enabledMonitorModules.indexOf(m) >= 0;
  }
}

export class AppBuildMeta {
  static readonly BUNDLE_NAME: string = 'com.mfk.agypocket.hm';
  static readonly VERSION_NAME: string = '1.2.0';
  static readonly VERSION_CODE: number = 1020000;
  static readonly VENDOR: string = 'mfk';
  static readonly PLATFORM_LABEL: string = 'HarmonyOS NEXT 原生版';
  static readonly STORE_COMPLIANCE_NOTE: string = '遵循鸿蒙 NEXT 安全分发规范，通过华为应用市场获取版本更新（不支持应用内 HAP 侧载）';
}

// ==================== Bridge, Projects & Transcript Models ====================

export class HealthInfo {
  ok: boolean = false;
  name: string = 'AgyPocket';
  version: string = '1.2.0';
  requiresAuth: boolean = true;
}

export class ConnectedClientInfo {
  id: string = '';
  clientName: string = 'AgyPocket Client';
  deviceType: string = 'mobile';
  connectedAt: string = '';
  subscribedConvId: string = '';
}

export class BridgeStatus {
  version: string = '1.2.0';
  port: number = 18766;
  preferredIp: string = '';
  baseUrl: string = '';
  panelConnected: boolean = false;
  panelCanSendMessage: boolean = false;
  allowMobileSend: boolean = true;
  autoInjectOnPanel: boolean = true;
  waitUntilDesktopIdle: boolean = true;
  desktopBusy: boolean = false;
  runningConversationId: string = '';
  hasConversationService: boolean = false;
  backgroundSendReady: boolean = false;
  activeConversationId: string = '';
  connectedClients: ConnectedClientInfo[] = [];
  pendingCount: number = 0;
  queuedCount: number = 0;
  usageMonitorInstalled: boolean = false;
  serverTime: string = '';
}

export class ProjectItem {
  id: string = '';
  name: string = '本地项目';
  workspacePaths: string[] = [];
  count: number = 0;
  lastUpdateTime: string = '';
}

export class ConversationItem {
  id: string = '';
  title: string = '';
  summary: string = '';
  projectId: string = 'outside-of-project';
  projectName: string = '未归属项目';
  workspacePaths: string[] = [];
  runState: string = 'RUN_STATE_IDLE';
  createTime: string = '';
  updateTime: string = '';
  pinned: boolean = false;
  starred: boolean = false;
  hasTranscript: boolean = true;
  isActive: boolean = false;

  cloneWithRunState(nextRunState: string): ConversationItem {
    const c = new ConversationItem();
    c.id = this.id;
    c.title = this.title;
    c.summary = this.summary;
    c.projectId = this.projectId;
    c.projectName = this.projectName;
    c.workspacePaths = this.workspacePaths.slice();
    c.runState = nextRunState;
    c.createTime = this.createTime;
    c.updateTime = this.updateTime;
    c.pinned = this.pinned;
    c.starred = this.starred;
    c.hasTranscript = this.hasTranscript;
    c.isActive = this.isActive;
    return c;
  }
}

export class DirectoryResponse {
  conversations: ConversationItem[] = [];
  projects: ProjectItem[] = [];
  activeConversationId: string = '';
  hasConversationService: boolean = false;
}

export class ToolCallItem {
  name: string = '';
  summary: string = '';

  constructor(name: string = '', summary: string = '') {
    this.name = name;
    this.summary = summary;
  }
}

export class MediaAttachment {
  id: string = '';
  url: string = '';
  filename: string = '';
  mimeType: string = 'image/jpeg';
  size: number = 0;
  source: string = 'local_image';
  label: string = '';

  fullUrl(baseUrl: string): string {
    const low = this.url.toLowerCase();
    if (low.startsWith('http://') || low.startsWith('https://')) {
      return this.url;
    }
    const cleanBase = baseUrl.endsWith('/') ? baseUrl.slice(0, baseUrl.length - 1) : baseUrl;
    const cleanPath = this.url.startsWith('/') ? this.url.slice(1) : this.url;
    return `${cleanBase}/${cleanPath}`;
  }

  getSourceBadge(): string {
    if (this.source === 'mobile_upload') {
      return '手机上传';
    }
    if (this.source === 'user_upload') {
      return '电脑端上传';
    }
    if (this.source === 'assistant_markdown') {
      return 'AI 回复';
    }
    if (this.source === 'tool_read') {
      return 'AI 查看';
    }
    if (this.source === 'generated') {
      return 'AI 生成';
    }
    return this.label.trim().length > 0 ? this.label : '图片';
  }
}

export class TranscriptMessage {
  id: string = '';
  stepIndex: number | null = null;
  role: string = 'assistant';
  kind: string = 'message';
  text: string = '';
  thinking: string = '';
  toolCalls: ToolCallItem[] = [];
  attachments: MediaAttachment[] = [];
  model: string = '';
  createdAt: string = '';
  status: string = 'DONE';
}

export class TranscriptResponse {
  conversationId: string = '';
  exists: boolean = false;
  runState: string = 'RUN_STATE_IDLE';
  projectName: string = '';
  workspacePaths: string[] = [];
  messages: TranscriptMessage[] = [];
  totalParsed: number = 0;
  hasMore: boolean = false;
}

export class DeliveryItem {
  id: string = '';
  text: string = '';
  displayText: string = '';
  target: string = 'current';
  requestedTarget: string = '';
  continuationMode: string = 'direct';
  continuedFromId: string = '';
  conversationId: string = '';
  conversationTitle: string = '';
  projectId: string = '';
  status: string = 'queued';
  waitReason: string = '';
  queuePosition: number = 0;
  error: string = '';
  createdAt: string = '';
  deliveredAt: string = '';
  createdConversationId: string = '';
  clientName: string = '';
  source: string = '';
  deliveryChannel: string = '';
  attachments: MediaAttachment[] = [];

  getPreviewText(): string {
    const dt = this.displayText.trim();
    if (dt.length > 0) {
      return dt;
    }
    return this.text.trim();
  }
}

// ==================== Usage & Telemetry Models ====================

export class QuotaPool {
  poolKey: string = 'Pool';
  poolName: string = 'Pool';
  family: string = 'Pool';
  remaining5hPct: number | null = null;
  remainingWeeklyPct: number | null = null;
  reset5hMs: number | null = null;
  resetWeeklyMs: number | null = null;
  cycle5hTokens: number = 0;
  cycle5hCostUsd: number = 0;
  cycleWeeklyTokens: number = 0;
  cycleWeeklyCostUsd: number = 0;
}

export class UsageQuotas {
  updatedAtMs: number = 0;
  ageMs: number = 0;
  isStale: boolean = false;
  pools: QuotaPool[] = [];
}

export class UsagePlanTier {
  tierId: string = '';
  tierName: string = '';
  tierMultiplier: string = '';
  tierKey: string = 'standard';
  displayLabel: string = '';
}

export class UsageHealthSummary {
  tone: string = 'ok';
  statusText: string = '等待监控同步';
  tightestPoolName: string = '配额池';
  tightestPoolPct: number | null = null;
  contextUsedPct: number | null = null;
  latestTps: number | null = null;
  latestTtftSec: number | null = null;
  runningCount: number = 0;
}

export class UsageActiveConversation {
  cascadeId: string = '';
  title: string = '';
  projectId: string = '';
  projectName: string = '';
  model: string = '';
  isRunning: boolean = false;
  stepCount: number = 0;
  usedPct: number | null = null;
  contextTokens: number | null = null;
  limitTokens: number | null = null;
  latestTps: number | null = null;
  avgTps: number | null = null;
  latestTtftSec: number | null = null;
}

export class UsageLiveSnapshot {
  installed: boolean = false;
  updatedAtMs: number = 0;
  runningCount: number = 0;
  runningSubCount: number = 0;
  hasWaiting: boolean = false;
  planTier: UsagePlanTier | null = null;
  quotas: UsageQuotas | null = null;
  activeConversation: UsageActiveConversation | null = null;
  activeSessions: UsageActiveConversation[] = [];
  health: UsageHealthSummary = new UsageHealthSummary();
}

export class UsageWindowBucket {
  calls: number = 0;
  sessions: number = 0;
  inputTokens: number = 0;
  cacheReadTokens: number = 0;
  outputTokens: number = 0;
  thinkingTokens: number = 0;
  responseTokens: number = 0;
  totalTokens: number = 0;
  cacheHitPct: number | null = null;
  costUsd: number = 0;
  savedCostUsd: number = 0;
}

export class UsageContextSegment {
  key: string = '';
  label: string = '';
  tokens: number = 0;
  pct: number = 0;
}

export class StepTelemetry {
  index: number = 1;
  model: string = '';
  inputTokens: number = 0;
  cacheReadTokens: number = 0;
  outputTokens: number = 0;
  thinkingTokens: number = 0;
  tps: number | null = null;
  ttftSec: number | null = null;
  cacheHitPct: number | null = null;
  costUsd: number | null = null;
  isSubagent: boolean = false;
  isCompaction: boolean = false;
  createdAtMs: number = 0;
  anomalyKind: string | null = null;

  getContextTokens(): number {
    return this.inputTokens + this.cacheReadTokens;
  }

  getResponseTokens(): number {
    const diff = this.outputTokens - this.thinkingTokens;
    return diff > 0 ? diff : 0;
  }
}

export class UsageSessionStats {
  cascadeId: string = '';
  title: string = '';
  projectId: string = '';
  projectName: string = '';
  workspaceName: string = '';
  model: string = '--';
  isRunning: boolean = false;
  stepCount: number = 0;
  subagentCount: number = 0;
  totalTokens: number = 0;
  cacheHitPct: number | null = null;
  latestTps: number | null = null;
  avgTps: number | null = null;
  latestTtftSec: number | null = null;
  avgTtftSec: number | null = null;
  costUsd: number = 0;
  savedCostUsd: number = 0;
  usedPct: number | null = null;
  contextTokens: number | null = null;
  limitTokens: number | null = null;
  recentSteps: StepTelemetry[] = [];
  contextComposition: UsageContextSegment[] = [];
}

export class UsageDailyPoint {
  date: string = '';
  calls: number = 0;
  totalTokens: number = 0;
  costUsd: number = 0;
  level: number = 0;
}

export class UsageModelRank {
  label: string = 'Unknown';
  shortName: string = '';
  calls: number = 0;
  totalTokens: number = 0;
  costUsd: number = 0;
  tokenSharePct: number = 0;
  cacheHitPct: number | null = null;
  avgTps: number | null = null;
}

export class UsageWorkspaceRank {
  workspaceName: string = '未命名工作区';
  workspacePath: string = '';
  calls: number = 0;
  sessions: number = 0;
  totalTokens: number = 0;
  costUsd: number = 0;
}

export class UsageOverviewResponse {
  installed: boolean = false;
  source: string = 'fallback';
  reason: string = '';
  range: string = '7d';
  hasData: boolean = false;
  updatedAtMs: number = 0;
  runningCount: number = 0;
  runningSubCount: number = 0;
  planTier: UsagePlanTier | null = null;
  health: UsageHealthSummary = new UsageHealthSummary();
  quotas: UsageQuotas | null = null;
  session: UsageSessionStats | null = null;
  activeSessions: UsageSessionStats[] = [];
  contextComposition: UsageContextSegment[] = [];
  windows: Map<string, UsageWindowBucket> = new Map<string, UsageWindowBucket>();
  daily14: UsageDailyPoint[] = [];
  heatmapDays: UsageDailyPoint[] = [];
  models: UsageModelRank[] = [];
  workspaces: UsageWorkspaceRank[] = [];

  getWindowBucket(rangeKey: string): UsageWindowBucket | null {
    const exact = this.windows.get(rangeKey);
    if (exact !== undefined) {
      return exact;
    }
    const sel = this.windows.get('selected');
    return sel !== undefined ? sel : null;
  }
}

export class ChatSessionTelemetry {
  conversationId: string = '';
  title: string = '';
  model: string = '';
  stepCount: number = 0;
  usedPct: number | null = null;
  ttftSec: number | null = null;
  avgTtftSec: number | null = null;
  tps: number | null = null;
  avgTps: number | null = null;
  cacheHitPct: number | null = null;
  contextTokens: number | null = null;
  limitTokens: number | null = null;
  totalTokens: number = 0;
  costUsd: number = 0;
  savedCostUsd: number = 0;
  recentSteps: StepTelemetry[] = [];

  clone(): ChatSessionTelemetry {
    const t = new ChatSessionTelemetry();
    t.conversationId = this.conversationId;
    t.title = this.title;
    t.model = this.model;
    t.stepCount = this.stepCount;
    t.usedPct = this.usedPct;
    t.ttftSec = this.ttftSec;
    t.avgTtftSec = this.avgTtftSec;
    t.tps = this.tps;
    t.avgTps = this.avgTps;
    t.cacheHitPct = this.cacheHitPct;
    t.contextTokens = this.contextTokens;
    t.limitTokens = this.limitTokens;
    t.totalTokens = this.totalTokens;
    t.costUsd = this.costUsd;
    t.savedCostUsd = this.savedCostUsd;
    t.recentSteps = this.recentSteps.slice();
    return t;
  }
}

// ==================== UI Overlay & Attachment Models ====================

export class TaskCompletedBanner {
  conversationId: string = '';
  title: string = '电脑端任务';
  projectName: string = '';
  preview: string = '任务已完成，点击查看最新回复';
  terminationReason: string = 'NO_TOOL_CALL';
  completedAt: string = '';
}

export class PendingImageItem {
  id: string = '';
  uri: string = '';
  previewUri: string = '';
  filename: string = 'photo.jpg';
  mimeType: string = 'image/jpeg';
  bytes: Uint8Array = new Uint8Array(0);
  sizeBytes: number = 0;
}

export class ImageViewerState {
  images: MediaAttachment[] = [];
  initialIndex: number = 0;

  constructor(images: MediaAttachment[] = [], initialIndex: number = 0) {
    this.images = images;
    this.initialIndex = initialIndex;
  }
}

// ==================== Strict Protocol Parsers ====================

export class ProtocolParsers {
  static parseHealth(json: JsonMap): HealthInfo {
    const h = new HealthInfo();
    h.ok = jsonBool(json, 'ok', false);
    h.name = jsonStr(json, 'name', 'AgyPocket');
    h.version = jsonStr(json, 'version', '1.2.0');
    h.requiresAuth = jsonBool(json, 'requiresAuth', true);
    return h;
  }

  static parseMediaAttachment(json: JsonMap | null): MediaAttachment | null {
    if (json === null) {
      return null;
    }
    const id = jsonStr(json, 'id', '');
    const url = jsonStr(json, 'url', '');
    if (id.length === 0 || url.length === 0) {
      return null;
    }
    const m = new MediaAttachment();
    m.id = id;
    m.url = url;
    m.filename = jsonStr(json, 'filename', `${id}.jpg`);
    m.mimeType = jsonStr(json, 'mimeType', 'image/jpeg');
    m.size = jsonNum(json, 'size', 0);
    m.source = jsonStr(json, 'source', 'local_image');
    m.label = jsonStr(json, 'label', '');
    return m;
  }

  static parseAttachmentList(arr: Object[]): MediaAttachment[] {
    const out: MediaAttachment[] = [];
    for (let i = 0; i < arr.length; i++) {
      const item = ProtocolParsers.parseMediaAttachment(asJsonMap(arr[i]));
      if (item !== null) {
        out.push(item);
      }
    }
    return out;
  }

  static parseConnectedClients(arr: Object[]): ConnectedClientInfo[] {
    const out: ConnectedClientInfo[] = [];
    for (let i = 0; i < arr.length; i++) {
      const c = asJsonMap(arr[i]);
      if (c === null) {
        continue;
      }
      const info = new ConnectedClientInfo();
      info.id = jsonStr(c, 'id', '');
      info.clientName = jsonStr(c, 'clientName', 'AgyPocket Client');
      info.deviceType = jsonStr(c, 'deviceType', 'mobile');
      info.connectedAt = jsonStr(c, 'connectedAt', '');
      info.subscribedConvId = jsonStr(c, 'subscribedConvId', '');
      out.push(info);
    }
    return out;
  }

  static parseBridgeStatus(json: JsonMap): BridgeStatus {
    const s = new BridgeStatus();
    s.version = jsonStr(json, 'version', '1.2.0');
    s.port = jsonNum(json, 'port', 18766);
    s.preferredIp = jsonStr(json, 'preferredIp', '');
    s.baseUrl = jsonStr(json, 'baseUrl', '');
    s.panelConnected = jsonBool(json, 'panelConnected', false);
    s.panelCanSendMessage = jsonBool(json, 'panelCanSendMessage', false);
    s.allowMobileSend = jsonBool(json, 'allowMobileSend', true);
    s.autoInjectOnPanel = jsonBool(json, 'autoInjectOnPanel', true);
    s.waitUntilDesktopIdle = jsonBool(json, 'waitUntilDesktopIdle', true);
    s.desktopBusy = jsonBool(json, 'desktopBusy', false);
    s.runningConversationId = jsonStr(json, 'runningConversationId', '');
    s.hasConversationService = jsonBool(json, 'hasConversationService', false);
    s.backgroundSendReady = jsonBool(json, 'backgroundSendReady', false);
    s.activeConversationId = jsonStr(json, 'activeConversationId', '');
    s.connectedClients = ProtocolParsers.parseConnectedClients(jsonArr(json, 'connectedClients'));
    s.pendingCount = jsonNum(json, 'pendingCount', 0);
    s.queuedCount = jsonNum(json, 'queuedCount', 0);
    s.usageMonitorInstalled = jsonBool(json, 'usageMonitorInstalled', false);
    s.serverTime = jsonStr(json, 'serverTime', '');
    return s;
  }

  static parseDirectory(json: JsonMap): DirectoryResponse {
    const out = new DirectoryResponse();
    const convArr = jsonArr(json, 'conversations');
    for (let i = 0; i < convArr.length; i++) {
      const c = asJsonMap(convArr[i]);
      if (c === null) {
        continue;
      }
      const item = new ConversationItem();
      item.id = jsonStr(c, 'id', '');
      item.title = jsonStr(c, 'title', '');
      item.summary = jsonStr(c, 'summary', '');
      item.projectId = jsonStr(c, 'projectId', 'outside-of-project');
      item.projectName = jsonStr(c, 'projectName', '未归属项目');
      item.workspacePaths = jsonStrArr(c, 'workspacePaths');
      item.runState = jsonStr(c, 'runState', 'RUN_STATE_IDLE');
      item.createTime = jsonStr(c, 'createTime', '');
      item.updateTime = jsonStr(c, 'updateTime', '');
      item.pinned = jsonBool(c, 'pinned', false);
      item.starred = jsonBool(c, 'starred', false);
      item.hasTranscript = jsonBool(c, 'hasTranscript', true);
      item.isActive = jsonBool(c, 'isActive', false);
      out.conversations.push(item);
    }

    const projArr = jsonArr(json, 'projects');
    for (let i = 0; i < projArr.length; i++) {
      const p = asJsonMap(projArr[i]);
      if (p === null) {
        continue;
      }
      const item = new ProjectItem();
      item.id = jsonStr(p, 'id', '');
      item.name = jsonStr(p, 'name', '本地项目');
      item.workspacePaths = jsonStrArr(p, 'workspacePaths');
      item.count = jsonNum(p, 'count', 0);
      item.lastUpdateTime = jsonStr(p, 'lastUpdateTime', '');
      out.projects.push(item);
    }

    out.activeConversationId = jsonStr(json, 'activeConversationId', '');
    out.hasConversationService = jsonBool(json, 'hasConversationService', false);
    return out;
  }

  static parseTranscriptMessage(m: JsonMap, fallbackSeed: number = 0): TranscriptMessage {
    const out = new TranscriptMessage();
    const stepIndex = jsonNullableNum(m, 'stepIndex');
    out.stepIndex = stepIndex;
    out.id = jsonStr(m, 'id', `step-${stepIndex !== null ? stepIndex : (Date.now() + fallbackSeed)}`);
    out.role = jsonStr(m, 'role', 'assistant');
    out.kind = jsonStr(m, 'kind', 'message');
    out.text = jsonStr(m, 'text', '');
    out.thinking = jsonStr(m, 'thinking', '');
    out.model = jsonStr(m, 'model', '');
    out.createdAt = jsonStr(m, 'createdAt', '');
    out.status = jsonStr(m, 'status', 'DONE');

    const toolArr = jsonArr(m, 'toolCalls');
    for (let i = 0; i < toolArr.length; i++) {
      const t = asJsonMap(toolArr[i]);
      if (t === null) {
        continue;
      }
      const name = jsonStr(t, 'name', '');
      if (name.length > 0) {
        out.toolCalls.push(new ToolCallItem(name, jsonStr(t, 'summary', '')));
      }
    }

    out.attachments = ProtocolParsers.parseAttachmentList(jsonArr(m, 'attachments'));
    return out;
  }

  static parseTranscriptList(arr: Object[]): TranscriptMessage[] {
    const out: TranscriptMessage[] = [];
    for (let i = 0; i < arr.length; i++) {
      const obj = asJsonMap(arr[i]);
      if (obj !== null) {
        out.push(ProtocolParsers.parseTranscriptMessage(obj, i));
      }
    }
    return out;
  }

  static parseTranscriptResponse(json: JsonMap): TranscriptResponse {
    const res = new TranscriptResponse();
    res.conversationId = jsonStr(json, 'conversationId', '');
    res.exists = jsonBool(json, 'exists', false);
    res.runState = jsonStr(json, 'runState', 'RUN_STATE_IDLE');
    res.projectName = jsonStr(json, 'projectName', '');
    res.workspacePaths = jsonStrArr(json, 'workspacePaths');
    res.messages = ProtocolParsers.parseTranscriptList(jsonArr(json, 'messages'));
    res.totalParsed = jsonNum(json, 'totalParsed', 0);
    res.hasMore = jsonBool(json, 'hasMore', false);
    return res;
  }

  static parseDeliveryItem(json: JsonMap | null): DeliveryItem | null {
    if (json === null) {
      return null;
    }
    const id = jsonStr(json, 'id', '');
    if (id.length === 0) {
      return null;
    }
    const d = new DeliveryItem();
    d.id = id;
    d.text = jsonStr(json, 'text', '');
    d.displayText = jsonStr(json, 'displayText', '');
    d.target = jsonStr(json, 'target', 'current');
    d.requestedTarget = jsonStr(json, 'requestedTarget', '');
    d.continuationMode = jsonStr(json, 'continuationMode', 'direct');
    d.continuedFromId = jsonStr(json, 'continuedFromId', '');
    d.conversationId = jsonStr(json, 'conversationId', '');
    d.conversationTitle = jsonStr(json, 'conversationTitle', '');
    d.projectId = jsonStr(json, 'projectId', '');
    d.status = jsonStr(json, 'status', 'queued');
    d.waitReason = jsonStr(json, 'waitReason', '');
    d.queuePosition = jsonNum(json, 'queuePosition', 0);
    d.error = jsonStr(json, 'error', '');
    d.createdAt = jsonStr(json, 'createdAt', '');
    d.deliveredAt = jsonStr(json, 'deliveredAt', '');
    d.createdConversationId = jsonStr(json, 'createdConversationId', '');
    d.clientName = jsonStr(json, 'clientName', '');
    d.source = jsonStr(json, 'source', '');
    d.deliveryChannel = jsonStr(json, 'deliveryChannel', '');
    d.attachments = ProtocolParsers.parseAttachmentList(jsonArr(json, 'attachments'));
    return d;
  }

  static parseDeliveryQueue(json: JsonMap): DeliveryItem[] {
    let arr = jsonArr(json, 'queue');
    if (arr.length === 0) {
      arr = jsonArr(json, 'items');
    }
    const out: DeliveryItem[] = [];
    for (let i = 0; i < arr.length; i++) {
      const parsed = ProtocolParsers.parseDeliveryItem(asJsonMap(arr[i]));
      if (parsed !== null) {
        out.push(parsed);
      }
    }
    return out;
  }

  static parseUsagePlanTier(json: JsonMap | null): UsagePlanTier | null {
    if (json === null) {
      return null;
    }
    const displayLabel = jsonStr(json, 'displayLabel', '').trim();
    const tierName = jsonStr(json, 'tierName', '').trim();
    const tierId = jsonStr(json, 'tierId', '').trim();
    const effective = displayLabel.length > 0 ? displayLabel : tierName;
    if (effective.length === 0 && tierId.length === 0) {
      return null;
    }
    const p = new UsagePlanTier();
    p.tierId = tierId;
    p.tierName = tierName.length > 0 ? tierName : effective;
    p.tierMultiplier = jsonStr(json, 'tierMultiplier', '').trim();
    p.tierKey = jsonStr(json, 'tierKey', 'standard').trim().toLowerCase();
    p.displayLabel = effective.length > 0 ? effective : tierId;
    return p;
  }

  static parseUsageQuotas(json: JsonMap | null): UsageQuotas | null {
    if (json === null) {
      return null;
    }
    const q = new UsageQuotas();
    q.updatedAtMs = jsonNum(json, 'updatedAtMs', 0);
    q.ageMs = jsonNum(json, 'ageMs', 0);
    q.isStale = jsonBool(json, 'isStale', false);
    const arr = jsonArr(json, 'pools');
    for (let i = 0; i < arr.length; i++) {
      const o = asJsonMap(arr[i]);
      if (o === null) {
        continue;
      }
      const pool = new QuotaPool();
      pool.poolKey = jsonStr(o, 'poolKey', 'Pool');
      pool.poolName = jsonStr(o, 'poolName', pool.poolKey);
      pool.family = jsonStr(o, 'family', pool.poolKey);
      pool.remaining5hPct = jsonNullableNum(o, 'remaining5hPct');
      pool.remainingWeeklyPct = jsonNullableNum(o, 'remainingWeeklyPct');
      pool.reset5hMs = jsonNullableNum(o, 'reset5hMs');
      pool.resetWeeklyMs = jsonNullableNum(o, 'resetWeeklyMs');
      pool.cycle5hTokens = jsonNum(o, 'cycle5hTokens', 0);
      pool.cycle5hCostUsd = jsonNum(o, 'cycle5hCostUsd', 0);
      pool.cycleWeeklyTokens = jsonNum(o, 'cycleWeeklyTokens', 0);
      pool.cycleWeeklyCostUsd = jsonNum(o, 'cycleWeeklyCostUsd', 0);
      q.pools.push(pool);
    }
    return q;
  }

  static parseUsageHealth(json: JsonMap | null): UsageHealthSummary {
    const h = new UsageHealthSummary();
    if (json === null) {
      return h;
    }
    h.tone = jsonStr(json, 'tone', 'ok');
    h.statusText = jsonStr(json, 'statusText', '状态健康');
    h.tightestPoolName = jsonStr(json, 'tightestPoolName', '配额池');
    h.tightestPoolPct = jsonNullableNum(json, 'tightestPoolPct');
    h.contextUsedPct = jsonNullableNum(json, 'contextUsedPct');
    h.latestTps = jsonNullableNum(json, 'latestTps');
    h.latestTtftSec = jsonNullableNum(json, 'latestTtftSec');
    h.runningCount = jsonNum(json, 'runningCount', 0);
    return h;
  }

  static parseUsageActiveConversation(o: JsonMap): UsageActiveConversation {
    const a = new UsageActiveConversation();
    a.cascadeId = jsonStr(o, 'cascadeId', '');
    a.title = jsonStr(o, 'title', '');
    a.projectId = jsonStr(o, 'projectId', '');
    a.projectName = jsonStr(o, 'projectName', '');
    a.model = jsonStr(o, 'model', '');
    a.isRunning = jsonBool(o, 'isRunning', false);
    a.stepCount = jsonNum(o, 'stepCount', 0);
    a.usedPct = jsonNullableNum(o, 'usedPct');
    a.contextTokens = jsonNullableNum(o, 'contextTokens');
    a.limitTokens = jsonNullableNum(o, 'limitTokens');
    a.latestTps = jsonNullableNum(o, 'latestTps');
    a.avgTps = jsonNullableNum(o, 'avgTps');
    a.latestTtftSec = jsonNullableNum(o, 'latestTtftSec');
    return a;
  }

  static parseUsageLiveSnapshot(json: JsonMap | null): UsageLiveSnapshot | null {
    if (json === null) {
      return null;
    }
    const snap = new UsageLiveSnapshot();
    snap.installed = jsonBool(json, 'installed', false);
    snap.updatedAtMs = jsonNum(json, 'updatedAtMs', 0);
    snap.runningCount = jsonNum(json, 'runningCount', 0);
    snap.runningSubCount = jsonNum(json, 'runningSubCount', 0);
    snap.hasWaiting = jsonBool(json, 'hasWaiting', false);

    const quotasObj = jsonObj(json, 'quotas');
    snap.quotas = ProtocolParsers.parseUsageQuotas(quotasObj);
    const tierTop = ProtocolParsers.parseUsagePlanTier(jsonObj(json, 'planTier'));
    snap.planTier = tierTop !== null ? tierTop : ProtocolParsers.parseUsagePlanTier(jsonObj(quotasObj, 'planTier'));

    const acObj = jsonObj(json, 'activeConversation');
    snap.activeConversation = acObj !== null ? ProtocolParsers.parseUsageActiveConversation(acObj) : null;

    const actArr = jsonArr(json, 'activeSessions');
    for (let i = 0; i < actArr.length; i++) {
      const o = asJsonMap(actArr[i]);
      if (o === null) {
        continue;
      }
      const item = ProtocolParsers.parseUsageActiveConversation(o);
      if (item.cascadeId.trim().length > 0) {
        snap.activeSessions.push(item);
      }
    }

    snap.health = ProtocolParsers.parseUsageHealth(jsonObj(json, 'health'));
    return snap;
  }

  private static parseContextSegments(arr: Object[]): UsageContextSegment[] {
    const out: UsageContextSegment[] = [];
    for (let i = 0; i < arr.length; i++) {
      const o = asJsonMap(arr[i]);
      if (o === null) {
        continue;
      }
      const seg = new UsageContextSegment();
      seg.key = jsonStr(o, 'key', '');
      seg.label = jsonStr(o, 'label', '');
      seg.tokens = jsonNum(o, 'tokens', 0);
      seg.pct = jsonNum(o, 'pct', 0);
      out.push(seg);
    }
    return out;
  }

  private static parseWindowBucket(json: JsonMap | null): UsageWindowBucket | null {
    if (json === null) {
      return null;
    }
    const w = new UsageWindowBucket();
    w.calls = jsonNum(json, 'calls', 0);
    w.sessions = jsonNum(json, 'sessions', 0);
    w.inputTokens = jsonNum(json, 'inputTokens', 0);
    w.cacheReadTokens = jsonNum(json, 'cacheReadTokens', 0);
    w.outputTokens = jsonNum(json, 'outputTokens', 0);
    w.thinkingTokens = jsonNum(json, 'thinkingTokens', 0);
    w.responseTokens = jsonNum(json, 'responseTokens', 0);
    w.totalTokens = jsonNum(json, 'totalTokens', 0);
    w.cacheHitPct = jsonNullableNum(json, 'cacheHitPct');
    w.costUsd = jsonNum(json, 'costUsd', 0);
    w.savedCostUsd = jsonNum(json, 'savedCostUsd', 0);
    return w;
  }

  private static parseDailyPoints(arr: Object[]): UsageDailyPoint[] {
    const out: UsageDailyPoint[] = [];
    for (let i = 0; i < arr.length; i++) {
      const o = asJsonMap(arr[i]);
      if (o === null) {
        continue;
      }
      const pt = new UsageDailyPoint();
      pt.date = jsonStr(o, 'date', '');
      pt.calls = jsonNum(o, 'calls', 0);
      pt.totalTokens = jsonNum(o, 'totalTokens', 0);
      pt.costUsd = jsonNum(o, 'costUsd', 0);
      pt.level = jsonNum(o, 'level', 0);
      out.push(pt);
    }
    return out;
  }

  private static parseUsageSessionStats(s: JsonMap): UsageSessionStats {
    const st = new UsageSessionStats();
    st.cascadeId = jsonStr(s, 'cascadeId', '');
    st.title = jsonStr(s, 'title', '');
    st.projectId = jsonStr(s, 'projectId', '');
    st.projectName = jsonStr(s, 'projectName', '');
    st.workspaceName = jsonStr(s, 'workspaceName', '');
    st.model = jsonStr(s, 'model', '--');
    st.isRunning = jsonBool(s, 'isRunning', false);
    st.stepCount = jsonNum(s, 'stepCount', 0);
    st.subagentCount = jsonNum(s, 'subagentCount', 0);
    st.totalTokens = jsonNum(s, 'totalTokens', 0);
    st.cacheHitPct = jsonNullableNum(s, 'cacheHitPct');
    st.latestTps = jsonNullableNum(s, 'latestTps');
    st.avgTps = jsonNullableNum(s, 'avgTps');
    st.latestTtftSec = jsonNullableNum(s, 'latestTtftSec');
    st.avgTtftSec = jsonNullableNum(s, 'avgTtftSec');
    st.costUsd = jsonNum(s, 'costUsd', 0);
    st.savedCostUsd = jsonNum(s, 'savedCostUsd', 0);
    st.usedPct = jsonNullableNum(s, 'usedPct');
    st.contextTokens = jsonNullableNum(s, 'contextTokens');
    st.limitTokens = jsonNullableNum(s, 'limitTokens');

    const stepsArr = jsonArr(s, 'recentSteps');
    for (let i = 0; i < stepsArr.length; i++) {
      const o = asJsonMap(stepsArr[i]);
      if (o === null) {
        continue;
      }
      const step = new StepTelemetry();
      step.index = jsonNum(o, 'index', i + 1);
      step.model = jsonStr(o, 'model', '');
      step.inputTokens = jsonNum(o, 'inputTokens', 0);
      step.cacheReadTokens = jsonNum(o, 'cacheReadTokens', 0);
      step.outputTokens = jsonNum(o, 'outputTokens', 0);
      step.thinkingTokens = jsonNum(o, 'thinkingTokens', 0);
      step.tps = jsonNullableNum(o, 'tps');
      step.ttftSec = jsonNullableNum(o, 'ttftSec');
      step.cacheHitPct = jsonNullableNum(o, 'cacheHitPct');
      step.costUsd = jsonNullableNum(o, 'costUsd');
      step.isSubagent = jsonBool(o, 'isSubagent', false);
      step.isCompaction = jsonBool(o, 'isCompaction', false);
      step.createdAtMs = jsonNum(o, 'createdAtMs', 0);
      const anomaly = jsonStr(o, 'anomalyKind', '').trim();
      step.anomalyKind = anomaly.length > 0 ? anomaly : null;
      st.recentSteps.push(step);
    }

    st.contextComposition = ProtocolParsers.parseContextSegments(jsonArr(s, 'contextComposition'));
    return st;
  }

  static parseUsageOverview(json: JsonMap): UsageOverviewResponse {
    const out = new UsageOverviewResponse();
    out.installed = jsonBool(json, 'installed', false);
    out.source = jsonStr(json, 'source', 'fallback');
    out.reason = jsonStr(json, 'reason', '');
    out.range = jsonStr(json, 'range', '7d');
    out.hasData = jsonBool(json, 'hasData', false);
    out.updatedAtMs = jsonNum(json, 'updatedAtMs', 0);
    out.runningCount = jsonNum(json, 'runningCount', 0);
    out.runningSubCount = jsonNum(json, 'runningSubCount', 0);

    const quotasObj = jsonObj(json, 'quotas');
    out.quotas = ProtocolParsers.parseUsageQuotas(quotasObj);
    const tierTop = ProtocolParsers.parseUsagePlanTier(jsonObj(json, 'planTier'));
    out.planTier = tierTop !== null ? tierTop : ProtocolParsers.parseUsagePlanTier(jsonObj(quotasObj, 'planTier'));
    out.health = ProtocolParsers.parseUsageHealth(jsonObj(json, 'health'));

    const sessObj = jsonObj(json, 'session');
    out.session = sessObj !== null ? ProtocolParsers.parseUsageSessionStats(sessObj) : null;

    const actArr = jsonArr(json, 'activeSessions');
    for (let i = 0; i < actArr.length; i++) {
      const o = asJsonMap(actArr[i]);
      if (o === null) {
        continue;
      }
      const parsed = ProtocolParsers.parseUsageSessionStats(o);
      if (parsed.cascadeId.trim().length > 0) {
        out.activeSessions.push(parsed);
      }
    }

    out.contextComposition = ProtocolParsers.parseContextSegments(jsonArr(json, 'contextComposition'));

    const winObj = jsonObj(json, 'windows');
    if (winObj !== null) {
      const keys: string[] = ['today', '7d', '30d', 'all', 'selected'];
      for (let i = 0; i < keys.length; i++) {
        const k = keys[i];
        const bucket = ProtocolParsers.parseWindowBucket(jsonObj(winObj, k));
        if (bucket !== null) {
          out.windows.set(k, bucket);
        }
      }
    }

    out.daily14 = ProtocolParsers.parseDailyPoints(jsonArr(json, 'daily14'));
    out.heatmapDays = ProtocolParsers.parseDailyPoints(jsonArr(json, 'heatmapDays'));

    const modelsArr = jsonArr(json, 'models');
    for (let i = 0; i < modelsArr.length; i++) {
      const m = asJsonMap(modelsArr[i]);
      if (m === null) {
        continue;
      }
      const item = new UsageModelRank();
      item.shortName = jsonStr(m, 'shortName', '');
      item.label = jsonStr(m, 'label', item.shortName.length > 0 ? item.shortName : 'Unknown');
      item.calls = jsonNum(m, 'calls', 0);
      item.totalTokens = jsonNum(m, 'totalTokens', 0);
      item.costUsd = jsonNum(m, 'costUsd', 0);
      item.tokenSharePct = jsonNum(m, 'tokenSharePct', 0);
      item.cacheHitPct = jsonNullableNum(m, 'cacheHitPct');
      item.avgTps = jsonNullableNum(m, 'avgTps');
      out.models.push(item);
    }

    const wsArr = jsonArr(json, 'workspaces');
    for (let i = 0; i < wsArr.length; i++) {
      const w = asJsonMap(wsArr[i]);
      if (w === null) {
        continue;
      }
      const item = new UsageWorkspaceRank();
      item.workspaceName = jsonStr(w, 'workspaceName', '未命名工作区');
      item.workspacePath = jsonStr(w, 'workspacePath', '');
      item.calls = jsonNum(w, 'calls', 0);
      item.sessions = jsonNum(w, 'sessions', 0);
      item.totalTokens = jsonNum(w, 'totalTokens', 0);
      item.costUsd = jsonNum(w, 'costUsd', 0);
      out.workspaces.push(item);
    }

    return out;
  }
}

// ==================== Formatting Utilities ====================

export function formatRelativeTime(isoOrMs: string): string {
  const trimmed = isoOrMs.trim();
  if (trimmed.length === 0) {
    return '';
  }
  const ts = Date.parse(trimmed);
  if (isNaN(ts)) {
    return '';
  }
  const diffSec = Math.floor((Date.now() - ts) / 1000);
  if (diffSec < 45) {
    return '刚刚';
  }
  const diffMin = Math.floor(diffSec / 60);
  if (diffMin < 60) {
    return `${diffMin} 分钟前`;
  }
  const diffHour = Math.floor(diffMin / 60);
  if (diffHour < 24) {
    return `${diffHour} 小时前`;
  }
  const diffDay = Math.floor(diffHour / 24);
  if (diffDay < 7) {
    return `${diffDay} 天前`;
  }
  const d = new Date(ts);
  const mm = String(d.getMonth() + 1).padStart(2, '0');
  const dd = String(d.getDate()).padStart(2, '0');
  return `${mm}-${dd}`;
}

export function formatCompactTokens(tokens: number): string {
  if (tokens <= 0) {
    return '0';
  }
  if (tokens >= 1000000) {
    return `${(tokens / 1000000).toFixed(2)}M`;
  }
  if (tokens >= 1000) {
    return `${(tokens / 1000).toFixed(1)}k`;
  }
  return `${Math.round(tokens)}`;
}

export function formatBytesCompact(bytes: number): string {
  if (bytes <= 0) {
    return '0 KB';
  }
  const kb = bytes / 1024;
  if (kb < 1024) {
    return `${Math.max(1, Math.round(kb))} KB`;
  }
  const mb = kb / 1024;
  return `${mb.toFixed(1)} MB`;
}

export function formatShortWorkspacePath(paths: string[]): string {
  if (paths.length === 0) {
    return '桌面本地工作区';
  }
  const raw = paths[0].replace(/\\/g, '/');
  const parts = raw.split('/').filter((seg: string): boolean => seg.length > 0);
  if (parts.length <= 2) {
    return raw;
  }
  return `…/${parts[parts.length - 2]}/${parts[parts.length - 1]}`;
}
