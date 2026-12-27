import 'dart:async';

import 'package:flutter/foundation.dart';
import 'package:flutter/painting.dart';

import '../core/models/models.dart';
import '../core/network/api_client.dart';
import '../core/network/pairing_url_parser.dart';
import '../core/network/ws_client.dart';
import '../core/platform/native_bridge.dart';
import '../core/voice/voice_client.dart';

class AgyPocketUiState {
  const AgyPocketUiState({
    this.preferences = const AppPreferences(),
    this.activeTab = MainTab.messages,
    this.destination = AppDestination.pairing,
    this.serverInput = '',
    this.pinInput = '',
    this.pairingError = '',
    this.isPairing = false,
    this.baseUrl = '',
    this.wsConnected = false,
    this.bridgeStatus,
    this.conversations = const [],
    this.projects = const [],
    this.activeDesktopConvId = '',
    this.projectSearchQuery = '',
    this.activeProjectId = '',
    this.projectConvSearchQuery = '',
    this.isRefreshingHome = false,
    this.currentConvId = '',
    this.currentConvTitle = '',
    this.currentConvProjectId = '',
    this.currentConvProjectName = '',
    this.isLoadingMessages = false,
    this.messages = const [],
    this.deliveryItems = const [],
    this.targetMode = TargetMode.continueChat,
    this.composerText = '',
    this.pendingImages = const [],
    this.uploadProgressText,
    this.isSending = false,
    this.isSavingImage = false,
    this.imageViewer,
    this.toastMessage,
    this.activeTaskBanner,
    this.showVoiceSheet = false,
    this.usageSnapshot,
    this.usageOverview,
    this.usageRange = '7d',
    this.isLoadingUsage = false,
    this.usageError,
    this.currentChatTelemetry,
    this.voiceConfig = const VoiceConfig(),
    this.imageCacheSizeLabel = '0 KB',
    this.deviceInfo = const NativeDeviceInfo(
      platform: 'flutter',
      deviceType: 'mobile',
      clientName: 'AgyPocket',
      isTablet: false,
    ),
  });

  final AppPreferences preferences;
  final MainTab activeTab;
  final AppDestination destination;
  final String serverInput;
  final String pinInput;
  final String pairingError;
  final bool isPairing;
  final String baseUrl;
  final bool wsConnected;
  final BridgeStatus? bridgeStatus;
  final List<ConversationItem> conversations;
  final List<ProjectItem> projects;
  final String activeDesktopConvId;
  final String projectSearchQuery;
  final String activeProjectId;
  final String projectConvSearchQuery;
  final bool isRefreshingHome;
  final String currentConvId;
  final String currentConvTitle;
  final String currentConvProjectId;
  final String currentConvProjectName;
  final bool isLoadingMessages;
  final List<TranscriptMessage> messages;
  final List<DeliveryItem> deliveryItems;
  final TargetMode targetMode;
  final String composerText;
  final List<PickedLocalImage> pendingImages;
  final String? uploadProgressText;
  final bool isSending;
  final bool isSavingImage;
  final ImageViewerState? imageViewer;
  final String? toastMessage;
  final TaskCompletedBanner? activeTaskBanner;
  final bool showVoiceSheet;
  final UsageLiveSnapshot? usageSnapshot;
  final UsageOverviewResponse? usageOverview;
  final String usageRange;
  final bool isLoadingUsage;
  final String? usageError;
  final ChatSessionTelemetry? currentChatTelemetry;
  final VoiceConfig voiceConfig;
  final String imageCacheSizeLabel;
  final NativeDeviceInfo deviceInfo;

  bool get hasRunningConversation =>
      conversations.any((c) => c.runState == 'RUN_STATE_RUNNING') ||
      (usageSnapshot?.runningCount ?? 0) > 0 ||
      (usageOverview?.runningCount ?? 0) > 0;

  ProjectItem? get activeProject => projects.where((p) => p.id == activeProjectId).firstOrNull;

  bool get isCurrentConversationActiveOnDesktop =>
      currentConvId.isNotEmpty && activeDesktopConvId.isNotEmpty && currentConvId == activeDesktopConvId;

  String get statusLabel => wsConnected ? '在线' : '未在线';

  bool get voiceCallReady =>
      wsConnected &&
      (voiceConfig.callReady ||
          voiceConfig.computerControlEnabled ||
          (voiceConfig.provider != 'ime_dictation' &&
              voiceConfig.endpoint.trim().isNotEmpty &&
              (voiceConfig.hasApiKey || voiceConfig.provider == 'custom')));

  bool get isCurrentConversationRunning =>
      currentConvId.isNotEmpty &&
      (conversations.any((c) => c.id == currentConvId && c.runState == 'RUN_STATE_RUNNING') ||
          ((usageSnapshot?.activeConversation?.cascadeId.toLowerCase() == currentConvId.toLowerCase()) &&
              usageSnapshot?.activeConversation?.isRunning == true));

  String get displayServerHost {
    final fromStatus = (bridgeStatus?.baseUrl ?? '').trim();
    final host = PairingUrlParser.displayHost(fromStatus.isNotEmpty ? fromStatus : baseUrl);
    return host.isEmpty ? 'LAN Bridge' : host;
  }

