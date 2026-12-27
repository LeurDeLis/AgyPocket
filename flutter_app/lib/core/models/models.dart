// Data models and protocol parsers 1:1 aligned with Android Beta Models.kt & PROTOCOL.md

enum TargetMode {
  continueChat('continue'),
  current('current'),
  newChat('new');

  const TargetMode(this.wireValue);
  final String wireValue;

  static TargetMode fromWire(String? value) {
    switch (value) {
      case 'current':
        return TargetMode.current;
      case 'new':
        return TargetMode.newChat;
      default:
        return TargetMode.continueChat;
    }
  }
}

enum MainTab { messages, monitor, settings }

enum AppDestination { pairing, home, projectDetail, chat }

enum ThemeModePref {
  light('light', '浅色'),
  dark('dark', '深色'),
  system('system', '跟随系统');

  const ThemeModePref(this.wireValue, this.label);
  final String wireValue;
  final String label;

  static ThemeModePref fromWire(String? value) {
    final v = (value ?? '').toLowerCase();
    for (final e in values) {
      if (e.wireValue == v) return e;
    }
    return ThemeModePref.light;
  }
}

enum ChatFontSize {
  small('sm', '小', 13.5, 1.48),
  medium('md', '标准', 15.0, 1.50),
  large('lg', '大', 17.0, 1.50);

  const ChatFontSize(this.wireValue, this.label, this.bodySp, this.lineHeightFactor);
  final String wireValue;
  final String label;
  final double bodySp;
  final double lineHeightFactor;

  static ChatFontSize fromWire(String? value) {
    final v = (value ?? '').toLowerCase();
    for (final e in values) {
      if (e.wireValue == v) return e;
    }
    return ChatFontSize.medium;
  }
}

enum MonitorModule {
  quota('quota', '配额池'),
  context('context', '实时上下文'),
  kpi('kpi', '指标汇总'),
  chart('chart', '消耗走势'),
  rank('rank', '消耗排行');

  const MonitorModule(this.key, this.label);
  final String key;
  final String label;

  static Set<MonitorModule> get defaultVisible => values.toSet();
}

enum ChatNotchSide {
  left('left', '左侧'),
  right('right', '右侧');

  const ChatNotchSide(this.wireValue, this.label);
  final String wireValue;
  final String label;

  static ChatNotchSide fromWire(String? value) {
    return (value ?? '').toLowerCase() == 'left' ? left : right;
  }
}

enum ChatNotchVertical {
  top('top', '顶部'),
  center('center', '居中'),
  bottom('bottom', '底部');

  const ChatNotchVertical(this.wireValue, this.label);
  final String wireValue;
  final String label;

  static ChatNotchVertical fromWire(String? value) {
    switch ((value ?? '').toLowerCase()) {
      case 'top':
        return top;
      case 'bottom':
        return bottom;
      default:
        return center;
    }
  }
}

class AppPreferences {
  const AppPreferences({
    this.themeMode = ThemeModePref.light,
    this.chatFontSize = ChatFontSize.medium,
    this.collapseThinkingByDefault = true,
    this.collapseToolsByDefault = true,
    this.defaultTargetMode = TargetMode.continueChat,
    this.hapticFeedbackEnabled = true,
    this.keepScreenAwakeInChat = false,
    this.autoReconnectEnabled = true,
    this.usageAutoRefreshSec = 15,
    this.visibleMonitorModules = const {
      MonitorModule.quota,
      MonitorModule.context,
      MonitorModule.kpi,
      MonitorModule.chart,
      MonitorModule.rank,
    },
    this.chatNotchEnabled = true,
    this.chatNotchAlwaysVisible = true,
    this.chatNotchAutoHide = true,
    this.chatNotchIdleSec = 5,
    this.chatNotchSide = ChatNotchSide.right,
    this.chatNotchVertical = ChatNotchVertical.center,
    this.taskCompleteNotifyEnabled = true,
    this.enterToSend = false,
    this.tabletPhoneFramePreview = false,
  });

  final ThemeModePref themeMode;
  final ChatFontSize chatFontSize;
  final bool collapseThinkingByDefault;
  final bool collapseToolsByDefault;
  final TargetMode defaultTargetMode;
  final bool hapticFeedbackEnabled;
  final bool keepScreenAwakeInChat;
  final bool autoReconnectEnabled;
  final int usageAutoRefreshSec;
  final Set<MonitorModule> visibleMonitorModules;
  final bool chatNotchEnabled;
  final bool chatNotchAlwaysVisible;
  final bool chatNotchAutoHide;
  final int chatNotchIdleSec;
  final ChatNotchSide chatNotchSide;
  final ChatNotchVertical chatNotchVertical;
  final bool taskCompleteNotifyEnabled;
  final bool enterToSend;
  final bool tabletPhoneFramePreview;

