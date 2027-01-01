import { common } from '@kit.AbilityKit';
import {
  AppDestination,
  AppPreferences,
  BridgeStatus,
  ChatFontSize,
  ChatSessionTelemetry,
  ConnectedClientInfo,
  ConversationItem,
  DeliveryItem,
  HomeNavigationMode,
  ImageViewerState,
  MainTab,
  MediaAttachment,
  MonitorModule,
  PendingImageItem,
  PlanBadgeStyle,
  ProjectItem,
  TargetMode,
  TaskCompletedBanner,
  ThemeMode,
  TranscriptMessage,
  UsageActiveConversation,
  UsageLiveSnapshot,
  UsageOverviewResponse,
  formatBytesCompact,
} from '../model/Models';
import { ApiClient } from '../service/ApiClient';
import { HarmonyNativeService } from '../service/HarmonyNativeService';
import { PairingUrlParser } from '../service/PairingUrlParser';
import { StorageService } from '../service/StorageService';
import { WsClient, WsEventListener } from '../service/WsClient';

const MAX_PENDING_IMAGES: number = 6;

/**
 * Observable immutable-style UI state snapshot consumed by Index.ets & all 7 views via @ObjectLink.
 */
@Observed
export class AppUiState {
  revision: number = 0;
  initialized: boolean = false;

  // Safe area & system environment
  statusBarHeightVp: number = 36;
  navIndicatorHeightVp: number = 24;
  keyboardHeightVp: number = 0;
  systemDark: boolean = false;
  deviceModel: string = 'HarmonyOS';

  // Preferences & navigation
  preferences: AppPreferences = new AppPreferences();
  activeTab: MainTab = MainTab.MESSAGES;
  destination: AppDestination = AppDestination.PAIRING;
  isDrawerOpen: boolean = false;
  drawerHighlightedProjectId: string = '';
  drawerSearchQuery: string = '';
  showQueueSheet: boolean = false;

  // Pairing
  serverInput: string = '';
  pinInput: string = '';
  pairingError: string = '';
  isPairing: boolean = false;
  baseUrl: string = '';

  // Connection & directory
  wsConnected: boolean = false;
  bridgeStatus: BridgeStatus | null = null;
  conversations: ConversationItem[] = [];
  projects: ProjectItem[] = [];
  activeDesktopConvId: string = '';
  projectSearchQuery: string = '';
  activeProjectId: string = '';
  projectConvSearchQuery: string = '';
  isRefreshingHome: boolean = false;

  // Active chat & composer
  currentConvId: string = '';
  currentConvTitle: string = '';
  currentConvProjectId: string = '';
  currentConvProjectName: string = '';
  isLoadingMessages: boolean = false;
  messages: TranscriptMessage[] = [];
  deliveryItems: DeliveryItem[] = [];
  queueItems: DeliveryItem[] = [];
  isLoadingQueue: boolean = false;
  targetMode: TargetMode = TargetMode.CONTINUE;
  composerText: string = '';
  pendingImages: PendingImageItem[] = [];
  uploadProgressText: string = '';
  isSending: boolean = false;
  isSavingImage: boolean = false;

  // Overlays & banners
  imageViewer: ImageViewerState | null = null;
  toastMessage: string = '';
  activeTaskBanner: TaskCompletedBanner | null = null;

  // Usage monitor & per-session telemetry
  usageSnapshot: UsageLiveSnapshot | null = null;
  usageOverview: UsageOverviewResponse | null = null;
  usageRange: string = '7d';
  isLoadingUsage: boolean = false;
  isRefreshingUsage: boolean = false;
  usageError: string = '';
  currentChatTelemetry: ChatSessionTelemetry | null = null;

  // Maintenance & AppGallery compliance
  imageCacheSizeLabel: string = '0 KB';
  appUpdateStatusMessage: string = '';
  isCheckingAppUpdate: boolean = false;

  // Cached authenticated image map revision (for media image re-render triggers)
  mediaCacheVersion: number = 0;

  isDarkTheme(): boolean {
    if (this.preferences.themeMode === ThemeMode.DARK) {
      return true;
    }
    if (this.preferences.themeMode === ThemeMode.LIGHT) {
      return false;
    }
    return this.systemDark;
  }

  getHomeNavigationMode(): HomeNavigationMode {
    return this.preferences.homeNavigationMode;
  }

  isDrawerMode(): boolean {
    return this.preferences.homeNavigationMode === HomeNavigationMode.DRAWER;
  }

  isWorkspaceMode(): boolean {
    return this.preferences.homeNavigationMode === HomeNavigationMode.WORKSPACE;
  }

  isViewingChat(): boolean {
    return (
      this.destination === AppDestination.CHAT ||
      (this.destination === AppDestination.HOME &&
        this.activeTab === MainTab.MESSAGES &&
        this.isDrawerMode())
    );
  }

  shouldShowFloatingNavBar(): boolean {
    return this.destination === AppDestination.HOME && this.keyboardHeightVp < 60;
  }

  getFloatingNavBottomOffsetVp(): number {
    return Math.max(16, this.navIndicatorHeightVp + 6);
  }

  getNavBarClearanceVp(): number {
    if (!this.shouldShowFloatingNavBar()) {
      return 0;
    }
    return this.getFloatingNavBottomOffsetVp() + 54 + 10;
  }

  getConnectedClients(): ConnectedClientInfo[] {
    if (this.bridgeStatus !== null) {
      return this.bridgeStatus.connectedClients;
    }
    return [];
  }

  getConnectedClientsCount(): number {
    const reported = this.bridgeStatus !== null ? this.bridgeStatus.connectedClients.length : 0;
    if (reported > 0) {
      return reported;
    }
    return this.wsConnected ? 1 : 0;
  }

  getPendingQueueCount(): number {
    if (this.bridgeStatus !== null && this.bridgeStatus.queuedCount > 0) {
      return this.bridgeStatus.queuedCount;
    }
    let count = 0;
    for (let i = 0; i < this.queueItems.length; i++) {
      const st = this.queueItems[i].status;
      if (st === 'queued' || st === 'dispatching') {
        count += 1;
      }
    }
    return count;
  }

  getAllowMobileSend(): boolean {
    return this.bridgeStatus !== null ? this.bridgeStatus.allowMobileSend : true;
  }

  getAutoInjectOnPanel(): boolean {
    return this.bridgeStatus !== null ? this.bridgeStatus.autoInjectOnPanel : true;
  }

  getWaitUntilDesktopIdle(): boolean {
    return this.bridgeStatus !== null ? this.bridgeStatus.waitUntilDesktopIdle : true;
  }

  hasRunningConversation(): boolean {
    for (let i = 0; i < this.conversations.length; i++) {
      if (this.conversations[i].runState === 'RUN_STATE_RUNNING') {
        return true;
      }
    }
    if (this.usageSnapshot !== null && this.usageSnapshot.runningCount > 0) {
      return true;
    }
    if (this.usageOverview !== null && this.usageOverview.runningCount > 0) {
      return true;
    }
    return false;
  }

  isCurrentConversationRunning(): boolean {
    if (this.currentConvId.trim().length === 0) {
      return false;
    }
    const targetLower = this.currentConvId.toLowerCase();
    for (let i = 0; i < this.conversations.length; i++) {
      const c = this.conversations[i];
      if (c.id === this.currentConvId && c.runState === 'RUN_STATE_RUNNING') {
        return true;
      }
    }
    if (this.usageSnapshot !== null) {
      for (let i = 0; i < this.usageSnapshot.activeSessions.length; i++) {
        const s = this.usageSnapshot.activeSessions[i];
        if (s.cascadeId.toLowerCase() === targetLower && s.isRunning) {
          return true;
        }
      }
      if (
        this.usageSnapshot.activeConversation !== null &&
        this.usageSnapshot.activeConversation.cascadeId.toLowerCase() === targetLower &&
        this.usageSnapshot.activeConversation.isRunning
      ) {
        return true;
      }
    }
    return false;
  }

  isCurrentConversationActiveOnDesktop(): boolean {
    return (
      this.currentConvId.trim().length > 0 &&
      this.activeDesktopConvId.trim().length > 0 &&
      this.currentConvId === this.activeDesktopConvId
    );
  }

  getActiveProject(): ProjectItem | null {
    for (let i = 0; i < this.projects.length; i++) {
      if (this.projects[i].id === this.activeProjectId) {
        return this.projects[i];
      }
    }
    return null;
  }

  getDisplayServerHost(): string {
    const fromStatus =
      this.bridgeStatus !== null && this.bridgeStatus.baseUrl.trim().length > 0
        ? this.bridgeStatus.baseUrl
        : this.baseUrl;
    const host = PairingUrlParser.displayHost(fromStatus);
    return host.length > 0 ? host : 'LAN Bridge';
  }

  getStatusLabel(): string {
    return this.wsConnected ? '在线' : '未在线';
  }

  getPlanTierLabel(): string {
    if (
      this.usageSnapshot !== null &&
      this.usageSnapshot.planTier !== null &&
      this.usageSnapshot.planTier.displayLabel.trim().length > 0
    ) {
      return this.usageSnapshot.planTier.displayLabel.trim();
    }
    if (
      this.usageOverview !== null &&
      this.usageOverview.planTier !== null &&
      this.usageOverview.planTier.displayLabel.trim().length > 0
    ) {
      return this.usageOverview.planTier.displayLabel.trim();
    }
    return '';
  }

