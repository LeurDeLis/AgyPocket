import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

import 'core/models/models.dart';
import 'state/agy_pocket_controller.dart';
import 'theme/app_theme.dart';
import 'ui/components/image_attachments.dart';
import 'ui/screens/chat_screen.dart';
import 'ui/screens/home_screen.dart';
import 'ui/screens/pairing_screen.dart';
import 'ui/screens/project_detail_screen.dart';
import 'ui/screens/settings_screen.dart';
import 'ui/screens/usage_monitor_screen.dart';
import 'ui/screens/voice_call_sheet.dart';

void main() {
  WidgetsFlutterBinding.ensureInitialized();
  SystemChrome.setEnabledSystemUIMode(SystemUiMode.edgeToEdge);
  runApp(const AgyPocketApp());
}

class AgyPocketApp extends StatefulWidget {
  const AgyPocketApp({super.key});

  @override
  State<AgyPocketApp> createState() => _AgyPocketAppState();
}

class _AgyPocketAppState extends State<AgyPocketApp> {
  late final AgyPocketController _controller;
  final GlobalKey<ScaffoldMessengerState> _messengerKey = GlobalKey<ScaffoldMessengerState>();
  String? _lastShownToast;

  @override
  void initState() {
    super.initState();
    _controller = AgyPocketController();
    _controller.addListener(_onStateChanged);
  }

  void _onStateChanged() {
    final msg = _controller.state.toastMessage;
    if (msg != null && msg.isNotEmpty && msg != _lastShownToast) {
      _lastShownToast = msg;
      WidgetsBinding.instance.addPostFrameCallback((_) {
        _messengerKey.currentState
          ?..hideCurrentSnackBar()
          ..showSnackBar(
            SnackBar(
              content: Text(msg),
              behavior: SnackBarBehavior.floating,
              margin: EdgeInsets.fromLTRB(
                16,
                0,
                16,
                _controller.state.destination == AppDestination.home ? 92 : 16,
              ),
              shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(12)),
            ),
          );
        _controller.clearToastMessage();
        _lastShownToast = null;
      });
    }
  }

  @override
  void dispose() {
    _controller.removeListener(_onStateChanged);
    _controller.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return ListenableBuilder(
      listenable: Listenable.merge([_controller, _controller.voiceClient]),
      builder: (context, _) {
        final state = _controller.state;
        final themeMode = switch (state.preferences.themeMode) {
          ThemeModePref.light => ThemeMode.light,
          ThemeModePref.dark => ThemeMode.dark,
          ThemeModePref.system => ThemeMode.system,
        };

        return MaterialApp(
          title: 'AgyPocket',
          debugShowCheckedModeBanner: false,
          scaffoldMessengerKey: _messengerKey,
          theme: AgyPocketTheme.build(dark: false),
          darkTheme: AgyPocketTheme.build(dark: true),
          themeMode: themeMode,
          home: _TabletPhonePreviewShell(
            enabled: state.preferences.tabletPhoneFramePreview,
            onExitPreview: () => _controller.setTabletPhoneFramePreview(false),
            child: _AgyPocketRoot(controller: _controller),
          ),
        );
      },
    );
  }
}

/// Optional centered 390x844 phone frame preview for validating mobile layout on a HarmonyOS tablet.
class _TabletPhonePreviewShell extends StatelessWidget {
  const _TabletPhonePreviewShell({
    required this.enabled,
    required this.onExitPreview,
    required this.child,
  });

  final bool enabled;
  final VoidCallback onExitPreview;
  final Widget child;