  AppPreferences copyWith({
    ThemeModePref? themeMode,
    ChatFontSize? chatFontSize,
    bool? collapseThinkingByDefault,
    bool? collapseToolsByDefault,
    TargetMode? defaultTargetMode,
    bool? hapticFeedbackEnabled,
    bool? keepScreenAwakeInChat,
    bool? autoReconnectEnabled,
    int? usageAutoRefreshSec,
    Set<MonitorModule>? visibleMonitorModules,
    bool? chatNotchEnabled,
    bool? chatNotchAlwaysVisible,
    bool? chatNotchAutoHide,
    int? chatNotchIdleSec,
    ChatNotchSide? chatNotchSide,
    ChatNotchVertical? chatNotchVertical,
    bool? taskCompleteNotifyEnabled,
    bool? enterToSend,
    bool? tabletPhoneFramePreview,
  }) {
    return AppPreferences(
      themeMode: themeMode ?? this.themeMode,
      chatFontSize: chatFontSize ?? this.chatFontSize,
      collapseThinkingByDefault: collapseThinkingByDefault ?? this.collapseThinkingByDefault,
      collapseToolsByDefault: collapseToolsByDefault ?? this.collapseToolsByDefault,
      defaultTargetMode: defaultTargetMode ?? this.defaultTargetMode,
      hapticFeedbackEnabled: hapticFeedbackEnabled ?? this.hapticFeedbackEnabled,
      keepScreenAwakeInChat: keepScreenAwakeInChat ?? this.keepScreenAwakeInChat,
      autoReconnectEnabled: autoReconnectEnabled ?? this.autoReconnectEnabled,
      usageAutoRefreshSec: usageAutoRefreshSec ?? this.usageAutoRefreshSec,
      visibleMonitorModules: visibleMonitorModules ?? this.visibleMonitorModules,
      chatNotchEnabled: chatNotchEnabled ?? this.chatNotchEnabled,
      chatNotchAlwaysVisible: chatNotchAlwaysVisible ?? this.chatNotchAlwaysVisible,
      chatNotchAutoHide: chatNotchAutoHide ?? this.chatNotchAutoHide,
      chatNotchIdleSec: chatNotchIdleSec ?? this.chatNotchIdleSec,
      chatNotchSide: chatNotchSide ?? this.chatNotchSide,
      chatNotchVertical: chatNotchVertical ?? this.chatNotchVertical,
      taskCompleteNotifyEnabled: taskCompleteNotifyEnabled ?? this.taskCompleteNotifyEnabled,
      enterToSend: enterToSend ?? this.enterToSend,
      tabletPhoneFramePreview: tabletPhoneFramePreview ?? this.tabletPhoneFramePreview,
    );
  }

  Map<String, dynamic> toJson() => {
        'themeMode': themeMode.wireValue,
        'chatFontSize': chatFontSize.wireValue,
        'collapseThinkingByDefault': collapseThinkingByDefault,
        'collapseToolsByDefault': collapseToolsByDefault,
        'defaultTargetMode': defaultTargetMode.wireValue,
        'hapticFeedbackEnabled': hapticFeedbackEnabled,
        'keepScreenAwakeInChat': keepScreenAwakeInChat,
        'autoReconnectEnabled': autoReconnectEnabled,
        'usageAutoRefreshSec': usageAutoRefreshSec,
        'visibleMonitorModules': visibleMonitorModules.map((e) => e.key).toList(),
        'chatNotchEnabled': chatNotchEnabled,
        'chatNotchAlwaysVisible': chatNotchAlwaysVisible,
        'chatNotchAutoHide': chatNotchAutoHide,
        'chatNotchIdleSec': chatNotchIdleSec,
        'chatNotchSide': chatNotchSide.wireValue,
        'chatNotchVertical': chatNotchVertical.wireValue,
        'taskCompleteNotifyEnabled': taskCompleteNotifyEnabled,
        'enterToSend': enterToSend,
        'tabletPhoneFramePreview': tabletPhoneFramePreview,
      };

  static AppPreferences fromJson(Map<String, dynamic>? m) {
    if (m == null) return const AppPreferences();
    final rawMods = m['visibleMonitorModules'];
    Set<MonitorModule> mods = MonitorModule.defaultVisible;
    if (rawMods is List) {
      final parsed = rawMods
          .map((k) => MonitorModule.values.where((e) => e.key == k.toString()).firstOrNull)
          .whereType<MonitorModule>()
          .toSet();
      if (parsed.isNotEmpty) mods = parsed;
    }
    return AppPreferences(
      themeMode: ThemeModePref.fromWire(m['themeMode']?.toString()),
      chatFontSize: ChatFontSize.fromWire(m['chatFontSize']?.toString()),
      collapseThinkingByDefault: _bool(m['collapseThinkingByDefault'], true),
      collapseToolsByDefault: _bool(m['collapseToolsByDefault'], true),
      defaultTargetMode: TargetMode.fromWire(m['defaultTargetMode']?.toString()),
      hapticFeedbackEnabled: _bool(m['hapticFeedbackEnabled'], true),
      keepScreenAwakeInChat: _bool(m['keepScreenAwakeInChat'], false),
      autoReconnectEnabled: _bool(m['autoReconnectEnabled'], true),
      usageAutoRefreshSec: _int(m['usageAutoRefreshSec'], 15),
      visibleMonitorModules: mods,
      chatNotchEnabled: _bool(m['chatNotchEnabled'], true),
      chatNotchAlwaysVisible: _bool(m['chatNotchAlwaysVisible'], true),
      chatNotchAutoHide: _bool(m['chatNotchAutoHide'], true),
      chatNotchIdleSec: _int(m['chatNotchIdleSec'], 5).clamp(3, 60),
      chatNotchSide: ChatNotchSide.fromWire(m['chatNotchSide']?.toString()),
      chatNotchVertical: ChatNotchVertical.fromWire(m['chatNotchVertical']?.toString()),
      taskCompleteNotifyEnabled: _bool(m['taskCompleteNotifyEnabled'], true),
      enterToSend: _bool(m['enterToSend'], false),
      tabletPhoneFramePreview: _bool(m['tabletPhoneFramePreview'], false),
    );
  }
}

class SavedPairing {
  const SavedPairing({required this.baseUrl, required this.accessToken});
  final String baseUrl;
  final String accessToken;
}

class PickedLocalImage {
  const PickedLocalImage({
    required this.id,
    required this.bytes,
    required this.mimeType,
    required this.filename,
  });

  final String id;
  final List<int> bytes;
  final String mimeType;
  final String filename;
}

class ImageViewerState {
  const ImageViewerState({required this.images, this.initialIndex = 0});
  final List<MediaAttachment> images;
  final int initialIndex;
}

class TaskCompletedBanner {
  const TaskCompletedBanner({
    required this.conversationId,
    required this.title,
    required this.projectName,
    required this.preview,
    required this.completedAt,
  });

  final String conversationId;
  final String title;
  final String projectName;
  final String preview;
  final String completedAt;
}

class ChatSessionTelemetry {
  const ChatSessionTelemetry({
    required this.conversationId,
    this.title = '',
    this.model = '',
    this.stepCount = 0,
    this.usedPct,
    this.ttftSec,
    this.avgTtftSec,
    this.tps,
    this.avgTps,
    this.cacheHitPct,
    this.contextTokens,
    this.limitTokens,
    this.totalTokens = 0,
    this.costUsd = 0.0,
    this.savedCostUsd = 0.0,
    this.recentSteps = const [],
  });