  clone(): AppUiState {
    const n = new AppUiState();
    n.revision = this.revision + 1;
    n.initialized = this.initialized;

    n.statusBarHeightVp = this.statusBarHeightVp;
    n.navIndicatorHeightVp = this.navIndicatorHeightVp;
    n.keyboardHeightVp = this.keyboardHeightVp;
    n.systemDark = this.systemDark;
    n.deviceModel = this.deviceModel;

    n.preferences = this.preferences.clone();
    n.activeTab = this.activeTab;
    n.destination = this.destination;
    n.isDrawerOpen = this.isDrawerOpen;
    n.drawerHighlightedProjectId = this.drawerHighlightedProjectId;
    n.drawerSearchQuery = this.drawerSearchQuery;
    n.showQueueSheet = this.showQueueSheet;

    n.serverInput = this.serverInput;
    n.pinInput = this.pinInput;
    n.pairingError = this.pairingError;
    n.isPairing = this.isPairing;
    n.baseUrl = this.baseUrl;

    n.wsConnected = this.wsConnected;
    n.bridgeStatus = this.bridgeStatus;
    n.conversations = this.conversations.slice();
    n.projects = this.projects.slice();
    n.activeDesktopConvId = this.activeDesktopConvId;
    n.projectSearchQuery = this.projectSearchQuery;
    n.activeProjectId = this.activeProjectId;
    n.projectConvSearchQuery = this.projectConvSearchQuery;
    n.isRefreshingHome = this.isRefreshingHome;

    n.currentConvId = this.currentConvId;
    n.currentConvTitle = this.currentConvTitle;
    n.currentConvProjectId = this.currentConvProjectId;
    n.currentConvProjectName = this.currentConvProjectName;
    n.isLoadingMessages = this.isLoadingMessages;
    n.messages = this.messages.slice();
    n.deliveryItems = this.deliveryItems.slice();
    n.queueItems = this.queueItems.slice();
    n.isLoadingQueue = this.isLoadingQueue;
    n.targetMode = this.targetMode;
    n.composerText = this.composerText;
    n.pendingImages = this.pendingImages.slice();
    n.uploadProgressText = this.uploadProgressText;
    n.isSending = this.isSending;
    n.isSavingImage = this.isSavingImage;

    n.imageViewer = this.imageViewer;
    n.toastMessage = this.toastMessage;
    n.activeTaskBanner = this.activeTaskBanner;

    n.usageSnapshot = this.usageSnapshot;
    n.usageOverview = this.usageOverview;
    n.usageRange = this.usageRange;
    n.isLoadingUsage = this.isLoadingUsage;
    n.isRefreshingUsage = this.isRefreshingUsage;
    n.usageError = this.usageError;
    n.currentChatTelemetry = this.currentChatTelemetry;

    n.imageCacheSizeLabel = this.imageCacheSizeLabel;
    n.appUpdateStatusMessage = this.appUpdateStatusMessage;
    n.isCheckingAppUpdate = this.isCheckingAppUpdate;
    n.mediaCacheVersion = this.mediaCacheVersion;
    return n;
  }
}

export type AppStateListener = (nextState: AppUiState) => void;

export class AppStore {
  private static instance: AppStore | null = null;

  static getInstance(): AppStore {
    if (AppStore.instance === null) {
      AppStore.instance = new AppStore();
    }
    return AppStore.instance;
  }

  private readonly storage: StorageService = new StorageService();
  private readonly apiClient: ApiClient = new ApiClient();
  private readonly wsClient: WsClient = new WsClient();
  private readonly nativeService: HarmonyNativeService = new HarmonyNativeService();

  private state: AppUiState = new AppUiState();
  private listeners: AppStateListener[] = [];

  private accessToken: string = '';
  private seenStepIds: Set<string> = new Set<string>();
  private mediaUriCache: Map<string, string> = new Map<string, string>();
  private mediaFetchInFlight: Set<string> = new Set<string>();

  private chatReturnDestination: AppDestination = AppDestination.HOME;
  private drawerExplicitNewChat: boolean = false;
  private usagePollTimerId: number = -1;
  private usageRefreshSeq: number = 0;
  private taskBannerTimerId: number = -1;
  private toastTimerId: number = -1;
  private lastChatTelemetryFetchMs: number = 0;
  private initStarted: boolean = false;

  private constructor() {
    this.setupWsListener();
  }

  getState(): AppUiState {
    return this.state;
  }

  getAccessToken(): string {
    return this.accessToken;
  }

  subscribe(listener: AppStateListener): () => void {
    this.listeners.push(listener);
    return (): void => {
      const idx = this.listeners.indexOf(listener);
      if (idx >= 0) {
        this.listeners.splice(idx, 1);
      }
    };
  }

  private emit(): void {
    const next = this.state.clone();
    this.state = next;
    for (let i = 0; i < this.listeners.length; i++) {
      this.listeners[i](next);
    }
  }

  async init(context: common.UIAbilityContext): Promise<void> {
    this.nativeService.init(context);
    if (this.initStarted) {
      return;
    }
    this.initStarted = true;

    this.wsClient.setClientName(this.nativeService.getClientName());
    this.state.deviceModel = this.nativeService.getDeviceModel();

    await this.storage.init(context);
    const prefs = await this.storage.loadPreferences();
    const lastServer = await this.storage.loadLastServerInput();
    const saved = await this.storage.loadPairing();

    this.wsClient.setAutoReconnectEnabled(prefs.autoReconnectEnabled);
    this.state.preferences = prefs;
    this.state.targetMode = prefs.defaultTargetMode;
    this.state.serverInput = lastServer;
    this.state.imageCacheSizeLabel = formatBytesCompact(this.nativeService.computeImageCacheBytes());
    this.state.initialized = true;

    if (saved !== null) {
      this.accessToken = saved.accessToken;
      this.state.baseUrl = saved.baseUrl;
      this.state.serverInput = PairingUrlParser.displayHost(saved.baseUrl);
      this.state.destination = AppDestination.HOME;
    }
    this.emit();
    this.syncSystemBarColors();

    if (saved !== null) {
      this.bootstrapSession();
    }
  }

  dispose(): void {
    this.stopUsagePolling();
    this.clearTaskBannerTimer();
    this.clearToastTimer();
    this.wsClient.disconnect();
  }

  // ==================== System Environment ====================

  setSafeAreaInsets(topVp: number, bottomVp: number): void {
    const safeTop = Math.max(0, Math.round(topVp));
    const safeBottom = Math.max(0, Math.round(bottomVp));
    if (this.state.statusBarHeightVp === safeTop && this.state.navIndicatorHeightVp === safeBottom) {
      return;
    }
    this.state.statusBarHeightVp = safeTop;
    this.state.navIndicatorHeightVp = safeBottom;
    this.emit();
  }

  setKeyboardHeight(heightVp: number): void {
    const safeH = Math.max(0, Math.round(heightVp));
    if (this.state.keyboardHeightVp === safeH) {
      return;
    }
    this.state.keyboardHeightVp = safeH;
    this.emit();
  }

  setSystemDark(isDark: boolean): void {
    if (this.state.systemDark === isDark) {
      return;
    }
    this.state.systemDark = isDark;
    this.emit();
    this.syncSystemBarColors();
  }

  private syncSystemBarColors(): void {
    this.nativeService.syncSystemBars(this.state.isDarkTheme());
  }

  // ==================== Pairing & Connection ====================

  setServerInput(value: string): void {
    this.state.serverInput = value;
    this.state.pairingError = '';
    this.emit();
  }

  setPinInput(value: string): void {
    const digits = value.replace(/[^0-9]/g, '').slice(0, 6);
    this.state.pinInput = digits;
    this.state.pairingError = '';
    this.emit();
  }

  async connectWithQr(): Promise<void> {
    this.state.pairingError = '';
    this.emit();
    const raw = await this.nativeService.scanQrCode();
    if (raw === null || raw.trim().length === 0) {
      return;
    }
    await this.handleQrPayload(raw);
  }

  async handleQrPayload(rawPayload: string): Promise<void> {
    const parsed = PairingUrlParser.parsePairingPayload(rawPayload);
    if (parsed === null) {
      this.state.pairingError = '无法识别该二维码，请扫描电脑端 AgyPocket 侧边栏二维码';
      this.emit();
      return;
    }
    if (!parsed.isPrivateLan) {
      this.state.pairingError = '出于安全限制，仅允许连接局域网私网段（192.168 / 10 / 172.16 / 100.64）';
      this.emit();
      return;
    }

    const hostDisplay = PairingUrlParser.displayHost(parsed.baseUrl);
    await this.storage.saveLastServerInput(hostDisplay);
    this.state.serverInput = hostDisplay;
    this.state.pairingError = '';
    this.emit();

    if (parsed.token.length > 0) {
      await this.connectWithDirectToken(parsed.baseUrl, parsed.token);
    } else {
      this.state.destination = AppDestination.PAIRING;
      this.state.pairingError = '已填入服务器地址，请输入电脑端显示的 6 位配对码';
      this.emit();
    }
  }