  AgyPocketUiState copyWith({
    AppPreferences? preferences,
    MainTab? activeTab,
    AppDestination? destination,
    String? serverInput,
    String? pinInput,
    String? pairingError,
    bool? isPairing,
    String? baseUrl,
    bool? wsConnected,
    BridgeStatus? bridgeStatus,
    List<ConversationItem>? conversations,
    List<ProjectItem>? projects,
    String? activeDesktopConvId,
    String? projectSearchQuery,
    String? activeProjectId,
    String? projectConvSearchQuery,
    bool? isRefreshingHome,
    String? currentConvId,
    String? currentConvTitle,
    String? currentConvProjectId,
    String? currentConvProjectName,
    bool? isLoadingMessages,
    List<TranscriptMessage>? messages,
    List<DeliveryItem>? deliveryItems,
    TargetMode? targetMode,
    String? composerText,
    List<PickedLocalImage>? pendingImages,
    String? uploadProgressText,
    bool clearUploadProgress = false,
    bool? isSending,
    bool? isSavingImage,
    ImageViewerState? imageViewer,
    bool clearImageViewer = false,
    String? toastMessage,
    bool clearToast = false,
    TaskCompletedBanner? activeTaskBanner,
    bool clearTaskBanner = false,
    bool? showVoiceSheet,
    UsageLiveSnapshot? usageSnapshot,
    bool clearUsageSnapshot = false,
    UsageOverviewResponse? usageOverview,
    bool clearUsageOverview = false,
    String? usageRange,
    bool? isLoadingUsage,
    String? usageError,
    bool clearUsageError = false,
    ChatSessionTelemetry? currentChatTelemetry,
    bool clearChatTelemetry = false,
    VoiceConfig? voiceConfig,
    String? imageCacheSizeLabel,
    NativeDeviceInfo? deviceInfo,
  }) {
    return AgyPocketUiState(
      preferences: preferences ?? this.preferences,
      activeTab: activeTab ?? this.activeTab,
      destination: destination ?? this.destination,
      serverInput: serverInput ?? this.serverInput,
      pinInput: pinInput ?? this.pinInput,
      pairingError: pairingError ?? this.pairingError,
      isPairing: isPairing ?? this.isPairing,
      baseUrl: baseUrl ?? this.baseUrl,
      wsConnected: wsConnected ?? this.wsConnected,
      bridgeStatus: bridgeStatus ?? this.bridgeStatus,
      conversations: conversations ?? this.conversations,
      projects: projects ?? this.projects,
      activeDesktopConvId: activeDesktopConvId ?? this.activeDesktopConvId,
      projectSearchQuery: projectSearchQuery ?? this.projectSearchQuery,
      activeProjectId: activeProjectId ?? this.activeProjectId,
      projectConvSearchQuery: projectConvSearchQuery ?? this.projectConvSearchQuery,
      isRefreshingHome: isRefreshingHome ?? this.isRefreshingHome,
      currentConvId: currentConvId ?? this.currentConvId,
      currentConvTitle: currentConvTitle ?? this.currentConvTitle,
      currentConvProjectId: currentConvProjectId ?? this.currentConvProjectId,
      currentConvProjectName: currentConvProjectName ?? this.currentConvProjectName,
      isLoadingMessages: isLoadingMessages ?? this.isLoadingMessages,
      messages: messages ?? this.messages,
      deliveryItems: deliveryItems ?? this.deliveryItems,
      targetMode: targetMode ?? this.targetMode,
      composerText: composerText ?? this.composerText,
      pendingImages: pendingImages ?? this.pendingImages,
      uploadProgressText: clearUploadProgress ? null : (uploadProgressText ?? this.uploadProgressText),
      isSending: isSending ?? this.isSending,
      isSavingImage: isSavingImage ?? this.isSavingImage,
      imageViewer: clearImageViewer ? null : (imageViewer ?? this.imageViewer),
      toastMessage: clearToast ? null : (toastMessage ?? this.toastMessage),
      activeTaskBanner: clearTaskBanner ? null : (activeTaskBanner ?? this.activeTaskBanner),
      showVoiceSheet: showVoiceSheet ?? this.showVoiceSheet,
      usageSnapshot: clearUsageSnapshot ? null : (usageSnapshot ?? this.usageSnapshot),
      usageOverview: clearUsageOverview ? null : (usageOverview ?? this.usageOverview),
      usageRange: usageRange ?? this.usageRange,
      isLoadingUsage: isLoadingUsage ?? this.isLoadingUsage,
      usageError: clearUsageError ? null : (usageError ?? this.usageError),
      currentChatTelemetry: clearChatTelemetry ? null : (currentChatTelemetry ?? this.currentChatTelemetry),
      voiceConfig: voiceConfig ?? this.voiceConfig,
      imageCacheSizeLabel: imageCacheSizeLabel ?? this.imageCacheSizeLabel,
      deviceInfo: deviceInfo ?? this.deviceInfo,
    );
  }
}

class AgyPocketController extends ChangeNotifier {
  AgyPocketController() {
    _apiClient = AgyPocketApiClient();
    _wsClient = AgyPocketWsClient(clientName: 'AgyPocket', deviceType: 'mobile');
    voiceClient = VoiceClientManager(
      sendWsFrame: (frame) => _wsClient.sendFrame(frame),
      deviceTypeProvider: () => _state.deviceInfo.deviceType,
    );
    _init();
  }

  static const int maxPendingImages = 6;

  late final AgyPocketApiClient _apiClient;
  late final AgyPocketWsClient _wsClient;
  late final VoiceClientManager voiceClient;

  AgyPocketUiState _state = const AgyPocketUiState();
  AgyPocketUiState get state => _state;

  String _accessToken = '';
  String get accessToken => _accessToken;

  final Set<String> _seenStepIds = <String>{};
  AppDestination _chatReturnDestination = AppDestination.home;
  Timer? _usagePollingTimer;
  Timer? _taskBannerTimer;
  int _lastChatTelemetryFetchMs = 0;

  StreamSubscription<bool>? _wsConnSub;
  StreamSubscription<WsEvent>? _wsEventSub;

  /// In-memory remote image cache keyed by URL to keep list scrolling butter-smooth.
  final Map<String, Uint8List> _imageBytesCache = <String, Uint8List>{};

  Future<Uint8List?> fetchAuthorizedImage(String url) async {
    final cached = _imageBytesCache[url];
    if (cached != null) return cached;
    final res = await _apiClient.downloadImageBytes(url, _accessToken);
    if (res is ApiSuccess<(Uint8List, String)>) {
      if (_imageBytesCache.length > 60) {
        _imageBytesCache.remove(_imageBytesCache.keys.first);
      }
      _imageBytesCache[url] = res.data.$1;
      _refreshImageCacheLabel();
      return res.data.$1;
    }
    return null;
  }

  void _emit(AgyPocketUiState next) {
    _state = next;
    notifyListeners();
  }

  Future<void> _init() async {
    final bridge = NativeBridge.instance;
    final info = await bridge.getDeviceInfo();
    _wsClient.clientName = info.clientName;
    _wsClient.deviceType = info.deviceType;

    final prefs = await bridge.loadPreferences();
    final lastServer = await bridge.loadLastServerInput();
    final saved = await bridge.loadPairing();

    _wsClient.setAutoReconnectEnabled(prefs.autoReconnectEnabled);

    _wsConnSub = _wsClient.isConnectedStream.listen((connected) {
      _emit(_state.copyWith(wsConnected: connected));
    });
    _wsEventSub = _wsClient.events.listen(_handleWsEvent);

    if (saved != null) {
      _accessToken = saved.accessToken;
      _emit(_state.copyWith(
        deviceInfo: info,
        preferences: prefs,
        targetMode: prefs.defaultTargetMode,
        baseUrl: saved.baseUrl,
        serverInput: PairingUrlParser.displayHost(saved.baseUrl),
        destination: AppDestination.home,
      ));
      await _bootstrapSession();
    } else {
      _emit(_state.copyWith(
        deviceInfo: info,
        preferences: prefs,
        targetMode: prefs.defaultTargetMode,
        serverInput: lastServer,
      ));
    }
    await _refreshImageCacheLabel();
  }

  // ==================== Theme, Tabs & Preferences ====================

  void toggleTheme() {
    final nextMode = _state.preferences.themeMode == ThemeModePref.dark
        ? ThemeModePref.light
        : ThemeModePref.dark;
    setThemeMode(nextMode);
  }