  final String conversationId;
  final String title;
  final String model;
  final int stepCount;
  final double? usedPct;
  final double? ttftSec;
  final double? avgTtftSec;
  final double? tps;
  final double? avgTps;
  final double? cacheHitPct;
  final int? contextTokens;
  final int? limitTokens;
  final int totalTokens;
  final double costUsd;
  final double savedCostUsd;
  final List<UsageRecentStep> recentSteps;

  ChatSessionTelemetry copyWith({
    double? usedPct,
    double? ttftSec,
    double? tps,
  }) {
    return ChatSessionTelemetry(
      conversationId: conversationId,
      title: title,
      model: model,
      stepCount: stepCount,
      usedPct: usedPct ?? this.usedPct,
      ttftSec: ttftSec ?? this.ttftSec,
      avgTtftSec: avgTtftSec,
      tps: tps ?? this.tps,
      avgTps: avgTps,
      cacheHitPct: cacheHitPct,
      contextTokens: contextTokens,
      limitTokens: limitTokens,
      totalTokens: totalTokens,
      costUsd: costUsd,
      savedCostUsd: savedCostUsd,
      recentSteps: recentSteps,
    );
  }
}

class VoiceConfig {
  const VoiceConfig({
    this.provider = 'ime_dictation',
    this.mode = 'ime_dictation',
    this.endpoint = '',
    this.model = '',
    this.hasApiKey = false,
    this.apiKeyMasked = '',
    this.autoTts = false,
    this.bargeInEnabled = true,
    this.computerControlEnabled = false,
    this.callReady = false,
    this.sampleRate = 16000,
    this.storageLocation = 'desktop_plugin',
    this.updatedAt = '',
  });

  final String provider;
  final String mode;
  final String endpoint;
  final String model;
  final bool hasApiKey;
  final String apiKeyMasked;
  final bool autoTts;
  final bool bargeInEnabled;
  final bool computerControlEnabled;
  final bool callReady;
  final int sampleRate;
  final String storageLocation;
  final String updatedAt;

  VoiceConfig copyWith({bool? bargeInEnabled, bool? autoTts}) {
    return VoiceConfig(
      provider: provider,
      mode: mode,
      endpoint: endpoint,
      model: model,
      hasApiKey: hasApiKey,
      apiKeyMasked: apiKeyMasked,
      autoTts: autoTts ?? this.autoTts,
      bargeInEnabled: bargeInEnabled ?? this.bargeInEnabled,
      computerControlEnabled: computerControlEnabled,
      callReady: callReady,
      sampleRate: sampleRate,
      storageLocation: storageLocation,
      updatedAt: updatedAt,
    );
  }
}

class UsageQuotaPool {
  const UsageQuotaPool({
    required this.poolKey,
    required this.poolName,
    required this.family,
    this.remaining5hPct,
    this.remainingWeeklyPct,
    this.reset5hMs,
    this.resetWeeklyMs,
    this.cycle5hTokens = 0,
    this.cycle5hCostUsd = 0.0,
    this.cycleWeeklyTokens = 0,
    this.cycleWeeklyCostUsd = 0.0,
  });

  final String poolKey;
  final String poolName;
  final String family;
  final int? remaining5hPct;
  final int? remainingWeeklyPct;
  final int? reset5hMs;
  final int? resetWeeklyMs;
  final int cycle5hTokens;
  final double cycle5hCostUsd;
  final int cycleWeeklyTokens;
  final double cycleWeeklyCostUsd;
}

class UsageQuotas {
  const UsageQuotas({
    required this.updatedAtMs,
    required this.ageMs,
    required this.isStale,
    required this.pools,
  });

  final int updatedAtMs;
  final int ageMs;
  final bool isStale;
  final List<UsageQuotaPool> pools;
}

class UsageHealthSummary {
  const UsageHealthSummary({
    this.tone = 'ok',
    this.statusText = '等待监控同步',
    this.tightestPoolName = '配额池',
    this.tightestPoolPct,
    this.contextUsedPct,
    this.latestTps,
    this.latestTtftSec,
    this.runningCount = 0,
  });

  final String tone;
  final String statusText;
  final String tightestPoolName;
  final int? tightestPoolPct;
  final double? contextUsedPct;
  final double? latestTps;
  final double? latestTtftSec;
  final int runningCount;
}

class UsageActiveConversation {
  const UsageActiveConversation({
    required this.cascadeId,
    required this.isRunning,
    required this.stepCount,
    this.usedPct,
    this.latestTps,
    this.avgTps,
    this.latestTtftSec,
  });

  final String cascadeId;
  final bool isRunning;
  final int stepCount;
  final double? usedPct;
  final double? latestTps;
  final double? avgTps;
  final double? latestTtftSec;
}

class UsageLiveSnapshot {
  const UsageLiveSnapshot({
    this.installed = false,
    this.updatedAtMs = 0,
    this.runningCount = 0,
    this.runningSubCount = 0,
    this.hasWaiting = false,
    this.quotas,
    this.activeConversation,
    this.health = const UsageHealthSummary(),
  });

  final bool installed;
  final int updatedAtMs;
  final int runningCount;
  final int runningSubCount;
  final bool hasWaiting;
  final UsageQuotas? quotas;
  final UsageActiveConversation? activeConversation;
  final UsageHealthSummary health;
}

class UsageWindowBucket {
  const UsageWindowBucket({
    this.calls = 0,
    this.sessions = 0,
    this.inputTokens = 0,
    this.cacheReadTokens = 0,
    this.outputTokens = 0,
    this.thinkingTokens = 0,
    this.responseTokens = 0,
    this.totalTokens = 0,
    this.cacheHitPct,
    this.costUsd = 0.0,
    this.savedCostUsd = 0.0,
  });

  final int calls;
  final int sessions;
  final int inputTokens;
  final int cacheReadTokens;
  final int outputTokens;
  final int thinkingTokens;
  final int responseTokens;
  final int totalTokens;
  final double? cacheHitPct;
  final double costUsd;
  final double savedCostUsd;
}