  async submitPairing(): Promise<void> {
    if (this.state.isPairing) {
      return;
    }
    const rawServer = this.state.serverInput.trim();
    if (rawServer.length === 0) {
      this.state.pairingError = '请输入电脑局域网地址，或点击上方扫码一键连接';
      this.emit();
      return;
    }

    const parsed = PairingUrlParser.parsePairingPayload(rawServer);
    if (parsed === null) {
      this.state.pairingError = '服务器地址格式无效，例如 192.168.1.5:18766';
      this.emit();
      return;
    }
    if (!parsed.isPrivateLan) {
      this.state.pairingError = '仅允许连接局域网私网地址，请检查电脑 IP';
      this.emit();
      return;
    }

    if (parsed.token.length > 0) {
      await this.connectWithDirectToken(parsed.baseUrl, parsed.token);
      return;
    }

    const pin = this.state.pinInput.trim();
    if (!/^\d{6}$/.test(pin)) {
      this.state.pairingError = '请输入 6 位数字配对码';
      this.emit();
      return;
    }

    this.state.isPairing = true;
    this.state.pairingError = '';
    this.emit();
    await this.storage.saveLastServerInput(PairingUrlParser.displayHost(parsed.baseUrl));

    const res = await this.apiClient.pairWithPin(parsed.baseUrl, pin);
    if (res.ok && res.data !== null) {
      const serverChanged = this.state.baseUrl.toLowerCase() !== parsed.baseUrl.toLowerCase();
      this.accessToken = res.data;
      await this.storage.savePairing(parsed.baseUrl, res.data);
      this.applyConnectedTransition(parsed.baseUrl, null, serverChanged);
      this.bootstrapSession();
    } else {
      this.state.isPairing = false;
      this.state.pairingError = res.error.length > 0 ? res.error : '配对失败，请确认 PIN 正确';
      this.emit();
    }
  }

  private async connectWithDirectToken(baseUrl: string, token: string): Promise<void> {
    this.state.isPairing = true;
    this.state.pairingError = '';
    this.emit();

    const statusRes = await this.apiClient.getStatus(baseUrl, token);
    if (statusRes.ok && statusRes.data !== null) {
      const serverChanged = this.state.baseUrl.toLowerCase() !== baseUrl.toLowerCase();
      this.accessToken = token;
      await this.storage.savePairing(baseUrl, token);
      this.applyConnectedTransition(baseUrl, statusRes.data, serverChanged);
      await this.loadDirectoryInternal(false);
      this.fetchInitialUsageTelemetry();
      this.fetchQueue(true);
      this.wsClient.connect(baseUrl, token);
    } else if (statusRes.unauthorized) {
      this.state.isPairing = false;
      this.state.pairingError = '二维码凭证已过期或电脑端已重置密钥，请重新扫码或输入 6 位配对码';
      this.emit();
    } else {
      this.state.isPairing = false;
      this.state.pairingError = statusRes.error;
      this.emit();
    }
  }

  private applyConnectedTransition(
    baseUrl: string,
    status: BridgeStatus | null,
    serverChanged: boolean,
  ): void {
    if (serverChanged) {
      this.seenStepIds.clear();
      this.mediaUriCache.clear();
      this.drawerExplicitNewChat = false;
      this.state.currentConvId = '';
      this.state.currentConvTitle = '';
      this.state.currentConvProjectId = '';
      this.state.currentConvProjectName = '';
      this.state.messages = [];
      this.state.deliveryItems = [];
      this.state.queueItems = [];
      this.state.currentChatTelemetry = null;
    }
    this.state.isPairing = false;
    this.state.baseUrl = baseUrl;
    if (status !== null) {
      this.state.bridgeStatus = status;
      if (status.activeConversationId.trim().length > 0) {
        this.state.activeDesktopConvId = status.activeConversationId;
      }
    }
    this.state.pinInput = '';
    this.state.pairingError = '';
    this.state.destination = AppDestination.HOME;
    this.state.activeTab = MainTab.MESSAGES;
    this.state.isDrawerOpen = false;
    this.state.drawerHighlightedProjectId = '';
    this.emit();
    this.syncKeepScreenAwake();
  }

  private async bootstrapSession(): Promise<void> {
    const baseUrl = this.state.baseUrl;
    if (baseUrl.trim().length === 0 || this.accessToken.trim().length === 0) {
      return;
    }
    const statusRes = await this.apiClient.getStatus(baseUrl, this.accessToken);
    if (statusRes.ok && statusRes.data !== null) {
      this.state.bridgeStatus = statusRes.data;
      if (statusRes.data.activeConversationId.trim().length > 0) {
        this.state.activeDesktopConvId = statusRes.data.activeConversationId;
      }
      this.emit();
    } else if (statusRes.unauthorized) {
      await this.handleUnauthorized(statusRes.error);
      return;
    } else if (statusRes.error.length > 0) {
      this.showToast(statusRes.error);
    }

    await this.loadDirectoryInternal(false);
    this.fetchInitialUsageTelemetry();
    this.fetchQueue(true);
    this.wsClient.connect(baseUrl, this.accessToken);
  }

  async disconnectPairing(): Promise<void> {
    this.stopUsagePolling();
    this.wsClient.disconnect();
    await this.storage.clearToken();
    this.accessToken = '';
    this.seenStepIds.clear();
    this.mediaUriCache.clear();
    this.drawerExplicitNewChat = false;

    this.state.destination = AppDestination.PAIRING;
    this.state.activeTab = MainTab.MESSAGES;
    this.state.isDrawerOpen = false;
    this.state.drawerHighlightedProjectId = '';
    this.state.drawerSearchQuery = '';
    this.state.showQueueSheet = false;
    this.state.wsConnected = false;
    this.state.pairingError = '已主动断开配对';
    this.state.imageViewer = null;
    this.state.conversations = [];
    this.state.projects = [];
    this.state.currentConvId = '';
    this.state.currentConvTitle = '';
    this.state.currentConvProjectId = '';
    this.state.currentConvProjectName = '';
    this.state.messages = [];
    this.state.deliveryItems = [];
    this.state.queueItems = [];
    this.state.pendingImages = [];
    this.state.usageSnapshot = null;
    this.state.usageOverview = null;
    this.state.currentChatTelemetry = null;
    this.state.isLoadingUsage = false;
    this.state.isRefreshingUsage = false;
    this.emit();
    this.syncKeepScreenAwake();
  }

  private async handleUnauthorized(message: string): Promise<void> {
    this.stopUsagePolling();
    this.wsClient.disconnect();
    await this.storage.clearToken();
    this.accessToken = '';
    this.drawerExplicitNewChat = false;

    this.state.destination = AppDestination.PAIRING;
    this.state.isDrawerOpen = false;
    this.state.drawerHighlightedProjectId = '';
    this.state.showQueueSheet = false;
    this.state.wsConnected = false;
    this.state.imageViewer = null;
    this.state.pairingError =
      message.trim().length > 0 ? message : '配对凭证已失效，请重新扫码或输入配对码';
    this.emit();
    this.syncKeepScreenAwake();
  }

  // ==================== Dual-Mode Navigation & Side Drawer ====================

  setHomeNavigationMode(mode: HomeNavigationMode): void {
    if (this.state.preferences.homeNavigationMode === mode) {
      if (this.state.isDrawerOpen) {
        this.closeDrawer();
      }
      return;
    }
    this.updatePrefs((p: AppPreferences) => {
      p.homeNavigationMode = mode;
    });

    if (mode === HomeNavigationMode.DRAWER) {
      const wasInSub =
        this.state.destination === AppDestination.CHAT ||
        this.state.destination === AppDestination.PROJECT_DETAIL;
      this.state.isDrawerOpen = false;
      this.state.drawerHighlightedProjectId = '';
      if (wasInSub) {
        this.state.destination = AppDestination.HOME;
        this.state.activeTab = MainTab.MESSAGES;
      }
      this.emit();
      this.ensureDrawerConversationSelected(false);
    } else {
      this.state.isDrawerOpen = false;
      this.state.drawerHighlightedProjectId = '';
      this.emit();
      if (!this.state.isViewingChat()) {
        this.wsClient.unsubscribe();
      }
    }
    this.syncKeepScreenAwake();
  }

  selectTab(tab: MainTab): void {
    this.state.activeTab = tab;
    this.state.isDrawerOpen = false;
    this.state.drawerHighlightedProjectId = '';
    this.emit();

    if (tab === MainTab.MONITOR) {
      this.refreshUsage(false, false);
      this.restartUsagePolling();
    } else if (tab === MainTab.SETTINGS) {
      this.stopUsagePolling();
      this.refreshImageCacheSize();
      this.fetchQueue(true);
    } else {
      this.stopUsagePolling();
      this.wsClient.requestUsageRefresh();
      if (this.state.isDrawerMode()) {
        if (this.state.currentConvId.trim().length === 0 && !this.drawerExplicitNewChat) {
          this.ensureDrawerConversationSelected(false);
        } else if (this.state.currentConvId.trim().length > 0) {
          this.wsClient.subscribe(this.state.currentConvId);
        }
      }
    }
    this.syncKeepScreenAwake();
  }