  void selectTab(MainTab tab) {
    _emit(_state.copyWith(activeTab: tab));
    switch (tab) {
      case MainTab.monitor:
        refreshUsageOverview(force: false);
        _restartUsagePolling();
        break;
      case MainTab.settings:
        _stopUsagePolling();
        refreshVoiceConfig();
        _refreshImageCacheLabel();
        break;
      case MainTab.messages:
        _stopUsagePolling();
        _wsClient.requestUsageRefresh();
        break;
    }
  }

  void _updatePrefs(AppPreferences Function(AppPreferences) transform) {
    final updated = transform(_state.preferences);
    NativeBridge.instance.savePreferences(updated);
    _emit(_state.copyWith(preferences: updated));
  }

  void setThemeMode(ThemeModePref mode) => _updatePrefs((p) => p.copyWith(themeMode: mode));
  void setChatFontSize(ChatFontSize size) => _updatePrefs((p) => p.copyWith(chatFontSize: size));
  void setCollapseThinking(bool v) => _updatePrefs((p) => p.copyWith(collapseThinkingByDefault: v));
  void setCollapseTools(bool v) => _updatePrefs((p) => p.copyWith(collapseToolsByDefault: v));

  void setDefaultTargetMode(TargetMode mode) {
    _updatePrefs((p) => p.copyWith(defaultTargetMode: mode));
    _emit(_state.copyWith(targetMode: mode));
  }

  void setHapticFeedback(bool v) => _updatePrefs((p) => p.copyWith(hapticFeedbackEnabled: v));

  void setKeepScreenAwakeInChat(bool v) {
    _updatePrefs((p) => p.copyWith(keepScreenAwakeInChat: v));
    if (_state.destination == AppDestination.chat) {
      NativeBridge.instance.setKeepScreenOn(v);
    }
  }

  void setChatNotchEnabled(bool v) => _updatePrefs((p) => p.copyWith(chatNotchEnabled: v));
  void setChatNotchAlwaysVisible(bool v) => _updatePrefs((p) => p.copyWith(chatNotchAlwaysVisible: v));
  void setChatNotchAutoHide(bool v) => _updatePrefs((p) => p.copyWith(chatNotchAutoHide: v));
  void setChatNotchIdleSec(int sec) => _updatePrefs((p) => p.copyWith(chatNotchIdleSec: sec.clamp(3, 60)));
  void setChatNotchSide(ChatNotchSide side) => _updatePrefs((p) => p.copyWith(chatNotchSide: side));
  void setChatNotchVertical(ChatNotchVertical v) => _updatePrefs((p) => p.copyWith(chatNotchVertical: v));
  void setEnterToSend(bool v) => _updatePrefs((p) => p.copyWith(enterToSend: v));
  void setTabletPhoneFramePreview(bool v) => _updatePrefs((p) => p.copyWith(tabletPhoneFramePreview: v));

  void setTaskCompleteNotify(bool v) {
    _updatePrefs((p) => p.copyWith(taskCompleteNotifyEnabled: v));
    if (v) NativeBridge.instance.requestNotificationPermission();
  }

  void setAutoReconnect(bool v) {
    _updatePrefs((p) => p.copyWith(autoReconnectEnabled: v));
    _wsClient.setAutoReconnectEnabled(v);
    if (v && !_state.wsConnected && _state.baseUrl.isNotEmpty && _accessToken.isNotEmpty) {
      _wsClient.connect(_state.baseUrl, _accessToken);
    }
  }

  void setUsageAutoRefreshSec(int sec) {
    _updatePrefs((p) => p.copyWith(usageAutoRefreshSec: sec));
    if (_state.activeTab == MainTab.monitor && _state.destination == AppDestination.home) {
      _restartUsagePolling();
    }
  }

  void toggleMonitorModule(MonitorModule mod) {
    _updatePrefs((p) {
      final next = Set<MonitorModule>.from(p.visibleMonitorModules);
      if (next.contains(mod)) {
        if (next.length > 1) next.remove(mod);
      } else {
        next.add(mod);
      }
      return p.copyWith(visibleMonitorModules: next);
    });
  }

  void dismissTaskBanner() {
    _taskBannerTimer?.cancel();
    _emit(_state.copyWith(clearTaskBanner: true));
  }

  void openConversationFromNotification(String convId) {
    dismissTaskBanner();
    if (convId.isEmpty || _state.destination == AppDestination.pairing) return;
    openConversation(convId, newMode: false, fromProjectDetail: false);
  }

  // ==================== Pairing & QR ====================

  void onServerInputChanged(String v) => _emit(_state.copyWith(serverInput: v, pairingError: ''));

  void onPinInputChanged(String v) {
    final digits = v.replaceAll(RegExp(r'\D'), '');
    final clipped = digits.length > 6 ? digits.substring(0, 6) : digits;
    _emit(_state.copyWith(pinInput: clipped, pairingError: ''));
  }

  Future<void> scanQrAndConnect() async {
    final raw = await NativeBridge.instance.scanQrCode();
    if (raw == null || raw.trim().isEmpty) return;
    final parsed = PairingUrlParser.parsePairingPayload(raw);
    if (parsed == null) {
      _emit(_state.copyWith(
        pairingError: '无法识别该二维码，请扫描电脑端 AgyPocket 侧边栏二维码',
        toastMessage: '无法识别该二维码',
      ));
      return;
    }

    final hostDisplay = PairingUrlParser.displayHost(parsed.baseUrl);
    await NativeBridge.instance.saveLastServerInput(hostDisplay);
    _emit(_state.copyWith(serverInput: hostDisplay, pairingError: ''));

    if (parsed.token != null && parsed.token!.trim().isNotEmpty) {
      await _connectWithDirectToken(parsed.baseUrl, parsed.token!);
    } else {
      _emit(_state.copyWith(
        destination: AppDestination.pairing,
        pairingError: '已填入服务器地址，请输入电脑端显示的 6 位配对码',
      ));
    }
  }

  Future<void> submitPairing() async {
    final rawServer = _state.serverInput.trim();
    if (rawServer.isEmpty) {
      _emit(_state.copyWith(pairingError: '请输入电脑局域网地址，或点击上方扫码一键连接'));
      return;
    }

    final parsed = PairingUrlParser.parsePairingPayload(rawServer);
    if (parsed == null) {
      _emit(_state.copyWith(pairingError: '服务器地址格式无效，例如 192.168.1.5:18765'));
      return;
    }

    if (parsed.token != null && parsed.token!.trim().isNotEmpty) {
      await _connectWithDirectToken(parsed.baseUrl, parsed.token!);
      return;
    }

    final pin = _state.pinInput.trim();
    if (pin.length != 6 || RegExp(r'\D').hasMatch(pin)) {
      _emit(_state.copyWith(pairingError: '请输入 6 位数字配对码'));
      return;
    }

    _emit(_state.copyWith(isPairing: true, pairingError: ''));
    await NativeBridge.instance.saveLastServerInput(PairingUrlParser.displayHost(parsed.baseUrl));
    final res = await _apiClient.pairWithPin(parsed.baseUrl, pin);
    if (res is ApiSuccess<String>) {
      _accessToken = res.data;
      await NativeBridge.instance.savePairing(parsed.baseUrl, res.data);
      _emit(_state.copyWith(
        isPairing: false,
        baseUrl: parsed.baseUrl,
        pinInput: '',
        pairingError: '',
        destination: AppDestination.home,
        activeTab: MainTab.messages,
      ));
      await _bootstrapSession();
    } else if (res is ApiUnauthorized<String>) {
      _emit(_state.copyWith(isPairing: false, pairingError: res.message));
    } else if (res is ApiError<String>) {
      _emit(_state.copyWith(isPairing: false, pairingError: res.message));
    }
  }