class UsageContextSegment {
  const UsageContextSegment({
    required this.key,
    required this.label,
    required this.tokens,
    required this.pct,
  });

  final String key;
  final String label;
  final int tokens;
  final double pct;
}

class UsageRecentStep {
  const UsageRecentStep({
    required this.index,
    required this.model,
    this.inputTokens = 0,
    this.cacheReadTokens = 0,
    this.outputTokens = 0,
    this.thinkingTokens = 0,
    this.tps,
    this.ttftSec,
    this.cacheHitPct,
    this.costUsd,
    this.isSubagent = false,
    this.isCompaction = false,
    this.createdAtMs = 0,
    this.anomalyKind,
  });

  final int index;
  final String model;
  final int inputTokens;
  final int cacheReadTokens;
  final int outputTokens;
  final int thinkingTokens;
  final double? tps;
  final double? ttftSec;
  final double? cacheHitPct;
  final double? costUsd;
  final bool isSubagent;
  final bool isCompaction;
  final int createdAtMs;
  final String? anomalyKind;

  int get contextTokens => inputTokens + cacheReadTokens;
  int get responseTokens => (outputTokens - thinkingTokens).clamp(0, 1 << 60);
}

class UsageSessionStats {
  const UsageSessionStats({
    required this.cascadeId,
    required this.title,
    required this.workspaceName,
    required this.model,
    required this.stepCount,
    required this.subagentCount,
    required this.totalTokens,
    this.cacheHitPct,
    this.latestTps,
    this.avgTps,
    this.latestTtftSec,
    this.avgTtftSec,
    required this.costUsd,
    required this.savedCostUsd,
    this.usedPct,
    this.contextTokens,
    this.limitTokens,
    required this.recentSteps,
  });

  final String cascadeId;
  final String title;
  final String workspaceName;
  final String model;
  final int stepCount;
  final int subagentCount;
  final int totalTokens;
  final double? cacheHitPct;
  final double? latestTps;
  final double? avgTps;
  final double? latestTtftSec;
  final double? avgTtftSec;
  final double costUsd;
  final double savedCostUsd;
  final double? usedPct;
  final int? contextTokens;
  final int? limitTokens;
  final List<UsageRecentStep> recentSteps;
}

class UsageDailyPoint {
  const UsageDailyPoint({
    required this.date,
    required this.calls,
    required this.totalTokens,
    required this.costUsd,
    this.level = 0,
  });

  final String date;
  final int calls;
  final int totalTokens;
  final double costUsd;
  final int level;
}

class UsageModelRank {
  const UsageModelRank({
    required this.label,
    required this.shortName,
    required this.calls,
    required this.totalTokens,
    required this.costUsd,
    required this.tokenSharePct,
    this.cacheHitPct,
    this.avgTps,
  });

  final String label;
  final String shortName;
  final int calls;
  final int totalTokens;
  final double costUsd;
  final double tokenSharePct;
  final double? cacheHitPct;
  final double? avgTps;
}

class UsageWorkspaceRank {
  const UsageWorkspaceRank({
    required this.workspaceName,
    required this.workspacePath,
    required this.calls,
    required this.sessions,
    required this.totalTokens,
    required this.costUsd,
  });

  final String workspaceName;
  final String workspacePath;
  final int calls;
  final int sessions;
  final int totalTokens;
  final double costUsd;
}

class UsageOverviewResponse {
  const UsageOverviewResponse({
    this.installed = false,
    this.source = 'fallback',
    this.reason = '',
    this.range = '7d',
    this.hasData = false,
    this.updatedAtMs = 0,
    this.runningCount = 0,
    this.runningSubCount = 0,
    this.health = const UsageHealthSummary(),
    this.quotas,
    this.session,
    this.contextComposition = const [],
    this.windows = const {},
    this.daily14 = const [],
    this.heatmapDays = const [],
    this.models = const [],
    this.workspaces = const [],
  });

  final bool installed;
  final String source;
  final String reason;
  final String range;
  final bool hasData;
  final int updatedAtMs;
  final int runningCount;
  final int runningSubCount;
  final UsageHealthSummary health;
  final UsageQuotas? quotas;
  final UsageSessionStats? session;
  final List<UsageContextSegment> contextComposition;
  final Map<String, UsageWindowBucket> windows;
  final List<UsageDailyPoint> daily14;
  final List<UsageDailyPoint> heatmapDays;
  final List<UsageModelRank> models;
  final List<UsageWorkspaceRank> workspaces;
}

class HealthInfo {
  const HealthInfo({
    required this.ok,
    required this.name,
    required this.version,
    required this.requiresAuth,
  });

  final bool ok;
  final String name;
  final String version;
  final bool requiresAuth;
}

class MediaAttachment {
  const MediaAttachment({
    required this.id,
    required this.url,
    required this.filename,
    required this.mimeType,
    this.size = 0,
    this.source = 'local_image',
    this.label = '',
  });

  final String id;
  final String url;
  final String filename;
  final String mimeType;
  final int size;
  final String source;
  final String label;

  String fullUrl(String baseUrl) {
    final lower = url.toLowerCase();
    if (lower.startsWith('http://') || lower.startsWith('https://')) {
      return url;
    }
    final cleanBase = baseUrl.replaceAll(RegExp(r'/+$'), '');
    final cleanPath = url.replaceAll(RegExp(r'^/+'), '');
    return '$cleanBase/$cleanPath';
  }

  String get sourceBadge {
    switch (source) {
      case 'mobile_upload':
        return '手机上传';
      case 'user_upload':
        return '电脑端上传';
      case 'assistant_markdown':
        return 'AI 回复';
      case 'tool_read':
        return 'AI 查看';
      case 'generated':
        return 'AI 生成';
      default:
        return label.trim().isNotEmpty ? label : '图片';
    }
  }
}

class VoiceAdapterInfo {
  const VoiceAdapterInfo({
    required this.id,
    required this.displayName,
    required this.status,
    required this.description,
    required this.supportedModes,
    required this.supportsDuplexAudio,
    required this.supportsStt,
    required this.supportsTts,
    required this.supportsBargeIn,
    required this.supportsComputerControlIntent,
  });