  goToHomeTab(): void {
    this.stopUsagePolling();
    this.state.destination = AppDestination.HOME;
    this.state.activeTab = MainTab.MESSAGES;
    this.state.isDrawerOpen = false;
    this.state.drawerHighlightedProjectId = '';
    this.emit();

    this.wsClient.requestUsageRefresh();
    if (this.state.isDrawerMode()) {
      if (this.state.currentConvId.trim().length === 0 && !this.drawerExplicitNewChat) {
        this.ensureDrawerConversationSelected(false);
      } else if (this.state.currentConvId.trim().length > 0) {
        this.wsClient.subscribe(this.state.currentConvId);
      }
    } else {
      this.wsClient.unsubscribe();
      if (this.state.projects.length === 0) {
        this.loadDirectoryInternal(false);
      }
    }
    this.syncKeepScreenAwake();
  }

  openDrawer(highlightProjectId: string = ''): void {
    if (this.state.destination === AppDestination.PAIRING) {
      return;
    }
    this.state.isDrawerOpen = true;
    if (highlightProjectId.trim().length > 0) {
      this.state.drawerHighlightedProjectId = highlightProjectId;
    }
    this.emit();
    this.fetchQueue(true);
  }

  closeDrawer(): void {
    if (!this.state.isDrawerOpen && this.state.drawerHighlightedProjectId.length === 0) {
      return;
    }
    this.state.isDrawerOpen = false;
    this.state.drawerHighlightedProjectId = '';
    this.emit();
  }

  toggleDrawer(): void {
    if (this.state.isDrawerOpen) {
      this.closeDrawer();
    } else {
      this.openDrawer();
    }
  }

  setDrawerSearchQuery(query: string): void {
    this.state.drawerSearchQuery = query;
    this.emit();
  }

  setProjectSearchQuery(query: string): void {
    this.state.projectSearchQuery = query;
    this.emit();
  }

  setProjectConvSearchQuery(query: string): void {
    this.state.projectConvSearchQuery = query;
    this.emit();
  }

  openProjectDetail(projectId: string): void {
    this.state.activeProjectId = projectId;
    this.state.projectConvSearchQuery = '';
    this.state.destination = AppDestination.PROJECT_DETAIL;
    this.state.isDrawerOpen = false;
    this.state.drawerHighlightedProjectId = '';
    this.emit();
    this.fetchQueue(true);
    this.syncKeepScreenAwake();
  }

  openProjectFromMonitor(projectId: string): void {
    let matched: ProjectItem | null = null;
    for (let i = 0; i < this.state.projects.length; i++) {
      if (this.state.projects[i].id === projectId) {
        matched = this.state.projects[i];
        break;
      }
    }
    if (matched === null) {
      this.showToast('当前对话目录中暂未找到该项目');
      return;
    }
    this.stopUsagePolling();
    if (this.state.isDrawerMode()) {
      this.state.destination = AppDestination.HOME;
      this.state.activeTab = MainTab.MESSAGES;
      this.state.isDrawerOpen = true;
      this.state.drawerHighlightedProjectId = matched.id;
      this.emit();
      if (this.state.currentConvId.trim().length === 0 && !this.drawerExplicitNewChat) {
        this.ensureDrawerConversationSelected(false);
      }
      this.fetchQueue(true);
    } else {
      this.state.activeTab = MainTab.MESSAGES;
      this.state.activeProjectId = matched.id;
      this.state.projectConvSearchQuery = '';
      this.state.destination = AppDestination.PROJECT_DETAIL;
      this.state.isDrawerOpen = false;
      this.state.drawerHighlightedProjectId = '';
      this.emit();
      this.fetchQueue(true);
    }
  }

  openProjectFromUsageRank(workspaceName: string, workspacePath: string): void {
    const normPath = workspacePath.replace(/\\/g, '/').replace(/\/+$/, '').toLowerCase();
    const normName = workspaceName.trim().toLowerCase();
    let matchedId = '';

    for (let i = 0; i < this.state.projects.length; i++) {
      const p = this.state.projects[i];
      let hit = p.name.trim().toLowerCase() === normName;
      if (!hit && normPath.length > 0) {
        for (let j = 0; j < p.workspacePaths.length; j++) {
          const clean = p.workspacePaths[j].replace(/\\/g, '/').replace(/\/+$/, '').toLowerCase();
          if (clean === normPath || clean.endsWith(`/${normName}`)) {
            hit = true;
            break;
          }
        }
      }
      if (hit) {
        matchedId = p.id;
        break;
      }
    }

    if (matchedId.length > 0) {
      this.openProjectFromMonitor(matchedId);
    } else {
      this.showToast(`当前对话目录中暂未匹配到项目「${workspaceName}」`);
    }
  }

  navigateBackToHome(): void {
    if (!this.state.isDrawerMode()) {
      this.wsClient.unsubscribe();
    }
    this.state.destination = AppDestination.HOME;
    this.state.projectConvSearchQuery = '';
    this.state.isDrawerOpen = false;
    this.emit();
    this.loadDirectoryInternal(false);
    this.syncKeepScreenAwake();
  }

  selectConversation(
    conversationId: string,
    projectId: string = '',
    fromProjectDetail: boolean = false,
  ): void {
    this.openConversationInternal(conversationId, false, projectId, fromProjectDetail);
  }

  startNewChat(projectId: string = '', fromProjectDetail: boolean = false): void {
    const resolvedPid = projectId.trim().length > 0 ? projectId : this.state.currentConvProjectId;
    this.openConversationInternal('', true, resolvedPid, fromProjectDetail);
  }

  navigateBackFromChat(): void {
    this.wsClient.unsubscribe();
    const targetDest =
      this.chatReturnDestination === AppDestination.PROJECT_DETAIL &&
      this.state.activeProjectId.trim().length > 0
        ? AppDestination.PROJECT_DETAIL
        : AppDestination.HOME;
    this.state.destination = targetDest;
    this.state.pendingImages = [];
    this.state.uploadProgressText = '';
    this.emit();
    this.loadDirectoryInternal(false);
    this.syncKeepScreenAwake();
  }

  /**
   * Handles HarmonyOS system back gesture/button cleanly by priority:
   * ImageViewer -> QueueSheet -> SideDrawer -> Secondary Chat -> ProjectDetail -> non-home Tab.
   */
  handleBackPress(): boolean {
    if (this.state.imageViewer !== null) {
      this.closeImageViewer();
      return true;
    }
    if (this.state.showQueueSheet) {
      this.closeQueueSheet();
      return true;
    }
    if (this.state.isDrawerOpen) {
      this.closeDrawer();
      return true;
    }
    if (this.state.destination === AppDestination.CHAT) {
      this.navigateBackFromChat();
      return true;
    }
    if (this.state.destination === AppDestination.PROJECT_DETAIL) {
      this.navigateBackToHome();
      return true;
    }
    if (this.state.destination === AppDestination.HOME && this.state.activeTab !== MainTab.MESSAGES) {
      this.selectTab(MainTab.MESSAGES);
      return true;
    }
    return false;
  }

  private openConversationInternal(
    conversationId: string,
    newMode: boolean,
    projectId: string,
    fromProjectDetail: boolean,
  ): void {
    this.drawerExplicitNewChat = newMode || conversationId.trim().length === 0;

    if (this.state.isDrawerMode() && !fromProjectDetail) {
      if (
        !newMode &&
        conversationId.trim().length > 0 &&
        conversationId === this.state.currentConvId &&
        this.state.messages.length > 0
      ) {
        this.state.destination = AppDestination.HOME;
        this.state.activeTab = MainTab.MESSAGES;
        this.state.isDrawerOpen = false;
        this.state.drawerHighlightedProjectId = '';
        this.emit();
        this.wsClient.subscribe(conversationId);
        this.fetchChatSessionTelemetry(conversationId, false);
        return;
      }
      this.bindConversation(
        conversationId,
        newMode,
        projectId,
        AppDestination.HOME,
        MainTab.MESSAGES,
        true,
      );
      return;
    }

    this.chatReturnDestination = fromProjectDetail
      ? AppDestination.PROJECT_DETAIL
      : AppDestination.HOME;
    this.bindConversation(
      conversationId,
      newMode,
      projectId,
      AppDestination.CHAT,
      this.state.activeTab,
      true,
    );
  }