  Future<void> _connectWithDirectToken(String baseUrl, String token) async {
    _emit(_state.copyWith(isPairing: true, pairingError: ''));
    final statusRes = await _apiClient.getStatus(baseUrl, token);
    if (statusRes is ApiSuccess<BridgeStatus>) {
      _accessToken = token;
      await NativeBridge.instance.savePairing(baseUrl, token);
      voiceClient.setServerCapabilities(statusRes.data.voiceCapabilities);
      _emit(_state.copyWith(
        isPairing: false,
        baseUrl: baseUrl,
        bridgeStatus: statusRes.data,
        voiceConfig: statusRes.data.voiceConfig ?? _state.voiceConfig,
        activeDesktopConvId: statusRes.data.activeConversationId.isNotEmpty
            ? statusRes.data.activeConversationId
            : _state.activeDesktopConvId,
        pinInput: '',
        pairingError: '',
        destination: AppDestination.home,
        activeTab: MainTab.messages,
      ));
      await _loadDirectoryInternal(showRefresh: false);
      _fetchInitialUsageTelemetry();
      _wsClient.connect(baseUrl, token);
    } else if (statusRes is ApiUnauthorized<BridgeStatus>) {
      _emit(_state.copyWith(
        isPairing: false,
        pairingError: '二维码凭证已过期或电脑端已重置密钥，请重新扫码或输入 6 位配对码',
      ));
    } else if (statusRes is ApiError<BridgeStatus>) {
      _emit(_state.copyWith(isPairing: false, pairingError: statusRes.message));
    }
  }

  Future<void> _bootstrapSession() async {
    final baseUrl = _state.baseUrl;
    if (baseUrl.isEmpty || _accessToken.isEmpty) return;
    final statusRes = await _apiClient.getStatus(baseUrl, _accessToken);
    if (statusRes is ApiSuccess<BridgeStatus>) {
      voiceClient.setServerCapabilities(statusRes.data.voiceCapabilities);
      _emit(_state.copyWith(
        bridgeStatus: statusRes.data,
        voiceConfig: statusRes.data.voiceConfig ?? _state.voiceConfig,
        activeDesktopConvId: statusRes.data.activeConversationId.isNotEmpty
            ? statusRes.data.activeConversationId
            : _state.activeDesktopConvId,
      ));
    } else if (statusRes is ApiUnauthorized<BridgeStatus>) {
      _handleUnauthorized(statusRes.message);
      return;
    } else if (statusRes is ApiError<BridgeStatus>) {
      _emit(_state.copyWith(toastMessage: statusRes.message));
    }
    await _loadDirectoryInternal(showRefresh: false);
    _fetchInitialUsageTelemetry();
    _wsClient.connect(baseUrl, _accessToken);
  }

  // ==================== Navigation & Directory ====================

  Future<void> refreshDirectory() => _loadDirectoryInternal(showRefresh: true);

  Future<void> _loadDirectoryInternal({required bool showRefresh}) async {
    final baseUrl = _state.baseUrl;
    if (baseUrl.isEmpty || _accessToken.isEmpty) return;
    if (showRefresh) _emit(_state.copyWith(isRefreshingHome: true));
    final res = await _apiClient.listConversations(baseUrl, _accessToken, limit: 80);
    if (res is ApiSuccess<DirectoryResponse>) {
      final curConv = res.data.conversations.where((c) => c.id == _state.currentConvId).firstOrNull;
      _emit(_state.copyWith(
        isRefreshingHome: false,
        conversations: res.data.conversations,
        projects: res.data.projects,
        activeDesktopConvId: res.data.activeConversationId.isNotEmpty
            ? res.data.activeConversationId
            : _state.activeDesktopConvId,
        currentConvTitle: curConv?.title ?? _state.currentConvTitle,
        currentConvProjectId: curConv?.projectId ?? _state.currentConvProjectId,
        currentConvProjectName: curConv?.projectName ?? _state.currentConvProjectName,
      ));
    } else if (res is ApiUnauthorized<DirectoryResponse>) {
      _emit(_state.copyWith(isRefreshingHome: false));
      _handleUnauthorized(res.message);
    } else if (res is ApiError<DirectoryResponse>) {
      _emit(_state.copyWith(isRefreshingHome: false, toastMessage: res.message));
    }
  }

  void onProjectSearchQueryChanged(String q) => _emit(_state.copyWith(projectSearchQuery: q));
  void onProjectConvSearchQueryChanged(String q) => _emit(_state.copyWith(projectConvSearchQuery: q));

  void openProject(String projectId) {
    _emit(_state.copyWith(
      activeProjectId: projectId,
      projectConvSearchQuery: '',
      destination: AppDestination.projectDetail,
    ));
  }

  void navigateBackToHome() {
    _wsClient.unsubscribe();
    NativeBridge.instance.setKeepScreenOn(false);
    _emit(_state.copyWith(
      destination: AppDestination.home,
      projectConvSearchQuery: '',
    ));
    _loadDirectoryInternal(showRefresh: false);
  }