  final String id;
  final String displayName;
  final String status;
  final String description;
  final List<String> supportedModes;
  final bool supportsDuplexAudio;
  final bool supportsStt;
  final bool supportsTts;
  final bool supportsBargeIn;
  final bool supportsComputerControlIntent;
}

class VoiceCapabilities {
  const VoiceCapabilities({
    required this.protocolVersion,
    required this.defaultAdapterId,
    required this.activeSessions,
    required this.providers,
  });

  final String protocolVersion;
  final String defaultAdapterId;
  final int activeSessions;
  final List<VoiceAdapterInfo> providers;
}

class BridgeStatus {
  const BridgeStatus({
    this.version = '0.1.0',
    this.port = 18765,
    this.preferredIp = '',
    this.baseUrl = '',
    this.panelConnected = false,
    this.panelCanSendMessage = false,
    this.allowMobileSend = true,
    this.autoInjectOnPanel = true,
    this.waitUntilDesktopIdle = true,
    this.desktopBusy = false,
    this.hasConversationService = false,
    this.activeConversationId = '',
    this.pendingCount = 0,
    this.queuedCount = 0,
    this.usageMonitorInstalled = false,
    this.voiceCapabilities,
    this.voiceConfig,
  });

  final String version;
  final int port;
  final String preferredIp;
  final String baseUrl;
  final bool panelConnected;
  final bool panelCanSendMessage;
  final bool allowMobileSend;
  final bool autoInjectOnPanel;
  final bool waitUntilDesktopIdle;
  final bool desktopBusy;
  final bool hasConversationService;
  final String activeConversationId;
  final int pendingCount;
  final int queuedCount;
  final bool usageMonitorInstalled;
  final VoiceCapabilities? voiceCapabilities;
  final VoiceConfig? voiceConfig;
}

class ProjectItem {
  const ProjectItem({
    required this.id,
    required this.name,
    required this.workspacePaths,
    required this.count,
    required this.lastUpdateTime,
  });

  final String id;
  final String name;
  final List<String> workspacePaths;
  final int count;
  final String lastUpdateTime;
}

class ConversationItem {
  const ConversationItem({
    required this.id,
    required this.title,
    required this.summary,
    required this.projectId,
    required this.projectName,
    required this.workspacePaths,
    required this.runState,
    required this.createTime,
    required this.updateTime,
    required this.pinned,
    required this.starred,
    required this.hasTranscript,
    required this.isActive,
  });

  final String id;
  final String title;
  final String summary;
  final String projectId;
  final String projectName;
  final List<String> workspacePaths;
  final String runState;
  final String createTime;
  final String updateTime;
  final bool pinned;
  final bool starred;
  final bool hasTranscript;
  final bool isActive;
}

class DirectoryResponse {
  const DirectoryResponse({
    required this.conversations,
    required this.projects,
    required this.activeConversationId,
    required this.hasConversationService,
  });

  final List<ConversationItem> conversations;
  final List<ProjectItem> projects;
  final String activeConversationId;
  final bool hasConversationService;
}

class ToolCallItem {
  const ToolCallItem({required this.name, required this.summary});
  final String name;
  final String summary;
}

class TranscriptMessage {
  const TranscriptMessage({
    required this.id,
    this.stepIndex,
    required this.role,
    required this.kind,
    required this.text,
    required this.thinking,
    required this.toolCalls,
    this.attachments = const [],
    required this.model,
    required this.createdAt,
    required this.status,
  });

  final String id;
  final int? stepIndex;
  final String role;
  final String kind;
  final String text;
  final String thinking;
  final List<ToolCallItem> toolCalls;
  final List<MediaAttachment> attachments;
  final String model;
  final String createdAt;
  final String status;
}

class TranscriptResponse {
  const TranscriptResponse({
    required this.conversationId,
    required this.exists,
    required this.runState,
    required this.projectName,
    required this.workspacePaths,
    required this.messages,
    required this.totalParsed,
    required this.hasMore,
  });

  final String conversationId;
  final bool exists;
  final String runState;
  final String projectName;
  final List<String> workspacePaths;
  final List<TranscriptMessage> messages;
  final int totalParsed;
  final bool hasMore;
}

class DeliveryItem {
  const DeliveryItem({
    required this.id,
    required this.text,
    this.displayText = '',
    required this.target,
    this.continuationMode = 'direct',
    this.continuedFromId = '',
    required this.conversationId,
    required this.status,
    this.waitReason = '',
    this.queuePosition = 0,
    required this.error,
    required this.createdAt,
    required this.deliveredAt,
    required this.createdConversationId,
    this.attachments = const [],
  });

  final String id;
  final String text;
  final String displayText;
  final String target;
  final String continuationMode;
  final String continuedFromId;
  final String conversationId;
  final String status;
  final String waitReason;
  final int queuePosition;
  final String error;
  final String createdAt;
  final String deliveredAt;
  final String createdConversationId;
  final List<MediaAttachment> attachments;
}

// ==================== Helpers & Protocol Parsers ====================

Map<String, dynamic>? _asMap(dynamic v) => v is Map ? Map<String, dynamic>.from(v) : null;
List<dynamic> _asList(dynamic v) => v is List ? v : const [];
String _str(dynamic v, [String fallback = '']) => v == null ? fallback : v.toString();
bool _bool(dynamic v, [bool fallback = false]) => v is bool ? v : fallback;

int _int(dynamic v, [int fallback = 0]) {
  if (v is int) return v;
  if (v is num) return v.toInt();
  if (v is String) return int.tryParse(v) ?? fallback;
  return fallback;
}

int? _nullableInt(dynamic v) {
  if (v == null) return null;
  if (v is int) return v;
  if (v is num) return v.toInt();
  if (v is String) return int.tryParse(v);
  return null;
}

double _double(dynamic v, [double fallback = 0.0]) {
  if (v is double) return v.isNaN ? fallback : v;
  if (v is num) return v.toDouble();
  if (v is String) return double.tryParse(v) ?? fallback;
  return fallback;
}