  private bindConversation(
    conversationId: string,
    newMode: boolean,
    projectId: string,
    targetDestination: AppDestination,
    targetTab: MainTab,
    closeDrawerAfter: boolean,
  ): void {
    this.seenStepIds.clear();

    let foundConv: ConversationItem | null = null;
    for (let i = 0; i < this.state.conversations.length; i++) {
      if (this.state.conversations[i].id === conversationId) {
        foundConv = this.state.conversations[i];
        break;
      }
    }

    let resolvedPid = projectId;
    if (foundConv !== null && foundConv.projectId.trim().length > 0) {
      resolvedPid = foundConv.projectId;
    } else if (resolvedPid.trim().length === 0) {
      resolvedPid = this.state.activeProjectId;
    }

    let resolvedPName = foundConv !== null ? foundConv.projectName : '';
    if (resolvedPName.trim().length === 0 && resolvedPid.trim().length > 0) {
      for (let i = 0; i < this.state.projects.length; i++) {
        if (this.state.projects[i].id === resolvedPid) {
          resolvedPName = this.state.projects[i].name;
          break;
        }
      }
    }

    const defaultTarget =
      newMode || conversationId.trim().length === 0
        ? TargetMode.NEW
        : this.state.preferences.defaultTargetMode;

    this.state.destination = targetDestination;
    this.state.activeTab = targetTab;
    if (closeDrawerAfter) {
      this.state.isDrawerOpen = false;
      this.state.drawerHighlightedProjectId = '';
    }
    this.state.currentConvId = conversationId;
    if (conversationId.trim().length === 0) {
      this.state.currentConvTitle = '新建对话';
    } else if (foundConv !== null && foundConv.title.trim().length > 0) {
      this.state.currentConvTitle = foundConv.title;
    } else {
      this.state.currentConvTitle = `会话 ${conversationId.slice(0, 8)}`;
    }
    this.state.currentConvProjectId = resolvedPid;
    this.state.currentConvProjectName = resolvedPName;
    this.state.targetMode = defaultTarget;
    this.state.messages = [];
    this.state.deliveryItems = [];
    this.state.pendingImages = [];
    this.state.uploadProgressText = '';
    this.state.isLoadingMessages = conversationId.trim().length > 0;
    this.state.currentChatTelemetry = null;
    this.emit();
    this.syncKeepScreenAwake();

    if (conversationId.trim().length === 0) {
      this.wsClient.unsubscribe();
      return;
    }

    this.wsClient.subscribe(conversationId);
    this.fetchConversationMessages(conversationId);
    this.fetchChatSessionTelemetry(conversationId, false);
  }

  private resolveAutoConversationId(): string {
    const activeDesktop = this.state.activeDesktopConvId;
    if (activeDesktop.trim().length > 0) {
      for (let i = 0; i < this.state.conversations.length; i++) {
        if (this.state.conversations[i].id === activeDesktop) {
          return activeDesktop;
        }
      }
    }

    let bestRunningId = '';
    let bestRunningTime = '';
    let bestAnyId = '';
    let bestAnyTime = '';

    for (let i = 0; i < this.state.conversations.length; i++) {
      const c = this.state.conversations[i];
      if (c.runState === 'RUN_STATE_RUNNING') {
        if (bestRunningId.length === 0 || c.updateTime > bestRunningTime) {
          bestRunningId = c.id;
          bestRunningTime = c.updateTime;
        }
      }
      if (bestAnyId.length === 0 || c.updateTime > bestAnyTime) {
        bestAnyId = c.id;
        bestAnyTime = c.updateTime;
      }
    }

    return bestRunningId.length > 0 ? bestRunningId : bestAnyId;
  }

  private ensureDrawerConversationSelected(force: boolean): void {
    if (!this.state.isDrawerMode() || this.state.destination === AppDestination.PAIRING) {
      return;
    }
    if (!force && (this.state.currentConvId.trim().length > 0 || this.drawerExplicitNewChat)) {
      return;
    }
    const resolvedId = this.resolveAutoConversationId();
    if (resolvedId.length === 0) {
      this.wsClient.unsubscribe();
      this.state.currentConvId = '';
      this.state.currentConvTitle = '新建对话';
      this.state.targetMode = TargetMode.NEW;
      this.state.isLoadingMessages = false;
      this.state.messages = [];
      this.state.deliveryItems = [];
      this.state.currentChatTelemetry = null;
      this.emit();
      return;
    }
    this.bindConversation(
      resolvedId,
      false,
      '',
      this.state.destination,
      this.state.activeTab,
      false,
    );
  }

  // ==================== Home, Transcript, Usage & Queue ====================

  async refreshHome(): Promise<void> {
    await this.loadDirectoryInternal(true);
    this.fetchInitialUsageTelemetry();
    this.fetchQueue(true);
  }

  private async loadDirectoryInternal(showRefresh: boolean): Promise<void> {
    const baseUrl = this.state.baseUrl;
    if (baseUrl.trim().length === 0 || this.accessToken.trim().length === 0) {
      return;
    }
    if (showRefresh) {
      this.state.isRefreshingHome = true;
      this.emit();
    }
    const res = await this.apiClient.listConversations(baseUrl, this.accessToken, '', 80);
    if (res.ok && res.data !== null) {
      this.state.isRefreshingHome = false;
      this.state.conversations = res.data.conversations;
      this.state.projects = res.data.projects;
      if (res.data.activeConversationId.trim().length > 0) {
        this.state.activeDesktopConvId = res.data.activeConversationId;
      }
      if (this.state.currentConvId.trim().length > 0) {
        for (let i = 0; i < res.data.conversations.length; i++) {
          const c = res.data.conversations[i];
          if (c.id === this.state.currentConvId) {
            if (c.title.trim().length > 0) {
              this.state.currentConvTitle = c.title;
            }
            this.state.currentConvProjectId = c.projectId;
            this.state.currentConvProjectName = c.projectName;
            break;
          }
        }
      }
      this.emit();

      if (
        this.state.isDrawerMode() &&
        this.state.currentConvId.trim().length === 0 &&
        !this.drawerExplicitNewChat
      ) {
        this.ensureDrawerConversationSelected(false);
      }
    } else if (res.unauthorized) {
      this.state.isRefreshingHome = false;
      this.emit();
      await this.handleUnauthorized(res.error);
    } else {
      this.state.isRefreshingHome = false;
      this.emit();
      if (showRefresh && res.error.length > 0) {
        this.showToast(res.error);
      }
    }
  }

  refreshCurrentConversation(): void {
    const cid = this.state.currentConvId;
    if (cid.trim().length === 0) {
      return;
    }
    this.state.isLoadingMessages = true;
    this.emit();
    this.fetchConversationMessages(cid);
    this.fetchChatSessionTelemetry(cid, true);
  }

  refreshCurrentChatTelemetry(): void {
    const cid = this.state.currentConvId;
    if (cid.trim().length === 0) {
      return;
    }
    this.fetchChatSessionTelemetry(cid, true);
  }

  private async fetchConversationMessages(conversationId: string): Promise<void> {
    const baseUrl = this.state.baseUrl;
    if (baseUrl.trim().length === 0 || this.accessToken.trim().length === 0) {
      return;
    }
    const res = await this.apiClient.getTranscript(baseUrl, this.accessToken, conversationId, 80);
    if (this.state.currentConvId !== conversationId) {
      return;
    }
    if (res.ok && res.data !== null) {
      this.seenStepIds.clear();
      for (let i = 0; i < res.data.messages.length; i++) {
        const id = res.data.messages[i].id;
        if (id.trim().length > 0) {
          this.seenStepIds.add(id);
        }
      }
      this.state.isLoadingMessages = false;
      this.state.messages = res.data.messages;
      if (res.data.projectName.trim().length > 0) {
        this.state.currentConvProjectName = res.data.projectName;
      }
      this.emit();
    } else if (res.unauthorized) {
      this.state.isLoadingMessages = false;
      this.emit();
      await this.handleUnauthorized(res.error);
    } else {
      this.state.isLoadingMessages = false;
      this.emit();
      if (res.error.length > 0) {
        this.showToast(res.error);
      }
    }
  }

  private async fetchChatSessionTelemetry(conversationId: string, force: boolean): Promise<void> {
    const baseUrl = this.state.baseUrl;
    if (
      conversationId.trim().length === 0 ||
      baseUrl.trim().length === 0 ||
      this.accessToken.trim().length === 0
    ) {
      return;
    }
    const now = Date.now();
    if (
      !force &&
      now - this.lastChatTelemetryFetchMs < 3500 &&
      this.state.currentChatTelemetry !== null &&
      this.state.currentChatTelemetry.conversationId.toLowerCase() === conversationId.toLowerCase()
    ) {
      return;
    }
    this.lastChatTelemetryFetchMs = now;

    const res = await this.apiClient.getUsageOverview(baseUrl, this.accessToken, 'all', conversationId, force);
    if (!res.ok || res.data === null) {
      return;
    }
    if (this.state.currentConvId.toLowerCase() !== conversationId.toLowerCase()) {
      return;
    }
    const sess = res.data.session;
    if (sess === null || sess.cascadeId.toLowerCase() !== conversationId.toLowerCase()) {
      return;
    }

    const latestStep = sess.recentSteps.length > 0 ? sess.recentSteps[sess.recentSteps.length - 1] : null;
    const matchedLive = this.findLiveSession(conversationId);

    const tel = new ChatSessionTelemetry();
    tel.conversationId = conversationId;
    tel.title = sess.title;
    tel.model = sess.model;
    tel.stepCount = sess.stepCount;
    tel.usedPct = matchedLive !== null && matchedLive.usedPct !== null ? matchedLive.usedPct : sess.usedPct;
    tel.ttftSec =
      latestStep !== null && latestStep.ttftSec !== null
        ? latestStep.ttftSec
        : matchedLive !== null && matchedLive.latestTtftSec !== null
          ? matchedLive.latestTtftSec
          : sess.latestTtftSec !== null
            ? sess.latestTtftSec
            : sess.avgTtftSec;
    tel.avgTtftSec = sess.avgTtftSec;
    tel.tps =
      latestStep !== null && latestStep.tps !== null
        ? latestStep.tps
        : matchedLive !== null && matchedLive.latestTps !== null
          ? matchedLive.latestTps
          : sess.latestTps !== null
            ? sess.latestTps
            : sess.avgTps;
    tel.avgTps = sess.avgTps;
    tel.cacheHitPct =
      latestStep !== null && latestStep.cacheHitPct !== null ? latestStep.cacheHitPct : sess.cacheHitPct;
    tel.contextTokens =
      matchedLive !== null && matchedLive.contextTokens !== null
        ? matchedLive.contextTokens
        : sess.contextTokens;
    tel.limitTokens =
      matchedLive !== null && matchedLive.limitTokens !== null
        ? matchedLive.limitTokens
        : sess.limitTokens;
    tel.totalTokens = sess.totalTokens;
    tel.costUsd = sess.costUsd;
    tel.savedCostUsd = sess.savedCostUsd;
    tel.recentSteps = sess.recentSteps;

    this.state.currentChatTelemetry = tel;
    this.emit();
  }