  void openConversation(
    String conversationId, {
    bool newMode = false,
    String projectId = '',
    bool fromProjectDetail = false,
  }) {
    _seenStepIds.clear();
    _chatReturnDestination = fromProjectDetail ? AppDestination.projectDetail : AppDestination.home;

    final foundConv = _state.conversations.where((c) => c.id == conversationId).firstOrNull;
    final resolvedProjectId = (foundConv?.projectId.isNotEmpty == true)
        ? foundConv!.projectId
        : (projectId.isNotEmpty ? projectId : _state.activeProjectId);
    final resolvedProjectName = (foundConv?.projectName.isNotEmpty == true)
        ? foundConv!.projectName
        : (_state.projects.where((p) => p.id == resolvedProjectId).firstOrNull?.name ?? '');

    final defaultTarget = (newMode || conversationId.isEmpty)
        ? TargetMode.newChat
        : _state.preferences.defaultTargetMode;

    _emit(_state.copyWith(
      destination: AppDestination.chat,
      currentConvId: conversationId,
      currentConvTitle: conversationId.isEmpty
          ? '新建对话'
          : (foundConv != null
              ? foundConv.title
              : '会话 ${conversationId.length > 8 ? conversationId.substring(0, 8) : conversationId}'),
      currentConvProjectId: resolvedProjectId,
      currentConvProjectName: resolvedProjectName,
      targetMode: defaultTarget,
      messages: const [],
      deliveryItems: const [],
      pendingImages: const [],
      clearUploadProgress: true,
      isLoadingMessages: conversationId.isNotEmpty,
      clearChatTelemetry: true,
    ));

    if (_state.preferences.keepScreenAwakeInChat) {
      NativeBridge.instance.setKeepScreenOn(true);
    }

    if (conversationId.isEmpty) {
      _wsClient.unsubscribe();
      return;
    }

    _wsClient.subscribe(conversationId);
    _fetchConversationMessages(conversationId);
    _fetchChatSessionTelemetry(conversationId, force: false);
  }

  void navigateBackFromChat() {
    _wsClient.unsubscribe();
    NativeBridge.instance.setKeepScreenOn(false);
    final targetDest = (_chatReturnDestination == AppDestination.projectDetail && _state.activeProjectId.isNotEmpty)
        ? AppDestination.projectDetail
        : AppDestination.home;
    _emit(_state.copyWith(
      destination: targetDest,
      pendingImages: const [],
      clearUploadProgress: true,
    ));
    _loadDirectoryInternal(showRefresh: false);
  }

  void refreshCurrentConversation() {
    final convId = _state.currentConvId;
    if (convId.isEmpty) return;
    _emit(_state.copyWith(isLoadingMessages: true));
    _fetchConversationMessages(convId);
    _fetchChatSessionTelemetry(convId, force: true);
  }

  void refreshCurrentChatTelemetry() {
    final convId = _state.currentConvId;
    if (convId.isEmpty) return;
    _fetchChatSessionTelemetry(convId, force: true);
  }

  Future<void> _fetchChatSessionTelemetry(String conversationId, {required bool force}) async {
    final baseUrl = _state.baseUrl;
    if (conversationId.isEmpty || baseUrl.isEmpty || _accessToken.isEmpty) return;
    final now = DateTime.now().millisecondsSinceEpoch;
    if (!force &&
        now - _lastChatTelemetryFetchMs < 3500 &&
        _state.currentChatTelemetry?.conversationId.toLowerCase() == conversationId.toLowerCase()) {
      return;
    }
    _lastChatTelemetryFetchMs = now;
    final res = await _apiClient.getUsageOverview(
      baseUrl,
      _accessToken,
      range: 'all',
      sessionId: conversationId,
      force: force,
    );
    if (res is ApiSuccess<UsageOverviewResponse>) {
      if (_state.currentConvId.toLowerCase() != conversationId.toLowerCase()) return;
      final sess = res.data.session;
      if (sess != null && sess.cascadeId.toLowerCase() == conversationId.toLowerCase()) {
        final latestStep = sess.recentSteps.isNotEmpty ? sess.recentSteps.last : null;
        final liveAc = _state.usageSnapshot?.activeConversation;
        final liveMatches = liveAc != null && liveAc.cascadeId.toLowerCase() == conversationId.toLowerCase();
        _emit(_state.copyWith(
          currentChatTelemetry: ChatSessionTelemetry(
            conversationId: conversationId,
            title: sess.title,
            model: sess.model,
            stepCount: sess.stepCount,
            usedPct: (liveMatches && liveAc.usedPct != null) ? liveAc.usedPct : sess.usedPct,
            ttftSec: latestStep?.ttftSec ??
                (liveMatches ? liveAc.latestTtftSec : null) ??
                sess.latestTtftSec ??
                sess.avgTtftSec,
            avgTtftSec: sess.avgTtftSec,
            tps: latestStep?.tps ?? (liveMatches ? liveAc.latestTps : null) ?? sess.latestTps ?? sess.avgTps,
            avgTps: sess.avgTps,
            cacheHitPct: latestStep?.cacheHitPct ?? sess.cacheHitPct,
            contextTokens: sess.contextTokens,
            limitTokens: sess.limitTokens,
            totalTokens: sess.totalTokens,
            costUsd: sess.costUsd,
            savedCostUsd: sess.savedCostUsd,
            recentSteps: sess.recentSteps,
          ),
        ));
      }
    }
  }

  Future<void> _fetchConversationMessages(String conversationId) async {
    final baseUrl = _state.baseUrl;
    if (baseUrl.isEmpty || _accessToken.isEmpty) return;
    final res = await _apiClient.getMessages(baseUrl, _accessToken, conversationId, limit: 80);
    if (res is ApiSuccess<TranscriptResponse>) {
      if (_state.currentConvId != conversationId) return;
      _seenStepIds.clear();
      for (final m in res.data.messages) {
        if (m.id.isNotEmpty) _seenStepIds.add(m.id);
      }
      _emit(_state.copyWith(
        isLoadingMessages: false,
        messages: res.data.messages,
        currentConvProjectName: res.data.projectName.isNotEmpty
            ? res.data.projectName
            : _state.currentConvProjectName,
      ));
    } else if (res is ApiUnauthorized<TranscriptResponse>) {
      _emit(_state.copyWith(isLoadingMessages: false));
      _handleUnauthorized(res.message);
    } else if (res is ApiError<TranscriptResponse>) {
      _emit(_state.copyWith(isLoadingMessages: false, toastMessage: res.message));
    }
  }

  // ==================== Tab 2: Usage Monitor ====================

  void setUsageRange(String range) {
    if (_state.usageRange == range && _state.usageOverview != null) return;
    _emit(_state.copyWith(usageRange: range));
    refreshUsageOverview(force: false);
  }

  Future<void> refreshUsageOverview({bool force = true}) async {
    final baseUrl = _state.baseUrl;
    if (baseUrl.isEmpty || _accessToken.isEmpty) return;
    _emit(_state.copyWith(isLoadingUsage: true, clearUsageError: true));
    final res = await _apiClient.getUsageOverview(baseUrl, _accessToken, range: _state.usageRange, force: force);
    if (res is ApiSuccess<UsageOverviewResponse>) {
      _emit(_state.copyWith(isLoadingUsage: false, usageOverview: res.data, clearUsageError: true));
    } else if (res is ApiUnauthorized<UsageOverviewResponse>) {
      _emit(_state.copyWith(isLoadingUsage: false));
      _handleUnauthorized(res.message);
    } else if (res is ApiError<UsageOverviewResponse>) {
      final friendly = (res.httpCode == 404 || res.message.toLowerCase().contains('api route not found'))
          ? '电脑端 AgyPocket 插件仍在运行旧版进程（未加载监控接口），请重载电脑端插件后刷新'
          : res.message;
      _emit(_state.copyWith(isLoadingUsage: false, usageError: friendly));
    }
  }