  @override
  Widget build(BuildContext context) {
    final screen = MediaQuery.of(context).size;
    if (!enabled || screen.width <= 520) return child;

    final c = AgyPocketColors.of(context);
    final frameWidth = 390.0;
    final frameHeight = (screen.height - 56).clamp(640.0, 844.0);

    return Container(
      color: c.isDark ? const Color(0xFF07090D) : const Color(0xFFE5E7EB),
      child: SafeArea(
        child: Column(
          children: [
            Padding(
              padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 6),
              child: Row(
                mainAxisAlignment: MainAxisAlignment.center,
                children: [
                  Icon(Icons.smartphone_rounded, size: 15, color: c.accent),
                  const SizedBox(width: 6),
                  Text(
                    '平板手机窗口模拟模式 (390×${frameHeight.round()})',
                    style: TextStyle(color: c.textSecondary, fontSize: 12, fontWeight: FontWeight.w500),
                  ),
                  const SizedBox(width: 12),
                  GestureDetector(
                    onTap: onExitPreview,
                    child: Container(
                      padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 3),
                      decoration: BoxDecoration(
                        color: c.surface,
                        borderRadius: BorderRadius.circular(999),
                        border: Border.all(color: c.borderStrong),
                      ),
                      child: Text('恢复全屏', style: TextStyle(color: c.textPrimary, fontSize: 11.5)),
                    ),
                  ),
                ],
              ),
            ),
            Expanded(
              child: Center(
                child: Container(
                  width: frameWidth,
                  height: frameHeight,
                  decoration: BoxDecoration(
                    borderRadius: BorderRadius.circular(28),
                    border: Border.all(color: c.borderStrong, width: 2),
                    boxShadow: [
                      BoxShadow(
                        color: Colors.black.withValues(alpha: 0.22),
                        blurRadius: 24,
                        offset: const Offset(0, 8),
                      ),
                    ],
                  ),
                  clipBehavior: Clip.antiAlias,
                  child: MediaQuery(
                    data: MediaQuery.of(context).copyWith(
                      size: Size(frameWidth, frameHeight),
                      padding: const EdgeInsets.only(top: 12, bottom: 12),
                    ),
                    child: child,
                  ),
                ),
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class _AgyPocketRoot extends StatelessWidget {
  const _AgyPocketRoot({required this.controller});
  final AgyPocketController controller;

  @override
  Widget build(BuildContext context) {
    final state = controller.state;
    final voiceState = controller.voiceClient.state;
    final isDark = Theme.of(context).brightness == Brightness.dark;

    SystemChrome.setSystemUIOverlayStyle(
      isDark ? SystemUiOverlayStyle.light : SystemUiOverlayStyle.dark,
    );

    Widget page;
    switch (state.destination) {
      case AppDestination.pairing:
        page = PairingScreen(
          isDarkTheme: isDark,
          serverInput: state.serverInput,
          pinInput: state.pinInput,
          errorMessage: state.pairingError,
          isPairing: state.isPairing,
          onToggleTheme: controller.toggleTheme,
          onServerInputChange: controller.onServerInputChanged,
          onPinInputChange: controller.onPinInputChanged,
          onScanQrClick: controller.scanQrAndConnect,
          onSubmitClick: controller.submitPairing,
        );
        break;
      case AppDestination.home:
        page = _MainTabsShell(controller: controller);
        break;
      case AppDestination.projectDetail:
        page = ProjectDetailScreen(
          state: state,
          onBack: controller.navigateBackToHome,
          onRefresh: controller.refreshDirectory,
          onSearchQueryChange: controller.onProjectConvSearchQueryChanged,
          onOpenConversation: (cid) => controller.openConversation(
            cid,
            newMode: false,
            projectId: state.activeProjectId,
            fromProjectDetail: true,
          ),
          onNewChatClick: () => controller.openConversation(
            '',
            newMode: true,
            projectId: state.activeProjectId,
            fromProjectDetail: true,
          ),
        );
        break;
      case AppDestination.chat:
        page = ChatScreen(
          state: state,
          imageFetcher: controller.fetchAuthorizedImage,
          onBack: controller.navigateBackFromChat,
          onRefresh: controller.refreshCurrentConversation,
          onRefreshTelemetry: controller.refreshCurrentChatTelemetry,
          onOpenVoiceSheet: controller.openVoiceSheet,
          onTargetModeChange: controller.setTargetMode,
          onComposerTextChange: controller.onComposerTextChanged,
          onPickGallery: controller.pickImagesFromGallery,
          onTakePhoto: controller.capturePhotoFromCamera,
          onRemoveImage: controller.removePendingImage,
          onImageClick: controller.openImageViewer,
          onSendClick: () => controller.sendCurrentMessage(viaVoiceGateway: false),
        );
        break;
    }

    return Stack(
      children: [
        AnimatedSwitcher(
          duration: const Duration(milliseconds: 210),
          child: KeyedSubtree(key: ValueKey(state.destination), child: page),
        ),
        if (state.showVoiceSheet)
          VoiceCallSheet(
            voiceState: voiceState,
            desktopHost: state.displayServerHost,
            onDismiss: controller.closeVoiceSheet,
            onStartCall: controller.startPhoneVoiceCall,
            onEndCall: controller.endPhoneVoiceCall,
            onToggleMute: controller.voiceClient.toggleMute,
            onToggleSpeaker: controller.voiceClient.toggleSpeaker,
            onBargeIn: controller.voiceClient.triggerBargeIn,
            onTestPipeline: controller.runVoicePipelineDiagnostic,
            onSendViaVoiceRoute: controller.sendViaVoiceRouteFromSheet,
          ),
        if (state.imageViewer != null)
          ImageViewerOverlay(
            images: state.imageViewer!.images,
            initialIndex: state.imageViewer!.initialIndex,
            baseUrl: state.baseUrl,
            fetcher: controller.fetchAuthorizedImage,
            isSaving: state.isSavingImage,
            onSaveClick: controller.saveAttachmentToGallery,
            onDismiss: controller.closeImageViewer,
          ),
        if (state.activeTaskBanner != null)
          Positioned(
            top: MediaQuery.of(context).padding.top + 8,
            left: 12,
            right: 12,
            child: _TaskCompletedBannerPopup(
              banner: state.activeTaskBanner!,
              onOpen: () => controller.openConversationFromNotification(state.activeTaskBanner!.conversationId),
              onDismiss: controller.dismissTaskBanner,
            ),
          ),
      ],
    );
  }
}

class _MainTabsShell extends StatelessWidget {
  const _MainTabsShell({required this.controller});
  final AgyPocketController controller;

  @override
  Widget build(BuildContext context) {
    final state = controller.state;
    final c = AgyPocketColors.of(context);

    Widget tabBody;
    switch (state.activeTab) {
      case MainTab.messages:
        tabBody = HomeScreen(
          state: state,
          onRefresh: controller.refreshDirectory,
          onOpenLiveConversation: (cid) =>
              controller.openConversation(cid, newMode: false, fromProjectDetail: false),
          onOpenProject: controller.openProject,
          onSearchQueryChange: controller.onProjectSearchQueryChanged,
        );
        break;
      case MainTab.monitor:
        tabBody = UsageMonitorScreen(
          state: state,
          onRefresh: () => controller.refreshUsageOverview(force: true),
          onSelectRange: controller.setUsageRange,
          onToggleModule: controller.toggleMonitorModule,
          onOpenWorkspaceProject: controller.openProjectFromUsageRank,
        );
        break;
      case MainTab.settings:
        tabBody = SettingsScreen(
          state: state,
          onSetThemeMode: controller.setThemeMode,
          onSetChatFontSize: controller.setChatFontSize,
          onSetCollapseThinking: controller.setCollapseThinking,
          onSetCollapseTools: controller.setCollapseTools,
          onSetDefaultTargetMode: controller.setDefaultTargetMode,
          onSetHapticFeedback: controller.setHapticFeedback,
          onSetKeepScreenAwake: controller.setKeepScreenAwakeInChat,
          onSetChatNotchEnabled: controller.setChatNotchEnabled,
          onSetChatNotchAlwaysVisible: controller.setChatNotchAlwaysVisible,
          onSetChatNotchAutoHide: controller.setChatNotchAutoHide,
          onSetChatNotchIdleSec: controller.setChatNotchIdleSec,
          onSetChatNotchSide: controller.setChatNotchSide,
          onSetChatNotchVertical: controller.setChatNotchVertical,
          onSetTaskCompleteNotify: controller.setTaskCompleteNotify,
          onSetEnterToSend: controller.setEnterToSend,
          onSetAutoReconnect: controller.setAutoReconnect,
          onSetUsageRefreshSec: controller.setUsageAutoRefreshSec,
          onSetVoiceBargeIn: (v) => controller.updateMobileVoiceSwitches(bargeInEnabled: v),
          onSetVoiceAutoTts: (v) => controller.updateMobileVoiceSwitches(autoTts: v),
          onSetTabletPhoneFramePreview: controller.setTabletPhoneFramePreview,
          onOpenVoiceCallSheet: controller.openVoiceSheet,
          onRescanQrClick: controller.scanQrAndConnect,
          onDisconnectClick: controller.disconnectPairing,
          onClearImageCache: controller.clearImageCache,
        );
        break;
    }

    return Scaffold(
      backgroundColor: c.bg,
      body: Stack(
        children: [
          AnimatedSwitcher(
            duration: const Duration(milliseconds: 160),
            child: KeyedSubtree(key: ValueKey(state.activeTab), child: tabBody),
          ),
          // Floating Pill Bottom Navigation Bar
          Positioned(
            left: 24,
            right: 24,
            bottom: MediaQuery.of(context).padding.bottom + 14,
            child: Center(
              child: ConstrainedBox(
                constraints: const BoxConstraints(maxWidth: 420),
                child: Material(
                  color: c.surface.withValues(alpha: c.isDark ? 0.94 : 0.96),
                  elevation: c.isDark ? 6 : 10,
                  shape: RoundedRectangleBorder(
                    borderRadius: BorderRadius.circular(999),
                    side: BorderSide(color: c.borderStrong, width: 0.9),
                  ),
                  child: Padding(
                    padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 7),
                    child: Row(
                      children: [
                        _pillTab(
                          c,
                          label: '消息',
                          icon: state.activeTab == MainTab.messages
                              ? Icons.chat_bubble_rounded
                              : Icons.chat_bubble_outline_rounded,
                          selected: state.activeTab == MainTab.messages,
                          showDot: state.hasRunningConversation,
                          onTap: () => controller.selectTab(MainTab.messages),
                        ),
                        _pillTab(
                          c,
                          label: '监控',
                          icon: Icons.insights_rounded,
                          selected: state.activeTab == MainTab.monitor,
                          showDot: false,
                          onTap: () => controller.selectTab(MainTab.monitor),
                        ),
                        _pillTab(
                          c,
                          label: '设置',
                          icon: state.activeTab == MainTab.settings
                              ? Icons.settings_rounded
                              : Icons.settings_outlined,
                          selected: state.activeTab == MainTab.settings,
                          showDot: false,
                          onTap: () => controller.selectTab(MainTab.settings),
                        ),
                      ],
                    ),
                  ),
                ),
              ),
            ),
          ),
        ],
      ),
    );
  }

  Widget _pillTab(
    AgyPocketColors c, {
    required String label,
    required IconData icon,
    required bool selected,
    required bool showDot,
    required VoidCallback onTap,
  }) =>
      Expanded(
        child: GestureDetector(
          behavior: HitTestBehavior.opaque,
          onTap: onTap,
          child: Container(
            padding: const EdgeInsets.symmetric(vertical: 10),
            decoration: BoxDecoration(
              color: selected ? c.accentSoft : Colors.transparent,
              borderRadius: BorderRadius.circular(999),
            ),
            child: Row(
              mainAxisAlignment: MainAxisAlignment.center,
              children: [
                Stack(
                  clipBehavior: Clip.none,
                  children: [
                    Icon(icon, color: selected ? c.accent : c.textMuted, size: 19),
                    if (showDot)
                      Positioned(
                        top: -1,
                        right: -2,
                        child: Container(
                          width: 7,
                          height: 7,
                          decoration: BoxDecoration(color: c.statusOk, shape: BoxShape.circle),
                        ),
                      ),
                  ],
                ),
                const SizedBox(width: 6),
                Text(
                  label,
                  style: TextStyle(
                    color: selected ? c.accent : c.textMuted,
                    fontSize: 13,
                    fontWeight: selected ? FontWeight.w600 : FontWeight.w500,
                  ),
                ),
              ],
            ),
          ),
        ),
      );
}

class _TaskCompletedBannerPopup extends StatelessWidget {
  const _TaskCompletedBannerPopup({
    required this.banner,
    required this.onOpen,
    required this.onDismiss,
  });

  final TaskCompletedBanner banner;
  final VoidCallback onOpen;
  final VoidCallback onDismiss;

  @override
  Widget build(BuildContext context) {
    final heading =
        '${banner.projectName.isNotEmpty ? "[${banner.projectName}] " : ""}${banner.title.isNotEmpty ? banner.title : "电脑端任务"} · 已完成';

    return Material(
      color: const Color(0xFF0C1018),
      elevation: 14,
      shape: RoundedRectangleBorder(
        borderRadius: BorderRadius.circular(18),
        side: const BorderSide(color: Color(0x5534D399)),
      ),
      clipBehavior: Clip.antiAlias,
      child: InkWell(
        onTap: onOpen,
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: 13, vertical: 11),
          child: Row(
            children: [
              Container(
                width: 32,
                height: 32,
                decoration: const BoxDecoration(color: Color(0x2834D399), shape: BoxShape.circle),
                alignment: Alignment.center,
                child: const Icon(Icons.check_circle_outline_rounded, color: Color(0xFF34D399), size: 18),
              ),
              const SizedBox(width: 10),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      heading,
                      style: const TextStyle(color: Color(0xFFF8FAFC), fontSize: 13, fontWeight: FontWeight.w600),
                      maxLines: 1,
                      overflow: TextOverflow.ellipsis,
                    ),
                    const SizedBox(height: 2),
                    Text(
                      banner.preview.isNotEmpty ? banner.preview : '点击查看最新回复',
                      style: const TextStyle(color: Color(0xFF94A3B8), fontSize: 11.5),
                      maxLines: 2,
                      overflow: TextOverflow.ellipsis,
                    ),
                  ],
                ),
              ),
              const SizedBox(width: 8),
              GestureDetector(
                onTap: onOpen,
                child: Container(
                  padding: const EdgeInsets.symmetric(horizontal: 11, vertical: 5),
                  decoration: BoxDecoration(color: const Color(0xFF0D9488), borderRadius: BorderRadius.circular(999)),
                  child: const Text('查看', style: TextStyle(color: Colors.white, fontSize: 12, fontWeight: FontWeight.w600)),
                ),
              ),
              const SizedBox(width: 4),
              GestureDetector(
                onTap: onDismiss,
                child: const Padding(
                  padding: EdgeInsets.all(4),
                  child: Icon(Icons.close_rounded, color: Color(0xFF94A3B8), size: 15),
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}