  private findLiveSession(conversationId: string): UsageActiveConversation | null {
    const snap = this.state.usageSnapshot;
    if (snap === null) {
      return null;
    }
    const low = conversationId.toLowerCase();
    for (let i = 0; i < snap.activeSessions.length; i++) {
      if (snap.activeSessions[i].cascadeId.toLowerCase() === low) {
        return snap.activeSessions[i];
      }
    }
    if (snap.activeConversation !== null && snap.activeConversation.cascadeId.toLowerCase() === low) {
      return snap.activeConversation;
    }
    return null;
  }

  setUsageRange(range: string): void {
    if (this.state.usageRange === range && this.state.usageOverview !== null) {
      return;
    }
    this.state.usageRange = range;
    this.emit();
    this.refreshUsage(false, false);
  }

  async refreshUsage(force: boolean = true, showRefresh: boolean = force): Promise<void> {
    const baseUrl = this.state.baseUrl;
    if (baseUrl.trim().length === 0 || this.accessToken.trim().length === 0) {
      return;
    }
    if (!showRefresh && this.state.isRefreshingUsage) {
      return;
    }
    const seq = ++this.usageRefreshSeq;
    const range = this.state.usageRange;

    this.state.isLoadingUsage = true;
    this.state.isRefreshingUsage = showRefresh;
    if (showRefresh) {
      this.state.usageError = '';
    }
    this.emit();

    const res = await this.apiClient.getUsageOverview(baseUrl, this.accessToken, range, '', force);
    if (seq !== this.usageRefreshSeq) {
      return;
    }
    if (res.ok && res.data !== null) {
      this.state.isLoadingUsage = false;
      this.state.isRefreshingUsage = false;
      this.state.usageOverview = res.data;
      this.state.usageError = '';
      this.emit();
    } else if (res.unauthorized) {
      this.state.isLoadingUsage = false;
      this.state.isRefreshingUsage = false;
      this.emit();
      await this.handleUnauthorized(res.error);
    } else {
      const friendlyErr =
        res.httpCode === 404 || res.error.toLowerCase().indexOf('api route not found') >= 0
          ? '电脑端 AgyPocket 插件仍在运行旧版进程（未加载监控接口），请更新或重载电脑端插件后刷新'
          : res.error;
      this.state.isLoadingUsage = false;
      this.state.isRefreshingUsage = false;
      this.state.usageError = friendlyErr;
      this.emit();
    }
  }

  private async fetchInitialUsageTelemetry(): Promise<void> {
    const baseUrl = this.state.baseUrl;
    if (baseUrl.trim().length === 0 || this.accessToken.trim().length === 0) {
      return;
    }
    const res = await this.apiClient.getUsageQuota(baseUrl, this.accessToken, false);
    if (res.ok && res.data !== null) {
      this.state.usageSnapshot = res.data;
      this.emit();
    }
  }

  private restartUsagePolling(): void {
    this.stopUsagePolling();
    const intervalSec = this.state.preferences.usageAutoRefreshSec;
    if (intervalSec <= 0) {
      return;
    }
    this.usagePollTimerId = setInterval(() => {
      if (
        this.state.destination === AppDestination.HOME &&
        this.state.activeTab === MainTab.MONITOR &&
        this.state.baseUrl.trim().length > 0
      ) {
        this.refreshUsage(false, false);
      }
    }, intervalSec * 1000);
  }

  private stopUsagePolling(): void {
    if (this.usagePollTimerId >= 0) {
      clearInterval(this.usagePollTimerId);
      this.usagePollTimerId = -1;
    }
  }

  async fetchQueue(silent: boolean = true): Promise<void> {
    const baseUrl = this.state.baseUrl;
    if (baseUrl.trim().length === 0 || this.accessToken.trim().length === 0) {
      return;
    }
    if (!silent) {
      this.state.isLoadingQueue = true;
      this.emit();
    }
    const res = await this.apiClient.fetchQueue(baseUrl, this.accessToken);
    if (res.ok && res.data !== null) {
      this.state.isLoadingQueue = false;
      this.state.queueItems = res.data;
      this.emit();
    } else if (res.unauthorized) {
      this.state.isLoadingQueue = false;
      this.emit();
      if (!silent) {
        await this.handleUnauthorized(res.error);
      }
    } else {
      this.state.isLoadingQueue = false;
      this.emit();
      if (!silent && res.error.length > 0) {
        this.showToast(res.error);
      }
    }
  }

  openQueueSheet(): void {
    this.state.showQueueSheet = true;
    this.emit();
    this.fetchQueue(true);
  }

  closeQueueSheet(): void {
    if (!this.state.showQueueSheet) {
      return;
    }
    this.state.showQueueSheet = false;
    this.emit();
  }

  // ==================== Composer, Images & Send Message ====================

  setTargetMode(mode: TargetMode): void {
    this.state.targetMode = mode;
    this.emit();
  }

  setComposerText(text: string): void {
    this.state.composerText = text;
    this.emit();
  }

  async pickPendingImages(): Promise<void> {
    const remaining = MAX_PENDING_IMAGES - this.state.pendingImages.length;
    if (remaining <= 0) {
      this.showToast(`单次最多同时发送 ${MAX_PENDING_IMAGES} 张图片`);
      return;
    }
    const picked = await this.nativeService.pickImages(remaining);
    if (picked.length === 0) {
      return;
    }
    const next = this.state.pendingImages.slice();
    for (let i = 0; i < picked.length && next.length < MAX_PENDING_IMAGES; i++) {
      next.push(picked[i]);
    }
    this.state.pendingImages = next;
    this.emit();
  }

  async takePendingPhoto(): Promise<void> {
    if (this.state.pendingImages.length >= MAX_PENDING_IMAGES) {
      this.showToast(`单次最多同时发送 ${MAX_PENDING_IMAGES} 张图片`);
      return;
    }
    const photo = await this.nativeService.takePhoto();
    if (photo === null) {
      return;
    }
    const next = this.state.pendingImages.slice();
    next.push(photo);
    this.state.pendingImages = next;
    this.emit();
  }

  removePendingImage(imageId: string): void {
    const next: PendingImageItem[] = [];
    for (let i = 0; i < this.state.pendingImages.length; i++) {
      if (this.state.pendingImages[i].id !== imageId) {
        next.push(this.state.pendingImages[i]);
      }
    }
    this.state.pendingImages = next;
    this.emit();
  }

  async sendMessage(): Promise<void> {
    const text = this.state.composerText.trim();
    const images = this.state.pendingImages.slice();
    if ((text.length === 0 && images.length === 0) || this.state.isSending) {
      return;
    }
    if (this.state.baseUrl.trim().length === 0 || this.accessToken.trim().length === 0) {
      this.showToast('尚未连接到电脑端');
      return;
    }

    this.state.isSending = true;
    this.state.uploadProgressText = '';
    this.emit();

    const uploadedIds: string[] = [];
    for (let i = 0; i < images.length; i++) {
      const img = images[i];
      this.state.uploadProgressText = `正在上传图片 ${i + 1}/${images.length}…`;
      this.emit();

      const uploadRes = await this.apiClient.uploadImage(
        this.state.baseUrl,
        this.accessToken,
        img.bytes,
        img.mimeType,
        img.filename,
      );
      if (uploadRes.ok && uploadRes.data !== null) {
        uploadedIds.push(uploadRes.data.id);
      } else if (uploadRes.unauthorized) {
        this.state.isSending = false;
        this.state.uploadProgressText = '';
        this.emit();
        await this.handleUnauthorized(uploadRes.error);
        return;
      } else {
        this.state.isSending = false;
        this.state.uploadProgressText = '';
        this.emit();
        this.showToast(uploadRes.error.length > 0 ? uploadRes.error : '上传图片失败');
        return;
      }
    }

    if (uploadedIds.length > 0) {
      this.state.uploadProgressText = '正在送入电脑对话…';
      this.emit();
    }

    const res = await this.apiClient.sendMessage(
      this.state.baseUrl,
      this.accessToken,
      text,
      this.state.targetMode,
      this.state.currentConvId,
      this.state.currentConvProjectId,
      uploadedIds,
      this.nativeService.getClientName(),
      uploadedIds.length > 0 ? 'harmonyos_app_multimodal' : 'harmonyos_app_ime',
    );

    if (res.ok) {
      const item = res.data;
      this.state.isSending = false;
      this.state.uploadProgressText = '';
      this.state.composerText = '';
      this.state.pendingImages = [];
      if (item !== null) {
        this.state.deliveryItems = this.upsertDelivery(this.state.deliveryItems, item);
        this.state.queueItems = this.upsertQueueSnapshot(this.state.queueItems, item);
      }
      this.emit();
      if (item !== null) {
        this.maybeBindCreatedConversation(item);
        if (item.status === 'delivered') {
          this.schedulePruneDeliveredItem(item.id);
        }
      }
    } else if (res.unauthorized) {
      this.state.isSending = false;
      this.state.uploadProgressText = '';
      this.emit();
      await this.handleUnauthorized(res.error);
    } else {
      this.state.isSending = false;
      this.state.uploadProgressText = '';
      this.emit();
      this.showToast(res.error.length > 0 ? res.error : '发送失败');
    }
  }