  Future<void> _fetchInitialUsageTelemetry() async {
    final baseUrl = _state.baseUrl;
    if (baseUrl.isEmpty || _accessToken.isEmpty) return;
    final res = await _apiClient.getUsageQuota(baseUrl, _accessToken, force: false);
    if (res is ApiSuccess<UsageLiveSnapshot>) {
      _emit(_state.copyWith(usageSnapshot: res.data));
    }
  }

  void _restartUsagePolling() {
    _usagePollingTimer?.cancel();
    final sec = _state.preferences.usageAutoRefreshSec;
    if (sec <= 0) return;
    _usagePollingTimer = Timer.periodic(Duration(seconds: sec), (_) {
      if (_state.destination == AppDestination.home &&
          _state.activeTab == MainTab.monitor &&
          _state.baseUrl.isNotEmpty) {
        refreshUsageOverview(force: false);
      }
    });
  }

  void _stopUsagePolling() {
    _usagePollingTimer?.cancel();
    _usagePollingTimer = null;
  }

  void openProjectFromUsageRank(String workspaceName, String workspacePath) {
    final normPath = workspacePath.replaceAll('\\', '/').replaceAll(RegExp(r'/+$'), '').toLowerCase();
    final normName = workspaceName.trim().toLowerCase();
    final match = _state.projects.where((p) {
      final pathMatch = p.workspacePaths.any((wp) {
        final clean = wp.replaceAll('\\', '/').replaceAll(RegExp(r'/+$'), '').toLowerCase();
        return normPath.isNotEmpty && (clean == normPath || clean.endsWith('/$normName'));
      });
      return pathMatch || p.name.toLowerCase() == normName;
    }).firstOrNull;
    if (match != null) {
      _stopUsagePolling();
      _emit(_state.copyWith(
        activeTab: MainTab.messages,
        activeProjectId: match.id,
        projectConvSearchQuery: '',
        destination: AppDestination.projectDetail,
      ));
    } else {
      _emit(_state.copyWith(toastMessage: '当前对话目录中暂未匹配到项目「$workspaceName」'));
    }
  }

  // ==================== Voice Config & Image Cache ====================

  Future<void> refreshVoiceConfig() async {
    final baseUrl = _state.baseUrl;
    if (baseUrl.isEmpty || _accessToken.isEmpty) return;
    final res = await _apiClient.getVoiceConfig(baseUrl, _accessToken);
    if (res is ApiSuccess<VoiceConfig>) {
      _emit(_state.copyWith(voiceConfig: res.data));
    } else if (res is ApiUnauthorized<VoiceConfig>) {
      _handleUnauthorized(res.message);
    }
  }

  Future<void> updateMobileVoiceSwitches({bool? bargeInEnabled, bool? autoTts}) async {
    final baseUrl = _state.baseUrl;
    if (baseUrl.isEmpty || _accessToken.isEmpty) return;
    final prev = _state.voiceConfig;
    _emit(_state.copyWith(voiceConfig: prev.copyWith(bargeInEnabled: bargeInEnabled, autoTts: autoTts)));
    final payload = <String, dynamic>{};
    if (bargeInEnabled != null) payload['bargeInEnabled'] = bargeInEnabled;
    if (autoTts != null) payload['autoTts'] = autoTts;
    final res = await _apiClient.updateVoiceConfig(baseUrl, _accessToken, payload);
    if (res is ApiSuccess<VoiceConfig>) {
      _emit(_state.copyWith(voiceConfig: res.data));
    } else if (res is ApiUnauthorized<VoiceConfig>) {
      _handleUnauthorized(res.message);
    } else if (res is ApiError<VoiceConfig>) {
      _emit(_state.copyWith(voiceConfig: prev, toastMessage: res.message));
    }
  }

  Future<void> _refreshImageCacheLabel() async {
    final nativeBytes = await NativeBridge.instance.getImageCacheSizeBytes();
    final memBytes = _imageBytesCache.values.fold<int>(0, (sum, b) => sum + b.length);
    final total = nativeBytes + memBytes;
    String label;
    if (total <= 0) {
      label = '0 KB';
    } else if (total < 1024 * 1024) {
      label = '${(total / 1024).round()} KB';
    } else {
      label = '${(total / (1024 * 1024)).toStringAsFixed(1)} MB';
    }
    _emit(_state.copyWith(imageCacheSizeLabel: label));
  }

  Future<void> clearImageCache() async {
    _imageBytesCache.clear();
    PaintingBinding.instance.imageCache.clear();
    await NativeBridge.instance.clearNativeImageCache();
    await _refreshImageCacheLabel();
    _emit(_state.copyWith(toastMessage: '已清理本地图片缓存'));
  }

  // ==================== Chat Composer & Image Attachments ====================

  void setTargetMode(TargetMode mode) => _emit(_state.copyWith(targetMode: mode));
  void onComposerTextChanged(String text) => _emit(_state.copyWith(composerText: text));

  Future<void> pickImagesFromGallery() async {
    final remaining = maxPendingImages - _state.pendingImages.length;
    if (remaining <= 0) {
      _emit(_state.copyWith(toastMessage: '单次最多同时发送 $maxPendingImages 张图片'));
      return;
    }
    final picked = await NativeBridge.instance.pickImages(maxCount: remaining);
    if (picked.isEmpty) return;
    final merged = [..._state.pendingImages, ...picked].take(maxPendingImages).toList();
    _emit(_state.copyWith(pendingImages: merged));
  }

  Future<void> capturePhotoFromCamera() async {
    if (_state.pendingImages.length >= maxPendingImages) {
      _emit(_state.copyWith(toastMessage: '单次最多同时发送 $maxPendingImages 张图片'));
      return;
    }
    final photo = await NativeBridge.instance.takePhoto();
    if (photo == null) return;
    _emit(_state.copyWith(pendingImages: [..._state.pendingImages, photo]));
  }

  void removePendingImage(String id) {
    _emit(_state.copyWith(
      pendingImages: _state.pendingImages.where((e) => e.id != id).toList(),
    ));
  }