double? _nullableDouble(dynamic v) {
  if (v == null) return null;
  if (v is double) return v.isNaN ? null : v;
  if (v is num) return v.toDouble();
  if (v is String) return double.tryParse(v);
  return null;
}

List<String> _strList(dynamic v) => _asList(v).map((e) => e.toString()).where((s) => s.isNotEmpty).toList();

class ProtocolParsers {
  static HealthInfo parseHealth(Map<String, dynamic> j) => HealthInfo(
        ok: _bool(j['ok']),
        name: _str(j['name'], 'AgyPocket'),
        version: _str(j['version'], '0.1.0'),
        requiresAuth: _bool(j['requiresAuth'], true),
      );

  static MediaAttachment? parseMediaAttachment(Map<String, dynamic>? j) {
    if (j == null) return null;
    final id = _str(j['id']);
    final url = _str(j['url']);
    if (id.isEmpty || url.isEmpty) return null;
    return MediaAttachment(
      id: id,
      url: url,
      filename: _str(j['filename'], '$id.jpg'),
      mimeType: _str(j['mimeType'], 'image/jpeg'),
      size: _int(j['size']),
      source: _str(j['source'], 'local_image'),
      label: _str(j['label']),
    );
  }

  static List<MediaAttachment> parseAttachmentList(dynamic arr) {
    return _asList(arr)
        .map((e) => parseMediaAttachment(_asMap(e)))
        .whereType<MediaAttachment>()
        .toList();
  }

  static VoiceCapabilities? parseVoiceCapabilities(Map<String, dynamic>? j) {
    if (j == null) return null;
    final providers = _asList(j['providers'])
        .map(_asMap)
        .whereType<Map<String, dynamic>>()
        .map((p) => VoiceAdapterInfo(
              id: _str(p['id']),
              displayName: _str(p['displayName'], _str(p['id'])),
              status: _str(p['status'], 'reserved'),
              description: _str(p['description']),
              supportedModes: _strList(p['supportedModes']),
              supportsDuplexAudio: _bool(p['supportsDuplexAudio']),
              supportsStt: _bool(p['supportsStt']),
              supportsTts: _bool(p['supportsTts']),
              supportsBargeIn: _bool(p['supportsBargeIn']),
              supportsComputerControlIntent: _bool(p['supportsComputerControlIntent']),
            ))
        .toList();
    return VoiceCapabilities(
      protocolVersion: _str(j['protocolVersion'], 'agypocket.voice.v1'),
      defaultAdapterId: _str(j['defaultAdapterId'], 'ime-dictation'),
      activeSessions: _int(j['activeSessions']),
      providers: providers,
    );
  }

  static VoiceConfig? parseVoiceConfig(Map<String, dynamic>? j) {
    if (j == null) return null;
    final provider = _str(j['provider'], 'ime_dictation');
    final endpoint = _str(j['endpoint']);
    final hasApiKey = _bool(j['hasApiKey']);
    final computerControlEnabled = _bool(j['computerControlEnabled']);
    final computedCallReady = computerControlEnabled ||
        (provider != 'ime_dictation' && endpoint.trim().isNotEmpty && (hasApiKey || provider == 'custom'));
    return VoiceConfig(
      provider: provider,
      mode: _str(j['mode'], 'ime_dictation'),
      endpoint: endpoint,
      model: _str(j['model']),
      hasApiKey: hasApiKey,
      apiKeyMasked: _str(j['apiKeyMasked']),
      autoTts: _bool(j['autoTts']),
      bargeInEnabled: _bool(j['bargeInEnabled'], true),
      computerControlEnabled: computerControlEnabled,
      callReady: _bool(j['callReady'], computedCallReady),
      sampleRate: _int(j['sampleRate'], 16000),
      storageLocation: _str(j['storageLocation'], 'desktop_plugin'),
      updatedAt: _str(j['updatedAt']),
    );
  }

  static BridgeStatus parseBridgeStatus(Map<String, dynamic> j) => BridgeStatus(
        version: _str(j['version'], '0.1.0'),
        port: _int(j['port'], 18765),
        preferredIp: _str(j['preferredIp']),
        baseUrl: _str(j['baseUrl']),
        panelConnected: _bool(j['panelConnected']),
        panelCanSendMessage: _bool(j['panelCanSendMessage']),
        allowMobileSend: _bool(j['allowMobileSend'], true),
        autoInjectOnPanel: _bool(j['autoInjectOnPanel'], true),
        waitUntilDesktopIdle: _bool(j['waitUntilDesktopIdle'], true),
        desktopBusy: _bool(j['desktopBusy']),
        hasConversationService: _bool(j['hasConversationService']),
        activeConversationId: _str(j['activeConversationId']),
        pendingCount: _int(j['pendingCount']),
        queuedCount: _int(j['queuedCount']),
        usageMonitorInstalled: _bool(j['usageMonitorInstalled']),
        voiceCapabilities: parseVoiceCapabilities(_asMap(j['voiceCapabilities'])),
        voiceConfig: parseVoiceConfig(_asMap(j['voiceConfig'])),
      );

  static UsageQuotas? _parseQuotas(Map<String, dynamic>? j) {
    if (j == null) return null;
    final pools = _asList(j['pools'])
        .map(_asMap)
        .whereType<Map<String, dynamic>>()
        .map((o) => UsageQuotaPool(
              poolKey: _str(o['poolKey'], 'Pool'),
              poolName: _str(o['poolName'], _str(o['poolKey'], 'Pool')),
              family: _str(o['family'], _str(o['poolKey'], 'Pool')),
              remaining5hPct: _nullableInt(o['remaining5hPct']),
              remainingWeeklyPct: _nullableInt(o['remainingWeeklyPct']),
              reset5hMs: _nullableInt(o['reset5hMs']),
              resetWeeklyMs: _nullableInt(o['resetWeeklyMs']),
              cycle5hTokens: _int(o['cycle5hTokens']),
              cycle5hCostUsd: _double(o['cycle5hCostUsd']),
              cycleWeeklyTokens: _int(o['cycleWeeklyTokens']),
              cycleWeeklyCostUsd: _double(o['cycleWeeklyCostUsd']),
            ))
        .toList();
    return UsageQuotas(
      updatedAtMs: _int(j['updatedAtMs']),
      ageMs: _int(j['ageMs']),
      isStale: _bool(j['isStale']),
      pools: pools,
    );
  }