  // ==================== Media Caching, Viewer & Gallery ====================

  getCachedMediaUri(mediaId: string): string {
    const uri = this.mediaUriCache.get(mediaId);
    return uri !== undefined ? uri : '';
  }

  async resolveMediaImageUri(attachment: MediaAttachment): Promise<string> {
    const existing = this.mediaUriCache.get(attachment.id);
    if (existing !== undefined && existing.length > 0) {
      return existing;
    }
    if (
      this.state.baseUrl.trim().length === 0 ||
      this.accessToken.trim().length === 0 ||
      this.mediaFetchInFlight.has(attachment.id)
    ) {
      return '';
    }
    const cacheDir = this.nativeService.getImageCacheDir();
    if (cacheDir.length === 0) {
      return '';
    }
    this.mediaFetchInFlight.add(attachment.id);
    try {
      const fullUrl = attachment.fullUrl(this.state.baseUrl);
      const res = await this.apiClient.fetchImageToLocalCache(
        fullUrl,
        this.accessToken,
        cacheDir,
        attachment.id,
      );
      if (res.ok && res.data !== null) {
        this.mediaUriCache.set(attachment.id, res.data);
        this.state.mediaCacheVersion += 1;
        this.emit();
        return res.data;
      }
      return '';
    } finally {
      this.mediaFetchInFlight.delete(attachment.id);
    }
  }

  openImageViewer(images: MediaAttachment[], index: number = 0): void {
    if (images.length === 0) {
      return;
    }
    const safeIdx = Math.max(0, Math.min(images.length - 1, index));
    this.state.imageViewer = new ImageViewerState(images, safeIdx);
    this.emit();
    for (let i = 0; i < images.length; i++) {
      this.resolveMediaImageUri(images[i]);
    }
  }

  closeImageViewer(): void {
    if (this.state.imageViewer === null) {
      return;
    }
    this.state.imageViewer = null;
    this.emit();
  }

  async saveAttachmentToGallery(attachment: MediaAttachment): Promise<void> {
    if (this.state.isSavingImage || this.state.baseUrl.trim().length === 0) {
      return;
    }
    this.state.isSavingImage = true;
    this.emit();

    const fullUrl = attachment.fullUrl(this.state.baseUrl);
    const dl = await this.apiClient.downloadImageBytes(fullUrl, this.accessToken);
    if (dl.ok && dl.data !== null) {
      const mime = dl.data.mimeType.length > 0 ? dl.data.mimeType : attachment.mimeType;
      const msg = await this.nativeService.saveImageToGallery(dl.data.bytes, attachment.filename, mime);
      this.state.isSavingImage = false;
      this.emit();
      this.showToast(msg);
    } else if (dl.unauthorized) {
      this.state.isSavingImage = false;
      this.state.imageViewer = null;
      this.emit();
      await this.handleUnauthorized(dl.error);
    } else {
      this.state.isSavingImage = false;
      this.emit();
      this.showToast(dl.error.length > 0 ? dl.error : '下载图片失败');
    }
  }

  // ==================== Preferences, Cache & AppGallery Compliance ====================

  updatePrefs(updater: (prefs: AppPreferences) => void): void {
    const next = this.state.preferences.clone();
    updater(next);
    this.state.preferences = next;
    this.storage.savePreferences(next);
    this.wsClient.setAutoReconnectEnabled(next.autoReconnectEnabled);
    this.emit();
    this.syncSystemBarColors();
    this.syncKeepScreenAwake();

    if (
      next.autoReconnectEnabled &&
      !this.state.wsConnected &&
      this.state.baseUrl.trim().length > 0 &&
      this.accessToken.trim().length > 0
    ) {
      this.wsClient.connect(this.state.baseUrl, this.accessToken);
    }
    if (this.state.destination === AppDestination.HOME && this.state.activeTab === MainTab.MONITOR) {
      this.restartUsagePolling();
    }
  }

  toggleTheme(): void {
    const nextMode = this.state.isDarkTheme() ? ThemeMode.LIGHT : ThemeMode.DARK;
    this.setThemeMode(nextMode);
  }

  setThemeMode(mode: ThemeMode): void {
    this.updatePrefs((p: AppPreferences) => {
      p.themeMode = mode;
    });
  }

  setChatFontSize(size: ChatFontSize): void {
    this.updatePrefs((p: AppPreferences) => {
      p.chatFontSize = size;
    });
  }

  setPlanBadgeStyle(style: PlanBadgeStyle): void {
    this.updatePrefs((p: AppPreferences) => {
      p.planBadgeStyle = style;
    });
  }

  setDefaultTargetMode(mode: TargetMode): void {
    this.updatePrefs((p: AppPreferences) => {
      p.defaultTargetMode = mode;
    });
    this.state.targetMode = mode;
    this.emit();
  }

  setTaskCompleteNotifyEnabled(enabled: boolean): void {
    this.updatePrefs((p: AppPreferences) => {
      p.taskCompleteNotifyEnabled = enabled;
    });
    if (enabled) {
      this.nativeService.requestNotificationPermission();
    }
  }

  toggleMonitorModule(mod: MonitorModule): void {
    this.updatePrefs((p: AppPreferences) => {
      const idx = p.enabledMonitorModules.indexOf(mod);
      if (idx >= 0) {
        if (p.enabledMonitorModules.length > 1) {
          p.enabledMonitorModules.splice(idx, 1);
        }
      } else {
        p.enabledMonitorModules.push(mod);
      }
    });
  }

  refreshImageCacheSize(): void {
    const bytes = this.nativeService.computeImageCacheBytes();
    this.state.imageCacheSizeLabel = formatBytesCompact(bytes);
    this.emit();
  }

  clearImageCache(): void {
    this.nativeService.clearImageCache();
    this.mediaUriCache.clear();
    this.state.mediaCacheVersion += 1;
    this.state.imageCacheSizeLabel = formatBytesCompact(this.nativeService.computeImageCacheBytes());
    this.emit();
    this.showToast('已清理本地图片缓存');
  }

  async checkAppGalleryUpdate(): Promise<void> {
    if (this.state.isCheckingAppUpdate) {
      return;
    }
    this.state.isCheckingAppUpdate = true;
    this.state.appUpdateStatusMessage = '正在连接华为应用市场检查版本…';
    this.emit();

    const msg = await this.nativeService.openAppGalleryUpdate();
    this.state.isCheckingAppUpdate = false;
    this.state.appUpdateStatusMessage = msg;
    this.emit();
    this.showToast(msg);
  }

  async copyText(text: string, successTip: string = '已复制到剪贴板'): Promise<void> {
    const ok = await this.nativeService.copyToClipboard(text);
    this.showToast(ok ? successTip : '复制失败');
  }

  dismissTaskBanner(): void {
    this.clearTaskBannerTimer();
    if (this.state.activeTaskBanner !== null) {
      this.state.activeTaskBanner = null;
      this.emit();
    }
  }

  openTaskBannerConversation(): void {
    const banner = this.state.activeTaskBanner;
    this.dismissTaskBanner();
    if (banner !== null && banner.conversationId.trim().length > 0) {
      this.selectConversation(banner.conversationId, '', false);
    }
  }

  showToast(message: string): void {
    const trimmed = message.trim();
    if (trimmed.length === 0) {
      return;
    }
    this.clearToastTimer();
    this.state.toastMessage = trimmed;
    this.emit();
    this.toastTimerId = setTimeout(() => {
      this.toastTimerId = -1;
      if (this.state.toastMessage === trimmed) {
        this.state.toastMessage = '';
        this.emit();
      }
    }, 2800);
  }

  clearToast(): void {
    this.clearToastTimer();
    if (this.state.toastMessage.length > 0) {
      this.state.toastMessage = '';
      this.emit();
    }
  }