  Future<void> sendCurrentMessage({bool viaVoiceGateway = false}) async {
    final text = _state.composerText.trim();
    final images = _state.pendingImages;
    if ((text.isEmpty && images.isEmpty) || _state.isSending) return;

    if (viaVoiceGateway && images.isEmpty && _state.wsConnected) {
      final ok = voiceClient.sendVoiceTextUtterance(
        text: text,
        target: _state.targetMode == TargetMode.newChat ? TargetMode.newChat : TargetMode.current,
        conversationId: _state.currentConvId,
      );
      if (ok) _emit(_state.copyWith(composerText: ''));
      return;
    }

    _emit(_state.copyWith(isSending: true, clearUploadProgress: true));
    final uploadedIds = <String>[];

    for (var i = 0; i < images.length; i++) {
      _emit(_state.copyWith(uploadProgressText: '正在上传图片 ${i + 1}/${images.length}…'));
      final img = images[i];
      final uploadRes = await _apiClient.uploadImage(
        baseUrl: _state.baseUrl,
        token: _accessToken,
        bytes: img.bytes,
        mimeType: img.mimeType,
        filename: img.filename,
      );
      if (uploadRes is ApiSuccess<MediaAttachment>) {
        uploadedIds.add(uploadRes.data.id);
      } else if (uploadRes is ApiUnauthorized<MediaAttachment>) {
        _emit(_state.copyWith(isSending: false, clearUploadProgress: true));
        _handleUnauthorized(uploadRes.message);
        return;
      } else if (uploadRes is ApiError<MediaAttachment>) {
        _emit(_state.copyWith(isSending: false, clearUploadProgress: true, toastMessage: uploadRes.message));
        return;
      }
    }

    if (uploadedIds.isNotEmpty) {
      _emit(_state.copyWith(uploadProgressText: '正在送入电脑对话…'));
    }

    final dev = _state.deviceInfo.deviceType;
    final res = await _apiClient.sendMessage(
      baseUrl: _state.baseUrl,
      token: _accessToken,
      text: text,
      target: _state.targetMode,
      conversationId: _state.currentConvId,
      projectId: _state.currentConvProjectId,
      mediaIds: uploadedIds,
      clientName: _state.deviceInfo.clientName,
      inputSource: uploadedIds.isNotEmpty ? '${dev}_app_multimodal' : '${dev}_app_ime',
    );

    if (res is ApiSuccess<DeliveryItem?>) {
      final item = res.data;
      final nextDeliveries = item != null ? _upsertDelivery(_state.deliveryItems, item) : _state.deliveryItems;
      _emit(_state.copyWith(
        isSending: false,
        clearUploadProgress: true,
        composerText: '',
        pendingImages: const [],
        deliveryItems: nextDeliveries,
      ));
      if (item != null) {
        _maybeBindCreatedConversation(item);
        if (item.status == 'delivered') _schedulePruneDelivered(item.id);
      }
    } else if (res is ApiUnauthorized<DeliveryItem?>) {
      _emit(_state.copyWith(isSending: false, clearUploadProgress: true));
      _handleUnauthorized(res.message);
    } else if (res is ApiError<DeliveryItem?>) {
      _emit(_state.copyWith(isSending: false, clearUploadProgress: true, toastMessage: res.message));
    }
  }

  // ==================== Image Viewer & Gallery Save ====================

  void openImageViewer(List<MediaAttachment> images, int index) {
    if (images.isEmpty) return;
    _emit(_state.copyWith(
      imageViewer: ImageViewerState(images: images, initialIndex: index.clamp(0, images.length - 1)),
    ));
  }

  void closeImageViewer() => _emit(_state.copyWith(clearImageViewer: true));

  Future<void> saveAttachmentToGallery(MediaAttachment att) async {
    if (_state.isSavingImage || _state.baseUrl.isEmpty) return;
    _emit(_state.copyWith(isSavingImage: true));
    final fullUrl = att.fullUrl(_state.baseUrl);
    final dl = await _apiClient.downloadImageBytes(fullUrl, _accessToken);
    if (dl is ApiSuccess<(Uint8List, String)>) {
      try {
        final msg = await NativeBridge.instance.saveImageToGallery(
          bytes: dl.data.$1,
          filename: att.filename,
          mimeType: dl.data.$2.isNotEmpty ? dl.data.$2 : att.mimeType,
        );
        _emit(_state.copyWith(isSavingImage: false, toastMessage: msg));
      } catch (e) {
        _emit(_state.copyWith(isSavingImage: false, toastMessage: '保存失败：$e'));
      }
    } else if (dl is ApiUnauthorized<(Uint8List, String)>) {
      _emit(_state.copyWith(isSavingImage: false, clearImageViewer: true));
      _handleUnauthorized(dl.message);
    } else if (dl is ApiError<(Uint8List, String)>) {
      _emit(_state.copyWith(isSavingImage: false, toastMessage: dl.message));
    }
  }

  // ==================== Voice Sheet & Phone-Call Mode ====================

  void openVoiceSheet() {
    if (!_state.voiceCallReady) return;
    _emit(_state.copyWith(showVoiceSheet: true));
  }
  void closeVoiceSheet() => _emit(_state.copyWith(showVoiceSheet: false));

  Future<void> startPhoneVoiceCall() async {
    await voiceClient.startFullDuplexCall(
      conversationId: _state.currentConvId,
      adapterId: 'realtime-voice-control-stub',
      mode: _state.voiceConfig.computerControlEnabled ? 'computer_control' : 'duplex_realtime',
    );
  }

  Future<void> endPhoneVoiceCall() => voiceClient.endFullDuplexCall();

  Future<void> runVoicePipelineDiagnostic() async {
    voiceClient.appendLog('开始测试预留实时语音控制通道');
    final started = voiceClient.startSession(
      adapterId: 'realtime-voice-control-stub',
      mode: 'duplex_realtime',
      conversationId: _state.currentConvId,
    );
    if (!started) return;
    await Future<void>.delayed(const Duration(milliseconds: 250));
    voiceClient.sendProbeAudioFrame(seq: 1);
    await Future<void>.delayed(const Duration(milliseconds: 280));
    voiceClient.sendBargeIn();
    await Future<void>.delayed(const Duration(milliseconds: 280));
    voiceClient.stopSession();
  }

  void sendViaVoiceRouteFromSheet() {
    if (_state.composerText.trim().isEmpty) {
      voiceClient.appendLog('请先进入对话并在底部输入框填写内容');
      return;
    }
    closeVoiceSheet();
    sendCurrentMessage(viaVoiceGateway: true);
  }

  Future<void> disconnectPairing() async {
    _stopUsagePolling();
    if (voiceClient.state.isInPhoneCall) {
      await voiceClient.endFullDuplexCall();
    }
    _wsClient.disconnect();
    await NativeBridge.instance.clearToken();
    _accessToken = '';
    _seenStepIds.clear();
    _emit(_state.copyWith(
      destination: AppDestination.pairing,
      activeTab: MainTab.messages,
      wsConnected: false,
      pairingError: '已主动断开配对',
      showVoiceSheet: false,
      clearImageViewer: true,
      conversations: const [],
      projects: const [],
      messages: const [],
      deliveryItems: const [],
      pendingImages: const [],
      clearUsageSnapshot: true,
      clearUsageOverview: true,
    ));
  }

  void clearToastMessage() => _emit(_state.copyWith(clearToast: true));