  static UsageHealthSummary _parseHealthSummary(Map<String, dynamic>? j) {
    if (j == null) return const UsageHealthSummary();
    return UsageHealthSummary(
      tone: _str(j['tone'], 'ok'),
      statusText: _str(j['statusText'], '状态健康'),
      tightestPoolName: _str(j['tightestPoolName'], '配额池'),
      tightestPoolPct: _nullableInt(j['tightestPoolPct']),
      contextUsedPct: _nullableDouble(j['contextUsedPct']),
      latestTps: _nullableDouble(j['latestTps']),
      latestTtftSec: _nullableDouble(j['latestTtftSec']),
      runningCount: _int(j['runningCount']),
    );
  }

  static UsageLiveSnapshot? parseUsageLiveSnapshot(Map<String, dynamic>? j) {
    if (j == null) return null;
    final ac = _asMap(j['activeConversation']);
    return UsageLiveSnapshot(
      installed: _bool(j['installed']),
      updatedAtMs: _int(j['updatedAtMs']),
      runningCount: _int(j['runningCount']),
      runningSubCount: _int(j['runningSubCount']),
      hasWaiting: _bool(j['hasWaiting']),
      quotas: _parseQuotas(_asMap(j['quotas'])),
      activeConversation: ac == null
          ? null
          : UsageActiveConversation(
              cascadeId: _str(ac['cascadeId']),
              isRunning: _bool(ac['isRunning']),
              stepCount: _int(ac['stepCount']),
              usedPct: _nullableDouble(ac['usedPct']),
              latestTps: _nullableDouble(ac['latestTps']),
              avgTps: _nullableDouble(ac['avgTps']),
              latestTtftSec: _nullableDouble(ac['latestTtftSec']),
            ),
      health: _parseHealthSummary(_asMap(j['health'])),
    );
  }

  static UsageWindowBucket? _parseBucket(Map<String, dynamic>? j) {
    if (j == null) return null;
    return UsageWindowBucket(
      calls: _int(j['calls']),
      sessions: _int(j['sessions']),
      inputTokens: _int(j['inputTokens']),
      cacheReadTokens: _int(j['cacheReadTokens']),
      outputTokens: _int(j['outputTokens']),
      thinkingTokens: _int(j['thinkingTokens']),
      responseTokens: _int(j['responseTokens']),
      totalTokens: _int(j['totalTokens']),
      cacheHitPct: _nullableDouble(j['cacheHitPct']),
      costUsd: _double(j['costUsd']),
      savedCostUsd: _double(j['savedCostUsd']),
    );
  }

  static List<UsageDailyPoint> _parseDailyPoints(dynamic arr) {
    return _asList(arr)
        .map(_asMap)
        .whereType<Map<String, dynamic>>()
        .map((o) => UsageDailyPoint(
              date: _str(o['date']),
              calls: _int(o['calls']),
              totalTokens: _int(o['totalTokens']),
              costUsd: _double(o['costUsd']),
              level: _int(o['level']),
            ))
        .toList();
  }

  static UsageOverviewResponse parseUsageOverview(Map<String, dynamic> j) {
    final s = _asMap(j['session']);
    UsageSessionStats? session;
    if (s != null) {
      final rawSteps = _asList(s['recentSteps']);
      final steps = <UsageRecentStep>[];
      for (var i = 0; i < rawSteps.length; i++) {
        final st = _asMap(rawSteps[i]);
        if (st == null) continue;
        final anom = st['anomalyKind']?.toString().trim();
        steps.add(UsageRecentStep(
          index: _int(st['index'], i + 1),
          model: _str(st['model']),
          inputTokens: _int(st['inputTokens']),
          cacheReadTokens: _int(st['cacheReadTokens']),
          outputTokens: _int(st['outputTokens']),
          thinkingTokens: _int(st['thinkingTokens']),
          tps: _nullableDouble(st['tps']),
          ttftSec: _nullableDouble(st['ttftSec']),
          cacheHitPct: _nullableDouble(st['cacheHitPct']),
          costUsd: _nullableDouble(st['costUsd']),
          isSubagent: _bool(st['isSubagent']),
          isCompaction: _bool(st['isCompaction']),
          createdAtMs: _int(st['createdAtMs']),
          anomalyKind: (anom != null && anom.isNotEmpty) ? anom : null,
        ));
      }
      session = UsageSessionStats(
        cascadeId: _str(s['cascadeId']),
        title: _str(s['title']),
        workspaceName: _str(s['workspaceName']),
        model: _str(s['model'], '--'),
        stepCount: _int(s['stepCount']),
        subagentCount: _int(s['subagentCount']),
        totalTokens: _int(s['totalTokens']),
        cacheHitPct: _nullableDouble(s['cacheHitPct']),
        latestTps: _nullableDouble(s['latestTps']),
        avgTps: _nullableDouble(s['avgTps']),
        latestTtftSec: _nullableDouble(s['latestTtftSec']),
        avgTtftSec: _nullableDouble(s['avgTtftSec']),
        costUsd: _double(s['costUsd']),
        savedCostUsd: _double(s['savedCostUsd']),
        usedPct: _nullableDouble(s['usedPct']),
        contextTokens: _nullableInt(s['contextTokens']),
        limitTokens: _nullableInt(s['limitTokens']),
        recentSteps: steps,
      );
    }

    final composition = _asList(j['contextComposition'])
        .map(_asMap)
        .whereType<Map<String, dynamic>>()
        .map((o) => UsageContextSegment(
              key: _str(o['key']),
              label: _str(o['label']),
              tokens: _int(o['tokens']),
              pct: _double(o['pct']),
            ))
        .toList();

    final winMap = <String, UsageWindowBucket>{};
    final winObj = _asMap(j['windows']);
    if (winObj != null) {
      for (final k in ['today', '7d', '30d', 'all', 'selected']) {
        final b = _parseBucket(_asMap(winObj[k]));
        if (b != null) winMap[k] = b;
      }
    }

    final models = _asList(j['models'])
        .map(_asMap)
        .whereType<Map<String, dynamic>>()
        .map((m) => UsageModelRank(
              label: _str(m['label'], _str(m['shortName'], 'Unknown')),
              shortName: _str(m['shortName']),
              calls: _int(m['calls']),
              totalTokens: _int(m['totalTokens']),
              costUsd: _double(m['costUsd']),
              tokenSharePct: _double(m['tokenSharePct']),
              cacheHitPct: _nullableDouble(m['cacheHitPct']),
              avgTps: _nullableDouble(m['avgTps']),
            ))
        .toList();

    final workspaces = _asList(j['workspaces'])
        .map(_asMap)
        .whereType<Map<String, dynamic>>()
        .map((w) => UsageWorkspaceRank(
              workspaceName: _str(w['workspaceName'], '未命名工作区'),
              workspacePath: _str(w['workspacePath']),
              calls: _int(w['calls']),
              sessions: _int(w['sessions']),
              totalTokens: _int(w['totalTokens']),
              costUsd: _double(w['costUsd']),
            ))
        .toList();

    return UsageOverviewResponse(
      installed: _bool(j['installed']),
      source: _str(j['source'], 'fallback'),
      reason: _str(j['reason']),
      range: _str(j['range'], '7d'),
      hasData: _bool(j['hasData']),
      updatedAtMs: _int(j['updatedAtMs']),
      runningCount: _int(j['runningCount']),
      runningSubCount: _int(j['runningSubCount']),
      health: _parseHealthSummary(_asMap(j['health'])),
      quotas: _parseQuotas(_asMap(j['quotas'])),
      session: session,
      contextComposition: composition,
      windows: winMap,
      daily14: _parseDailyPoints(j['daily14']),
      heatmapDays: _parseDailyPoints(j['heatmapDays']),
      models: models,
      workspaces: workspaces,
    );
  }