  // ==================== Internal WS & Helper Logic ====================

  private setupWsListener(): void {
    const listener: WsEventListener = {
      onConnectionChanged: (connected: boolean): void => {
        this.state.wsConnected = connected;
        this.emit();
      },
      onAuthOk: (_clientId: string, status: BridgeStatus, usageSnapshot: UsageLiveSnapshot | null): void => {
        this.state.wsConnected = true;
        this.state.bridgeStatus = status;
        if (usageSnapshot !== null) {
          this.state.usageSnapshot = usageSnapshot;
        }
        if (status.activeConversationId.trim().length > 0) {
          this.state.activeDesktopConvId = status.activeConversationId;
        }
        this.emit();
      },
      onAuthRevoked: (reason: string): void => {
        this.handleUnauthorized(reason);
      },
      onBridgeStatus: (status: BridgeStatus): void => {
        this.state.bridgeStatus = status;
        if (status.activeConversationId.trim().length > 0) {
          this.state.activeDesktopConvId = status.activeConversationId;
        }
        this.emit();
      },
      onUsageSnapshot: (snapshot: UsageLiveSnapshot): void => {
        this.state.usageSnapshot = snapshot;
        if (this.state.isViewingChat() && this.state.currentConvId.trim().length > 0) {
          const matched = this.findLiveSession(this.state.currentConvId);
          if (matched !== null) {
            const base =
              this.state.currentChatTelemetry !== null
                ? this.state.currentChatTelemetry.clone()
                : new ChatSessionTelemetry();
            base.conversationId = this.state.currentConvId;
            if (matched.usedPct !== null) {
              base.usedPct = matched.usedPct;
            }
            if (matched.latestTtftSec !== null) {
              base.ttftSec = matched.latestTtftSec;
            }
            if (matched.latestTps !== null) {
              base.tps = matched.latestTps;
            }
            if (matched.contextTokens !== null) {
              base.contextTokens = matched.contextTokens;
            }
            if (matched.limitTokens !== null) {
              base.limitTokens = matched.limitTokens;
            }
            this.state.currentChatTelemetry = base;
          }
        }
        this.emit();
      },
      onTranscriptAppend: (conversationId: string, items: TranscriptMessage[]): void => {
        if (!this.state.isViewingChat() || conversationId !== this.state.currentConvId) {
          return;
        }
        const fresh: TranscriptMessage[] = [];
        let hasUserOrAssistant = false;
        let hasAssistant = false;
        for (let i = 0; i < items.length; i++) {
          const item = items[i];
          if (item.id.trim().length === 0 || !this.seenStepIds.has(item.id)) {
            if (item.id.trim().length > 0) {
              this.seenStepIds.add(item.id);
            }
            fresh.push(item);
            if (item.role === 'user' || item.role === 'assistant') {
              hasUserOrAssistant = true;
            }
            if (item.role === 'assistant') {
              hasAssistant = true;
            }
          }
        }
        if (fresh.length === 0) {
          return;
        }
        this.state.messages = this.state.messages.concat(fresh);
        if (hasUserOrAssistant) {
          this.state.deliveryItems = this.filterNonDelivered(this.state.deliveryItems);
        }
        this.emit();
        if (hasAssistant) {
          this.fetchChatSessionTelemetry(conversationId, false);
        }
      },
      onTranscriptReplace: (
        conversationId: string,
        messages: TranscriptMessage[],
        runState: string,
      ): void => {
        if (this.state.isViewingChat() && conversationId === this.state.currentConvId) {
          this.seenStepIds.clear();
          for (let i = 0; i < messages.length; i++) {
            if (messages[i].id.trim().length > 0) {
              this.seenStepIds.add(messages[i].id);
            }
          }
          this.state.isLoadingMessages = false;
          this.state.messages = messages;
          this.state.deliveryItems = this.filterNonDelivered(this.state.deliveryItems);
          const nextConvs: ConversationItem[] = [];
          for (let i = 0; i < this.state.conversations.length; i++) {
            const c = this.state.conversations[i];
            nextConvs.push(c.id === conversationId ? c.cloneWithRunState(runState) : c);
          }
          this.state.conversations = nextConvs;
          this.emit();
          this.fetchChatSessionTelemetry(conversationId, true);
        }
        this.loadDirectoryInternal(false);
        this.fetchInitialUsageTelemetry();
      },
      onDeliveryUpdated: (item: DeliveryItem): void => {
        const matchesConv =
          item.conversationId.trim().length === 0 ||
          item.conversationId === this.state.currentConvId ||
          item.continuedFromId === this.state.currentConvId;
        this.state.queueItems = this.upsertQueueSnapshot(this.state.queueItems, item);
        if (this.state.isViewingChat() && matchesConv) {
          this.state.deliveryItems = this.upsertDelivery(this.state.deliveryItems, item);
          this.emit();
          this.maybeBindCreatedConversation(item);
          if (item.status === 'delivered') {
            this.schedulePruneDeliveredItem(item.id);
          }
        } else {
          this.emit();
        }
      },
      onTaskCompleted: (banner: TaskCompletedBanner): void => {
        if (this.state.preferences.taskCompleteNotifyEnabled) {
          this.nativeService.publishTaskNotification(banner.title, banner.projectName, banner.preview);
          this.state.activeTaskBanner = banner;
          this.emit();
          this.clearTaskBannerTimer();
          this.taskBannerTimerId = setTimeout(() => {
            this.taskBannerTimerId = -1;
            if (
              this.state.activeTaskBanner !== null &&
              this.state.activeTaskBanner.completedAt === banner.completedAt
            ) {
              this.state.activeTaskBanner = null;
              this.emit();
            }
          }, 6500);
        }
        if (this.state.isViewingChat() && banner.conversationId === this.state.currentConvId) {
          this.fetchChatSessionTelemetry(banner.conversationId, false);
        }
        this.loadDirectoryInternal(false);
      },
      onConversationsUpdated: (): void => {
        this.loadDirectoryInternal(false);
        this.fetchInitialUsageTelemetry();
        if (this.state.destination === AppDestination.HOME && this.state.activeTab === MainTab.MONITOR) {
          this.refreshUsage(false, false);
        }
      },
    };
    this.wsClient.setListener(listener);
  }

  private maybeBindCreatedConversation(item: DeliveryItem): void {
    const createdId = item.createdConversationId.trim();
    if (createdId.length === 0) {
      return;
    }
    const curId = this.state.currentConvId;
    const shouldSwitch =
      curId.trim().length === 0 || curId === item.continuedFromId || curId === item.conversationId;
    if (!shouldSwitch || curId === createdId) {
      return;
    }

    this.wsClient.subscribe(createdId);
    this.state.currentConvId = createdId;
    this.state.activeDesktopConvId = createdId;
    this.state.targetMode = TargetMode.CONTINUE;
    this.emit();
    if (item.continuationMode === 'relay') {
      this.showToast('已后台接力开启续写会话（免打开侧边栏）');
    }
    this.fetchConversationMessages(createdId);
  }

  private schedulePruneDeliveredItem(itemId: string): void {
    setTimeout(() => {
      const next: DeliveryItem[] = [];
      let removed = false;
      for (let i = 0; i < this.state.deliveryItems.length; i++) {
        const d = this.state.deliveryItems[i];
        if (d.id === itemId && d.status === 'delivered') {
          removed = true;
        } else {
          next.push(d);
        }
      }
      if (removed) {
        this.state.deliveryItems = next;
        this.emit();
      }
    }, 1800);
  }

  private filterNonDelivered(list: DeliveryItem[]): DeliveryItem[] {
    const out: DeliveryItem[] = [];
    for (let i = 0; i < list.length; i++) {
      if (list[i].status !== 'delivered') {
        out.push(list[i]);
      }
    }
    return out;
  }

  private upsertDelivery(list: DeliveryItem[], incoming: DeliveryItem): DeliveryItem[] {
    const out = list.slice();
    for (let i = 0; i < out.length; i++) {
      if (out[i].id === incoming.id) {
        out[i] = incoming;
        return out;
      }
    }
    out.push(incoming);
    return out;
  }

  private upsertQueueSnapshot(list: DeliveryItem[], incoming: DeliveryItem): DeliveryItem[] {
    const out = list.slice();
    let found = -1;
    for (let i = 0; i < out.length; i++) {
      if (out[i].id === incoming.id) {
        found = i;
        break;
      }
    }
    if (found >= 0) {
      out[found] = incoming;
    } else {
      out.unshift(incoming);
    }
    return out.length > 30 ? out.slice(0, 30) : out;
  }

  private syncKeepScreenAwake(): void {
    const shouldKeep =
      this.state.preferences.keepScreenAwakeInChat && this.state.isViewingChat();
    this.nativeService.setKeepScreenOn(shouldKeep);
  }

  private clearTaskBannerTimer(): void {
    if (this.taskBannerTimerId >= 0) {
      clearTimeout(this.taskBannerTimerId);
      this.taskBannerTimerId = -1;
    }
  }

  private clearToastTimer(): void {
    if (this.toastTimerId >= 0) {
      clearTimeout(this.toastTimerId);
      this.toastTimerId = -1;
    }
  }
}