  void _handleUnauthorized(String message) {
    _wsClient.disconnect();
    NativeBridge.instance.clearToken();
    _accessToken = '';
    _emit(_state.copyWith(
      destination: AppDestination.pairing,
      wsConnected: false,
      showVoiceSheet: false,
      clearImageViewer: true,
      pairingError: message.isNotEmpty ? message : '配对凭证已失效，请重新扫码或输入配对码',
    ));
  }

  void _schedulePruneDelivered(String itemId) {
    Timer(const Duration(milliseconds: 1800), () {
      _emit(_state.copyWith(
        deliveryItems: _state.deliveryItems
            .where((d) => !(d.id == itemId && d.status == 'delivered'))
            .toList(),
      ));
    });
  }

  void _handleWsEvent(WsEvent event) {
    switch (event) {
      case WsAuthOk():
        voiceClient.setServerCapabilities(event.voiceCapabilities);
        _emit(_state.copyWith(
          bridgeStatus: event.status,
          voiceConfig: event.voiceConfig ?? event.status.voiceConfig ?? _state.voiceConfig,
          usageSnapshot: event.usageSnapshot ?? _state.usageSnapshot,
          wsConnected: true,
          activeDesktopConvId: event.status.activeConversationId.isNotEmpty
              ? event.status.activeConversationId
              : _state.activeDesktopConvId,
        ));
        break;

      case WsAuthRevoked():
        _handleUnauthorized(event.reason);
        break;

      case WsBridgeStatusUpdated():
        _emit(_state.copyWith(
          bridgeStatus: event.status,
          voiceConfig: event.status.voiceConfig ?? _state.voiceConfig,
          activeDesktopConvId: event.status.activeConversationId.isNotEmpty
              ? event.status.activeConversationId
              : _state.activeDesktopConvId,
        ));
        break;

      case WsUsageSnapshotUpdated():
        final ac = event.snapshot.activeConversation;
        ChatSessionTelemetry? nextTel = _state.currentChatTelemetry;
        if (_state.destination == AppDestination.chat &&
            ac != null &&
            ac.cascadeId.toLowerCase() == _state.currentConvId.toLowerCase()) {
          nextTel = (nextTel ?? ChatSessionTelemetry(conversationId: _state.currentConvId)).copyWith(
            usedPct: ac.usedPct,
            ttftSec: ac.latestTtftSec,
            tps: ac.latestTps,
          );
        }
        _emit(_state.copyWith(usageSnapshot: event.snapshot, currentChatTelemetry: nextTel));
        break;

      case WsVoiceConfigUpdated():
        _emit(_state.copyWith(voiceConfig: event.config));
        break;

      case WsTranscriptAppended():
        if (_state.destination == AppDestination.chat && event.conversationId == _state.currentConvId) {
          final fresh = event.items.where((m) => m.id.isEmpty || _seenStepIds.add(m.id)).toList();
          if (fresh.isNotEmpty) {
            final hasMain = fresh.any((m) => m.role == 'user' || m.role == 'assistant');
            _emit(_state.copyWith(
              messages: [..._state.messages, ...fresh],
              deliveryItems: hasMain
                  ? _state.deliveryItems.where((d) => d.status != 'delivered').toList()
                  : _state.deliveryItems,
            ));
            if (fresh.any((m) => m.role == 'assistant')) {
              _fetchChatSessionTelemetry(event.conversationId, force: false);
            }
          }
        }
        break;

      case WsDeliveryUpdated():
        final matches = event.item.conversationId.isEmpty ||
            event.item.conversationId == _state.currentConvId ||
            event.item.continuedFromId == _state.currentConvId;
        if (_state.destination == AppDestination.chat && matches) {
          _emit(_state.copyWith(deliveryItems: _upsertDelivery(_state.deliveryItems, event.item)));
          _maybeBindCreatedConversation(event.item);
          if (event.item.status == 'delivered') _schedulePruneDelivered(event.item.id);
        }
        break;

      case WsTaskCompleted():
        if (_state.preferences.taskCompleteNotifyEnabled) {
          NativeBridge.instance.showTaskCompletedNotification(
            conversationId: event.conversationId,
            title: event.title,
            projectName: event.projectName,
            preview: event.preview,
          );
          final banner = TaskCompletedBanner(
            conversationId: event.conversationId,
            title: event.title,
            projectName: event.projectName,
            preview: event.preview,
            completedAt: event.completedAt,
          );
          _emit(_state.copyWith(activeTaskBanner: banner));
          _taskBannerTimer?.cancel();
          _taskBannerTimer = Timer(const Duration(milliseconds: 6500), () {
            if (_state.activeTaskBanner?.completedAt == banner.completedAt) {
              _emit(_state.copyWith(clearTaskBanner: true));
            }
          });
        }
        if (_state.destination == AppDestination.chat && event.conversationId == _state.currentConvId) {
          _fetchChatSessionTelemetry(event.conversationId, force: false);
        }
        _loadDirectoryInternal(showRefresh: false);
        break;

      case WsConversationsUpdated():
        _loadDirectoryInternal(showRefresh: false);
        break;

      case WsVoiceFrame():
        voiceClient.handleServerEvent(event.type, event.raw);
        if (event.dispatchItem != null && _state.destination == AppDestination.chat) {
          _emit(_state.copyWith(
            deliveryItems: _upsertDelivery(_state.deliveryItems, event.dispatchItem!),
          ));
        }
        break;

      case WsBinaryAudioFrame():
        voiceClient.handleBinaryDownlinkAudio(event.bytes);
        break;
    }
  }

  void _maybeBindCreatedConversation(DeliveryItem item) {
    final createdId = item.createdConversationId;
    if (createdId.isEmpty) return;
    final shouldSwitch = _state.currentConvId.isEmpty ||
        _state.currentConvId == item.continuedFromId ||
        _state.currentConvId == item.conversationId;
    if (!shouldSwitch || _state.currentConvId == createdId) return;

    _wsClient.subscribe(createdId);
    _emit(_state.copyWith(
      currentConvId: createdId,
      activeDesktopConvId: createdId,
      targetMode: TargetMode.continueChat,
      toastMessage: item.continuationMode == 'relay' ? '已后台接力开启续写会话（免打开侧边栏）' : _state.toastMessage,
    ));
    _fetchConversationMessages(createdId);
  }

  List<DeliveryItem> _upsertDelivery(List<DeliveryItem> list, DeliveryItem incoming) {
    final idx = list.indexWhere((e) => e.id == incoming.id);
    if (idx >= 0) {
      final copy = List<DeliveryItem>.from(list);
      copy[idx] = incoming;
      return copy;
    }
    return [...list, incoming];
  }

  @override
  void dispose() {
    _usagePollingTimer?.cancel();
    _taskBannerTimer?.cancel();
    _wsConnSub?.cancel();
    _wsEventSub?.cancel();
    voiceClient.dispose();
    _wsClient.dispose();
    _apiClient.dispose();
    super.dispose();
  }
}