  static DirectoryResponse parseDirectory(Map<String, dynamic> j) {
    final conversations = _asList(j['conversations'])
        .map(_asMap)
        .whereType<Map<String, dynamic>>()
        .map((c) => ConversationItem(
              id: _str(c['id']),
              title: _str(c['title']),
              summary: _str(c['summary']),
              projectId: _str(c['projectId'], 'outside-of-project'),
              projectName: _str(c['projectName'], '未归属项目'),
              workspacePaths: _strList(c['workspacePaths']),
              runState: _str(c['runState'], 'RUN_STATE_IDLE'),
              createTime: _str(c['createTime']),
              updateTime: _str(c['updateTime']),
              pinned: _bool(c['pinned']),
              starred: _bool(c['starred']),
              hasTranscript: _bool(c['hasTranscript'], true),
              isActive: _bool(c['isActive']),
            ))
        .toList();

    final projects = _asList(j['projects'])
        .map(_asMap)
        .whereType<Map<String, dynamic>>()
        .map((p) => ProjectItem(
              id: _str(p['id']),
              name: _str(p['name'], '本地项目'),
              workspacePaths: _strList(p['workspacePaths']),
              count: _int(p['count']),
              lastUpdateTime: _str(p['lastUpdateTime']),
            ))
        .toList();

    return DirectoryResponse(
      conversations: conversations,
      projects: projects,
      activeConversationId: _str(j['activeConversationId']),
      hasConversationService: _bool(j['hasConversationService']),
    );
  }

  static TranscriptMessage parseTranscriptMessage(Map<String, dynamic> m) {
    final tools = _asList(m['toolCalls'])
        .map(_asMap)
        .whereType<Map<String, dynamic>>()
        .where((t) => _str(t['name']).isNotEmpty)
        .map((t) => ToolCallItem(name: _str(t['name']), summary: _str(t['summary'])))
        .toList();
    final stepIndex = _nullableInt(m['stepIndex']);
    return TranscriptMessage(
      id: _str(m['id'], 'step-${stepIndex ?? DateTime.now().microsecondsSinceEpoch}'),
      stepIndex: stepIndex,
      role: _str(m['role'], 'assistant'),
      kind: _str(m['kind'], 'message'),
      text: _str(m['text']),
      thinking: _str(m['thinking']),
      toolCalls: tools,
      attachments: parseAttachmentList(m['attachments']),
      model: _str(m['model']),
      createdAt: _str(m['createdAt']),
      status: _str(m['status'], 'DONE'),
    );
  }

  static List<TranscriptMessage> parseTranscriptList(dynamic arr) {
    return _asList(arr)
        .map(_asMap)
        .whereType<Map<String, dynamic>>()
        .map(parseTranscriptMessage)
        .toList();
  }

  static TranscriptResponse parseTranscriptResponse(Map<String, dynamic> j) => TranscriptResponse(
        conversationId: _str(j['conversationId']),
        exists: _bool(j['exists']),
        runState: _str(j['runState'], 'RUN_STATE_IDLE'),
        projectName: _str(j['projectName']),
        workspacePaths: _strList(j['workspacePaths']),
        messages: parseTranscriptList(j['messages']),
        totalParsed: _int(j['totalParsed']),
        hasMore: _bool(j['hasMore']),
      );

  static DeliveryItem? parseDeliveryItem(Map<String, dynamic>? j) {
    if (j == null) return null;
    final id = _str(j['id']);
    if (id.isEmpty) return null;
    return DeliveryItem(
      id: id,
      text: _str(j['text']),
      displayText: _str(j['displayText']),
      target: _str(j['target'], 'current'),
      continuationMode: _str(j['continuationMode'], 'direct'),
      continuedFromId: _str(j['continuedFromId']),
      conversationId: _str(j['conversationId']),
      status: _str(j['status'], 'queued'),
      waitReason: _str(j['waitReason']),
      queuePosition: _int(j['queuePosition']),
      error: _str(j['error']),
      createdAt: _str(j['createdAt']),
      deliveredAt: _str(j['deliveredAt']),
      createdConversationId: _str(j['createdConversationId']),
      attachments: parseAttachmentList(j['attachments']),
    );
  }
}
