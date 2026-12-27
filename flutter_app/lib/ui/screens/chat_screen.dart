import 'dart:async';
import 'dart:math' as math;

import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

import '../../core/models/models.dart';
import '../../state/agy_pocket_controller.dart';
import '../../theme/app_theme.dart';
import '../components/image_attachments.dart';
import '../components/markdown_view.dart';
import '../components/status_components.dart';

class ChatScreen extends StatefulWidget {
  const ChatScreen({
    super.key,
    required this.state,
    required this.imageFetcher,
    required this.onBack,
    required this.onRefresh,
    required this.onRefreshTelemetry,
    required this.onOpenVoiceSheet,
    required this.onTargetModeChange,
    required this.onComposerTextChange,
    required this.onPickGallery,
    required this.onTakePhoto,
    required this.onRemoveImage,
    required this.onImageClick,
    required this.onSendClick,
  });

  final AgyPocketUiState state;
  final ImageBytesFetcher imageFetcher;
  final VoidCallback onBack;
  final VoidCallback onRefresh;
  final VoidCallback onRefreshTelemetry;
  final VoidCallback onOpenVoiceSheet;
  final ValueChanged<TargetMode> onTargetModeChange;
  final ValueChanged<String> onComposerTextChange;
  final VoidCallback onPickGallery;
  final VoidCallback onTakePhoto;
  final ValueChanged<String> onRemoveImage;
  final void Function(List<MediaAttachment> images, int index) onImageClick;
  final VoidCallback onSendClick;

  @override
  State<ChatScreen> createState() => _ChatScreenState();
}

class _ChatScreenState extends State<ChatScreen> {
  final TextEditingController _composerCtrl = TextEditingController();
  bool _showAttachTray = false;
  bool _showStepsOverlay = false;

  @override
  void initState() {
    super.initState();
    _composerCtrl.text = widget.state.composerText;
  }

  @override
  void didUpdateWidget(covariant ChatScreen oldWidget) {
    super.didUpdateWidget(oldWidget);
    if (_composerCtrl.text != widget.state.composerText) {
      _composerCtrl.value = TextEditingValue(
        text: widget.state.composerText,
        selection: TextSelection.collapsed(offset: widget.state.composerText.length),
      );
    }
  }

  @override
  void dispose() {
    _composerCtrl.dispose();
    super.dispose();
  }

  void _triggerSend() {
    setState(() => _showAttachTray = false);
    if (widget.state.preferences.hapticFeedbackEnabled) {
      HapticFeedback.lightImpact();
    }
    widget.onSendClick();
  }

  @override
  Widget build(BuildContext context) {
    final c = AgyPocketColors.of(context);
    final state = widget.state;
    final prefs = state.preferences;
    final reversedDeliveries = state.deliveryItems.reversed.toList();
    final reversedMessages = state.messages.reversed.toList();
    final isRunning = state.isCurrentConversationRunning;

    return PopScope(
      canPop: false,
      onPopInvokedWithResult: (didPop, _) {
        if (!didPop) {
          if (_showStepsOverlay) {
            setState(() => _showStepsOverlay = false);
          } else {
            widget.onBack();
          }
        }
      },
      child: Scaffold(
        backgroundColor: c.chatBg,
        body: Stack(
          children: [
            Column(
              children: [
                // Top Header
                Container(
                  color: c.chatBg,
                  padding: EdgeInsets.only(top: MediaQuery.of(context).padding.top),
                  child: Column(
                    children: [
                      Padding(
                        padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 6),
                        child: Row(
                          children: [
                            TopBarActionButton(
                              icon: Icons.arrow_back_rounded,
                              tooltip: '返回上一页',
                              onPressed: widget.onBack,
                            ),
                            const SizedBox(width: 4),
                            Expanded(
                              child: Column(
                                crossAxisAlignment: CrossAxisAlignment.start,
                                children: [
                                  Text(
                                    state.currentConvTitle.isNotEmpty ? state.currentConvTitle : '对话详情',
                                    style: TextStyle(color: c.textPrimary, fontSize: 16, fontWeight: FontWeight.w600),
                                    maxLines: 1,
                                    overflow: TextOverflow.ellipsis,
                                  ),
                                  Row(
                                    children: [
                                      StatusDot(tone: state.wsConnected ? StatusTone.ok : StatusTone.err, size: 6),
                                      const SizedBox(width: 5),
                                      Expanded(
                                        child: Text(
                                          state.currentConvProjectName.isNotEmpty
                                              ? '${state.currentConvProjectName} · ${state.statusLabel}'
                                              : state.statusLabel,
                                          style: TextStyle(color: c.textMuted, fontSize: 12),
                                          maxLines: 1,
                                          overflow: TextOverflow.ellipsis,
                                        ),
                                      ),
                                    ],
                                  ),
                                ],
                              ),
                            ),
                            if (state.currentConvId.isNotEmpty)
                              TopBarActionButton(
                                icon: Icons.refresh_rounded,
                                tooltip: '刷新当前对话',
                                onPressed: widget.onRefresh,
                              ),
                            TopBarActionButton(
                              icon: Icons.call_outlined,
                              tooltip: state.voiceCallReady ? '发起语音通话' : '语音通话未在电脑端启用',
                              onPressed: widget.onOpenVoiceSheet,
                              enabled: state.voiceCallReady,
                              active: state.voiceCallReady,
                              tint: state.voiceCallReady ? c.accent : c.textMuted,
                            ),
                          ],
                        ),
                      ),
                      Divider(color: c.border, height: 1, thickness: 0.6),
                    ],
                  ),
                ),

                // Message Stream + Side Notch
                Expanded(
                  child: Stack(
                    children: [
                      if (state.isLoadingMessages && state.messages.isEmpty)
                        Center(
                          child: Column(
                            mainAxisSize: MainAxisSize.min,
                            children: [
                              SizedBox(
                                width: 24,
                                height: 24,
                                child: CircularProgressIndicator(strokeWidth: 2, color: c.accent),
                              ),
                              const SizedBox(height: 10),
                              Text('正在加载对话记录', style: TextStyle(color: c.textMuted, fontSize: 13.5)),
                            ],
                          ),
                        )
                      else if (state.messages.isEmpty && state.deliveryItems.isEmpty)
                        Center(
                          child: Padding(
                            padding: const EdgeInsets.symmetric(horizontal: 32),
                            child: Column(
                              mainAxisSize: MainAxisSize.min,
                              children: [
                                Text(
                                  state.currentConvId.isEmpty ? '开始新对话' : '暂无对话内容',
                                  style: TextStyle(color: c.textPrimary, fontSize: 17, fontWeight: FontWeight.w600),
                                ),
                                const SizedBox(height: 8),
                                Text(
                                  state.currentConvId.isEmpty
                                      ? '在下方输入文字、语音听写或点「+」拍照选图，发送后将在电脑端创建新会话'
                                      : '在下方输入问题或发送图片，即可续接对话',
                                  textAlign: TextAlign.center,
                                  style: TextStyle(color: c.textMuted, fontSize: 13.5, height: 1.5),
                                ),
                              ],
                            ),
                          ),
                        )
                      else
                        ListView.builder(
                          reverse: true,
                          padding: const EdgeInsets.symmetric(horizontal: 18, vertical: 18),
                          itemCount: reversedDeliveries.length + reversedMessages.length,
                          itemBuilder: (context, idx) {
                            if (idx < reversedDeliveries.length) {
                              final d = reversedDeliveries[idx];
                              return Padding(
                                padding: const EdgeInsets.only(bottom: 18),
                                child: Column(
                                  crossAxisAlignment: CrossAxisAlignment.end,
                                  children: [
                                    if (d.attachments.isNotEmpty && d.status != 'delivered') ...[
                                      MessageAttachmentGrid(
                                        attachments: d.attachments,
                                        baseUrl: state.baseUrl,
                                        fetcher: widget.imageFetcher,
                                        onImageClick: widget.onImageClick,
                                        maxWidth: 260,
                                      ),
                                      const SizedBox(height: 6),
                                    ],
                                    DeliveryStatusChip(item: d),
                                  ],
                                ),
                              );
                            }
                            final msg = reversedMessages[idx - reversedDeliveries.length];
                            return Padding(
                              padding: const EdgeInsets.only(bottom: 20),
                              child: _TranscriptMessageNode(
                                message: msg,
                                baseUrl: state.baseUrl,
                                imageFetcher: widget.imageFetcher,
                                fontSize: prefs.chatFontSize,
                                collapseThinking: prefs.collapseThinkingByDefault,
                                collapseTools: prefs.collapseToolsByDefault,
                                onImageClick: widget.onImageClick,
                              ),
                            );
                          },
                        ),

                      if (isRunning)
                        Positioned(
                          left: 16,
                          bottom: 10,
                          child: Container(
                            padding: const EdgeInsets.symmetric(horizontal: 11, vertical: 6),
                            decoration: BoxDecoration(
                              color: c.surface.withValues(alpha: 0.94),
                              borderRadius: BorderRadius.circular(999),
                              border: Border.all(color: c.accentBorder, width: 0.7),
                            ),
                            child: Row(
                              mainAxisSize: MainAxisSize.min,
                              children: [
                                SizedBox(
                                  width: 12,
                                  height: 12,
                                  child: CircularProgressIndicator(strokeWidth: 1.8, color: c.accent),
                                ),
                                const SizedBox(width: 7),
                                Text(
                                  '电脑端 AI 执行中…',
                                  style: TextStyle(color: c.accent, fontSize: 11.5, fontWeight: FontWeight.w500),
                                ),
                              ],
                            ),
                          ),
                        ),

                      // Configurable Side Telemetry Notch
                      if (prefs.chatNotchEnabled && state.currentConvId.isNotEmpty)
                        Align(
                          alignment: _notchAlignment(prefs.chatNotchSide, prefs.chatNotchVertical),
                          child: Padding(
                            padding: EdgeInsets.only(
                              top: prefs.chatNotchVertical == ChatNotchVertical.top ? 8 : 0,
                              bottom: prefs.chatNotchVertical == ChatNotchVertical.bottom ? 8 : 0,
                            ),
                            child: _ChatTelemetrySideNotch(
                              telemetry: state.currentChatTelemetry,
                              side: prefs.chatNotchSide,
                              alwaysVisible: prefs.chatNotchAlwaysVisible,
                              autoHideEnabled: prefs.chatNotchAutoHide,
                              idleTimeoutSec: prefs.chatNotchIdleSec,
                              isPanelOpen: _showStepsOverlay,
                              onOpenDetail: () {
                                if (prefs.hapticFeedbackEnabled) HapticFeedback.selectionClick();
                                widget.onRefreshTelemetry();
                                setState(() => _showStepsOverlay = true);
                              },
                            ),
                          ),
                        ),
                    ],
                  ),
                ),

                // Floating Capsule Composer
                _buildComposer(c, state),
              ],
            ),

            // Dynamic Island Expanded Steps Overlay
            if (_showStepsOverlay)
              _StepsIslandOverlay(
                convTitle: state.currentConvTitle.isNotEmpty
                    ? state.currentConvTitle
                    : (state.currentChatTelemetry?.title ?? '当前会话调用明细'),
                isRunning: isRunning,
                telemetry: state.currentChatTelemetry,
                onRefresh: widget.onRefreshTelemetry,
                onDismiss: () => setState(() => _showStepsOverlay = false),
              ),
          ],
        ),
      ),
    );
  }

  Alignment _notchAlignment(ChatNotchSide side, ChatNotchVertical v) {
    final x = side == ChatNotchSide.left ? -1.0 : 1.0;
    final y = switch (v) {
      ChatNotchVertical.top => -1.0,
      ChatNotchVertical.center => 0.0,
      ChatNotchVertical.bottom => 1.0,
    };
    return Alignment(x, y);
  }

  Widget _buildComposer(AgyPocketColors c, AgyPocketUiState state) {
    final canSend = (state.composerText.trim().isNotEmpty || state.pendingImages.isNotEmpty) && !state.isSending;
    final isHistorical = state.currentConvId.isNotEmpty && !state.isCurrentConversationActiveOnDesktop;
    final modeHint = state.currentConvId.isEmpty
        ? '在「${state.currentConvProjectName.isNotEmpty ? state.currentConvProjectName : "当前项目"}」新建'
        : (state.isCurrentConversationActiveOnDesktop && state.targetMode != TargetMode.newChat)
            ? '已对齐电脑当前会话'
            : (isHistorical && state.targetMode == TargetMode.continueChat)
                ? '带入上下文自动续聊'
                : (isHistorical && state.targetMode == TargetMode.current)
                    ? '发往电脑当前打开会话'
                    : '开启全新对话';

    return Container(
      color: c.chatBg,
      padding: EdgeInsets.fromLTRB(14, 6, 14, MediaQuery.of(context).padding.bottom + 10),
      child: Column(
        mainAxisSize: MainAxisSize.min,
        children: [
          Padding(
            padding: const EdgeInsets.symmetric(horizontal: 4),
            child: Row(
              children: [
                if (state.currentConvId.isEmpty)
                  _modePill(c, '新建对话', true, false, () => widget.onTargetModeChange(TargetMode.newChat))
                else if (state.isCurrentConversationActiveOnDesktop) ...[
                  _modePill(c, '直接续发', state.targetMode != TargetMode.newChat, false,
                      () => widget.onTargetModeChange(TargetMode.continueChat)),
                  const SizedBox(width: 6),
                  _modePill(c, '新建', state.targetMode == TargetMode.newChat, false,
                      () => widget.onTargetModeChange(TargetMode.newChat)),
                ] else ...[
                  _modePill(c, '接力续写', state.targetMode == TargetMode.continueChat, true,
                      () => widget.onTargetModeChange(TargetMode.continueChat)),
                  const SizedBox(width: 6),
                  _modePill(c, '电脑当前', state.targetMode == TargetMode.current, false,
                      () => widget.onTargetModeChange(TargetMode.current)),
                  const SizedBox(width: 6),
                  _modePill(c, '新建', state.targetMode == TargetMode.newChat, false,
                      () => widget.onTargetModeChange(TargetMode.newChat)),
                ],
                const SizedBox(width: 8),
                Expanded(
                  child: Text(
                    modeHint,
                    textAlign: TextAlign.end,
                    style: TextStyle(color: c.textMuted, fontSize: 11.5),
                    maxLines: 1,
                    overflow: TextOverflow.ellipsis,
                  ),
                ),
              ],
            ),
          ),
          const SizedBox(height: 8),
          Container(
            padding: const EdgeInsets.all(8),
            decoration: BoxDecoration(
              color: c.isDark ? c.surfaceRaised : c.surface,
              borderRadius: BorderRadius.circular(24),
              border: Border.all(color: c.isDark ? c.border : c.borderStrong, width: 0.8),
              boxShadow: c.isDark
                  ? null
                  : [BoxShadow(color: c.shadowColor, blurRadius: 8, offset: const Offset(0, 2))],
            ),
            child: Column(
              children: [
                if (state.pendingImages.isNotEmpty || (state.uploadProgressText?.isNotEmpty ?? false)) ...[
                  Padding(
                    padding: const EdgeInsets.fromLTRB(6, 0, 6, 8),
                    child: PendingImagesStrip(
                      images: state.pendingImages,
                      uploadProgressText: state.uploadProgressText,
                      onRemove: widget.onRemoveImage,
                    ),
                  ),
                ],
                Row(
                  crossAxisAlignment: CrossAxisAlignment.end,
                  children: [
                    GestureDetector(
                      onTap: state.isSending ? null : () => setState(() => _showAttachTray = !_showAttachTray),
                      child: Container(
                        width: 36,
                        height: 36,
                        decoration: BoxDecoration(
                          color: _showAttachTray ? c.accentSoft : c.surfaceRaised,
                          shape: BoxShape.circle,
                        ),
                        alignment: Alignment.center,
                        child: Icon(
                          _showAttachTray ? Icons.close_rounded : Icons.add_rounded,
                          color: _showAttachTray ? c.accent : c.textSecondary,
                          size: 20,
                        ),
                      ),
                    ),
                    const SizedBox(width: 8),
                    Expanded(
                      child: ConstrainedBox(
                        constraints: const BoxConstraints(minHeight: 36, maxHeight: 140),
                        child: TextField(
                          controller: _composerCtrl,
                          onChanged: widget.onComposerTextChange,
                          maxLines: null,
                          textInputAction: state.preferences.enterToSend
                              ? TextInputAction.send
                              : TextInputAction.newline,
                          onSubmitted: state.preferences.enterToSend && canSend ? (_) => _triggerSend() : null,
                          style: TextStyle(color: c.textPrimary, fontSize: 15.5, height: 1.4),
                          decoration: InputDecoration(
                            border: InputBorder.none,
                            isDense: true,
                            contentPadding: const EdgeInsets.symmetric(vertical: 8),
                            hintText: state.pendingImages.isNotEmpty ? '补充说明（可选），或直接发送' : '输入消息、语音听写或传图',
                            hintStyle: TextStyle(color: c.textMuted, fontSize: 15),
                          ),
                        ),
                      ),
                    ),
                    const SizedBox(width: 8),
                    GestureDetector(
                      onTap: canSend ? _triggerSend : null,
                      child: Container(
                        width: 36,
                        height: 36,
                        decoration: BoxDecoration(
                          color: canSend ? c.btnPrimaryBg : c.surfaceRaised,
                          shape: BoxShape.circle,
                        ),
                        alignment: Alignment.center,
                        child: state.isSending
                            ? SizedBox(
                                width: 16,
                                height: 16,
                                child: CircularProgressIndicator(strokeWidth: 2, color: c.btnPrimaryFg),
                              )
                            : Icon(
                                Icons.arrow_upward_rounded,
                                color: canSend ? c.btnPrimaryFg : c.textMuted,
                                size: 20,
                              ),
                      ),
                    ),
                  ],
                ),
              ],
            ),
          ),
          if (_showAttachTray) ...[
            const SizedBox(height: 10),
            Row(
              children: [
                Expanded(
                  child: _attachTile(
                    c,
                    icon: Icons.photo_camera_outlined,
                    title: '立即拍照',
                    subtitle: '调用系统相机',
                    onTap: () {
                      setState(() => _showAttachTray = false);
                      widget.onTakePhoto();
                    },
                  ),
                ),
                const SizedBox(width: 10),
                Expanded(
                  child: _attachTile(
                    c,
                    icon: Icons.photo_library_outlined,
                    title: '相册 / 截图',
                    subtitle: '最多选 6 张',
                    onTap: () {
                      setState(() => _showAttachTray = false);
                      widget.onPickGallery();
                    },
                  ),
                ),
              ],
            ),
          ],
        ],
      ),
    );
  }

  Widget _modePill(
    AgyPocketColors c,
    String label,
    bool selected,
    bool accentStyle,
    VoidCallback onTap,
  ) {
    final bg = (selected && accentStyle)
        ? c.accentSoft
        : selected
            ? c.surfaceRaised
            : Colors.transparent;
    final fg = (selected && accentStyle)
        ? c.accent
        : selected
            ? c.textPrimary
            : c.textMuted;
    return GestureDetector(
      onTap: onTap,
      child: Container(
        padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 4),
        decoration: BoxDecoration(color: bg, borderRadius: BorderRadius.circular(999)),
        child: Text(
          label,
          style: TextStyle(color: fg, fontSize: 12, fontWeight: selected ? FontWeight.w500 : FontWeight.w400),
        ),
      ),
    );
  }

  Widget _attachTile(
    AgyPocketColors c, {
    required IconData icon,
    required String title,
    required String subtitle,
    required VoidCallback onTap,
  }) =>
      InkWell(
        onTap: onTap,
        borderRadius: BorderRadius.circular(14),
        child: Container(
          padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 12),
          decoration: BoxDecoration(color: c.surfaceSubtle, borderRadius: BorderRadius.circular(14)),
          child: Row(
            children: [
              Container(
                width: 36,
                height: 36,
                decoration: BoxDecoration(color: c.accentSoft, borderRadius: BorderRadius.circular(10)),
                alignment: Alignment.center,
                child: Icon(icon, color: c.accent, size: 19),
              ),
              const SizedBox(width: 12),
              Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(title, style: TextStyle(color: c.textPrimary, fontSize: 14, fontWeight: FontWeight.w500)),
                  Text(subtitle, style: TextStyle(color: c.textMuted, fontSize: 11.5)),
                ],
              ),
            ],
          ),
        ),
      );
}

class _TranscriptMessageNode extends StatelessWidget {
  const _TranscriptMessageNode({
    required this.message,
    required this.baseUrl,
    required this.imageFetcher,
    required this.fontSize,
    required this.collapseThinking,
    required this.collapseTools,
    required this.onImageClick,
  });

  final TranscriptMessage message;
  final String baseUrl;
  final ImageBytesFetcher imageFetcher;
  final ChatFontSize fontSize;
  final bool collapseThinking;
  final bool collapseTools;
  final void Function(List<MediaAttachment> images, int index) onImageClick;

  @override
  Widget build(BuildContext context) {
    final c = AgyPocketColors.of(context);
    final metaParts = [
      if (message.model.isNotEmpty) message.model,
      if (formatRelativeTime(message.createdAt).isNotEmpty) formatRelativeTime(message.createdAt),
    ];
    final meta = metaParts.join(' · ');

    if (message.role == 'user') {
      return Column(
        crossAxisAlignment: CrossAxisAlignment.end,
        children: [
          if (message.attachments.isNotEmpty) ...[
            MessageAttachmentGrid(
              attachments: message.attachments,
              baseUrl: baseUrl,
              fetcher: imageFetcher,
              onImageClick: onImageClick,
              maxWidth: 270,
            ),
            const SizedBox(height: 6),
          ],
          if (message.text.isNotEmpty)
            Container(
              constraints: const BoxConstraints(maxWidth: 310),
              padding: const EdgeInsets.symmetric(horizontal: 15, vertical: 10),
              decoration: BoxDecoration(
                color: c.userBubble,
                borderRadius: const BorderRadius.only(
                  topLeft: Radius.circular(18),
                  topRight: Radius.circular(18),
                  bottomLeft: Radius.circular(18),
                  bottomRight: Radius.circular(5),
                ),
              ),
              child: SelectableText(
                message.text,
                style: TextStyle(
                  color: c.userBubbleText,
                  fontSize: fontSize.bodySp,
                  height: fontSize.lineHeightFactor,
                ),
              ),
            ),
          if (meta.isNotEmpty) ...[
            const SizedBox(height: 4),
            Padding(
              padding: const EdgeInsets.symmetric(horizontal: 4),
              child: Text(meta, style: TextStyle(color: c.textMuted, fontSize: 11)),
            ),
          ],
        ],
      );
    }

    if (message.role == 'system') {
      return Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Container(
            padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 10),
            decoration: BoxDecoration(
              color: c.statusErr.withValues(alpha: 0.08),
              borderRadius: BorderRadius.circular(12),
            ),
            child: Row(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Icon(Icons.error_outline_rounded, color: c.statusErr, size: 16),
                const SizedBox(width: 8),
                Expanded(
                  child: Text(message.text, style: TextStyle(color: c.statusErr, fontSize: 13.5, height: 1.4)),
                ),
              ],
            ),
          ),
          if (meta.isNotEmpty) ...[
            const SizedBox(height: 4),
            Text(meta, style: TextStyle(color: c.textMuted, fontSize: 11)),
          ],
        ],
      );
    }

    // Assistant open-canvas message
    final visibleTools =
        message.toolCalls.where((t) => t.name != 'update_focus' && t.name != 'update_steps').toList();
    final focusCall = message.toolCalls.where((t) => t.name == 'update_focus' && t.summary.isNotEmpty).firstOrNull;
    final listToShow = visibleTools.isNotEmpty ? visibleTools : message.toolCalls;

    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        if (message.thinking.isNotEmpty) ...[
          _InlineFoldablePill(
            icon: Icons.schedule_rounded,
            title: '思考过程',
            defaultExpanded: !collapseThinking,
            child: Padding(
              padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 10),
              child: Text(
                message.thinking,
                style: TextStyle(color: c.textSecondary, fontSize: 12.5, height: 1.5),
              ),
            ),
          ),
          const SizedBox(height: 10),
        ],
        if (message.toolCalls.isNotEmpty) ...[
          _InlineFoldablePill(
            icon: Icons.build_outlined,
            title: focusCall != null ? '${focusCall.summary} (${listToShow.length})' : '执行步骤 (${listToShow.length})',
            defaultExpanded: !collapseTools,
            child: Padding(
              padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 10),
              child: Column(
                children: [
                  for (final t in listToShow)
                    Padding(
                      padding: const EdgeInsets.only(bottom: 6),
                      child: Row(
                        children: [
                          Text(
                            t.name,
                            style: TextStyle(
                              fontFamily: 'monospace',
                              fontSize: 12,
                              fontWeight: FontWeight.w500,
                              color: c.textPrimary,
                            ),
                          ),
                          if (t.summary.isNotEmpty) ...[
                            const SizedBox(width: 8),
                            Expanded(
                              child: Text(
                                t.summary,
                                style: TextStyle(fontFamily: 'monospace', fontSize: 12, color: c.textMuted),
                                maxLines: 1,
                                overflow: TextOverflow.ellipsis,
                              ),
                            ),
                          ],
                        ],
                      ),
                    ),
                ],
              ),
            ),
          ),
          const SizedBox(height: 10),
        ],
        if (message.text.isNotEmpty)
          SelectionArea(
            child: MarkdownContentView(
              markdown: message.text,
              bodyFontSize: fontSize.bodySp + 0.5,
              lineHeightFactor: fontSize.lineHeightFactor + 0.08,
            ),
          ),
        if (message.attachments.isNotEmpty) ...[
          const SizedBox(height: 10),
          MessageAttachmentGrid(
            attachments: message.attachments,
            baseUrl: baseUrl,
            fetcher: imageFetcher,
            onImageClick: onImageClick,
          ),
        ],
        if (meta.isNotEmpty && (message.text.isNotEmpty || message.attachments.isNotEmpty)) ...[
          const SizedBox(height: 6),
          Text(meta, style: TextStyle(color: c.textMuted, fontSize: 11)),
        ],
      ],
    );
  }
}

class _InlineFoldablePill extends StatefulWidget {
  const _InlineFoldablePill({
    required this.icon,
    required this.title,
    required this.defaultExpanded,
    required this.child,
  });

  final IconData icon;
  final String title;
  final bool defaultExpanded;
  final Widget child;

  @override
  State<_InlineFoldablePill> createState() => _InlineFoldablePillState();
}

class _InlineFoldablePillState extends State<_InlineFoldablePill> {
  late bool _expanded;

  @override
  void initState() {
    super.initState();
    _expanded = widget.defaultExpanded;
  }

  @override
  Widget build(BuildContext context) {
    final c = AgyPocketColors.of(context);
    return Container(
      decoration: BoxDecoration(color: c.surfaceSubtle, borderRadius: BorderRadius.circular(12)),
      clipBehavior: Clip.antiAlias,
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          InkWell(
            onTap: () => setState(() => _expanded = !_expanded),
            child: Padding(
              padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 9),
              child: Row(
                children: [
                  Icon(widget.icon, color: c.textMuted, size: 15),
                  const SizedBox(width: 8),
                  Expanded(
                    child: Text(
                      widget.title,
                      style: TextStyle(color: c.textSecondary, fontSize: 12.5, fontWeight: FontWeight.w500),
                      maxLines: 1,
                      overflow: TextOverflow.ellipsis,
                    ),
                  ),
                  Icon(
                    _expanded ? Icons.expand_less_rounded : Icons.expand_more_rounded,
                    color: c.textMuted,
                    size: 16,
                  ),
                ],
              ),
            ),
          ),
          if (_expanded) ...[
            Divider(color: c.border, height: 1, thickness: 0.6),
            widget.child,
          ],
        ],
      ),
    );
  }
}

// ==================== Side Telemetry Notch & Steps Overlay ====================

class _ChatTelemetrySideNotch extends StatefulWidget {
  const _ChatTelemetrySideNotch({
    required this.telemetry,
    required this.side,
    required this.alwaysVisible,
    required this.autoHideEnabled,
    required this.idleTimeoutSec,
    required this.isPanelOpen,
    required this.onOpenDetail,
  });

  final ChatSessionTelemetry? telemetry;
  final ChatNotchSide side;
  final bool alwaysVisible;
  final bool autoHideEnabled;
  final int idleTimeoutSec;
  final bool isPanelOpen;
  final VoidCallback onOpenDetail;

  @override
  State<_ChatTelemetrySideNotch> createState() => _ChatTelemetrySideNotchState();
}

class _ChatTelemetrySideNotchState extends State<_ChatTelemetrySideNotch> {
  late bool _collapsed;
  bool _idleTucked = false;
  Timer? _idleTimer;

  @override
  void initState() {
    super.initState();
    _collapsed = !widget.alwaysVisible;
    _armIdleTimer();
  }

  @override
  void didUpdateWidget(covariant _ChatTelemetrySideNotch oldWidget) {
    super.didUpdateWidget(oldWidget);
    if (oldWidget.alwaysVisible != widget.alwaysVisible) {
      _collapsed = !widget.alwaysVisible;
    }
    if (oldWidget.autoHideEnabled != widget.autoHideEnabled ||
        oldWidget.idleTimeoutSec != widget.idleTimeoutSec ||
        oldWidget.isPanelOpen != widget.isPanelOpen) {
      _armIdleTimer();
    }
  }

  void _armIdleTimer() {
    _idleTimer?.cancel();
    if (!widget.autoHideEnabled || _collapsed || widget.isPanelOpen) {
      _idleTucked = false;
      return;
    }
    _idleTucked = false;
    _idleTimer = Timer(Duration(seconds: widget.idleTimeoutSec.clamp(3, 60)), () {
      if (mounted) setState(() => _idleTucked = true);
    });
  }

  @override
  void dispose() {
    _idleTimer?.cancel();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final c = AgyPocketColors.of(context);
    final isDark = c.isDark;
    final isLeft = widget.side == ChatNotchSide.left;
    final effectiveIdle = widget.autoHideEnabled && _idleTucked && !_collapsed && !widget.isPanelOpen;
    final tel = widget.telemetry;

    final notchBg = isDark ? const Color(0xFF090B10) : const Color(0xFFF7F8FA);
    final notchBorder = isDark ? const Color(0x2EFFFFFF) : const Color(0x2B111317);
    final notchTrack = isDark ? const Color(0x33FFFFFF) : const Color(0x1F111317);
    final notchPrimary = isDark ? const Color(0xFFF8FAFC) : const Color(0xFF111317);
    final notchMuted = isDark ? const Color(0xFF94A3B8) : const Color(0xFF64748B);

    final ctxPct = tel?.usedPct?.clamp(0.0, 100.0);
    final cacheHit = tel?.cacheHitPct?.clamp(0.0, 100.0);
    final tps = tel?.tps;
    final ttft = tel?.ttftSec;

    final ctxColor = ctxPct == null
        ? notchMuted
        : ctxPct >= 82
            ? (isDark ? const Color(0xFFF43F5E) : const Color(0xFFE11D48))
            : ctxPct >= 65
                ? (isDark ? const Color(0xFFF59E0B) : const Color(0xFFD97706))
                : (isDark ? const Color(0xFF6366F1) : const Color(0xFF4F46E5));
    final cacheColor = cacheHit == null
        ? notchMuted
        : cacheHit >= 80
            ? (isDark ? const Color(0xFF34D399) : const Color(0xFF059669))
            : cacheHit >= 50
                ? (isDark ? const Color(0xFFFBBF24) : const Color(0xFFD97706))
                : (isDark ? const Color(0xFFF87171) : const Color(0xFFDC2626));
    final tpsColor = tps == null
        ? notchMuted
        : tps < 15
            ? (isDark ? const Color(0xFFF87171) : const Color(0xFFDC2626))
            : tps < 50
                ? (isDark ? const Color(0xFF38BDF8) : const Color(0xFF0284C7))
                : (isDark ? const Color(0xFF34D399) : const Color(0xFF059669));

    final borderRadius = isLeft
        ? const BorderRadius.horizontal(right: Radius.circular(14))
        : const BorderRadius.horizontal(left: Radius.circular(14));

    return GestureDetector(
      behavior: HitTestBehavior.opaque,
      onTap: () {
        if (effectiveIdle || _collapsed) {
          setState(() {
            _idleTucked = false;
            _collapsed = false;
          });
          _armIdleTimer();
        } else {
          _armIdleTimer();
          widget.onOpenDetail();
        }
      },
      child: AnimatedOpacity(
        duration: const Duration(milliseconds: 350),
        opacity: widget.isPanelOpen ? 0.0 : (effectiveIdle ? 0.42 : 1.0),
        child: Container(
          decoration: BoxDecoration(
            color: notchBg,
            borderRadius: borderRadius,
            border: Border.all(color: notchBorder, width: 0.9),
          ),
          padding: effectiveIdle
              ? const EdgeInsets.symmetric(horizontal: 4, vertical: 14)
              : _collapsed
                  ? const EdgeInsets.symmetric(horizontal: 5, vertical: 12)
                  : const EdgeInsets.symmetric(horizontal: 5, vertical: 10),
          child: effectiveIdle
              ? Container(
                  width: 3,
                  height: 24,
                  decoration: BoxDecoration(color: ctxColor, borderRadius: BorderRadius.circular(999)),
                )
              : _collapsed
                  ? Column(
                      mainAxisSize: MainAxisSize.min,
                      children: [
                        Container(width: 6, height: 6, decoration: BoxDecoration(color: ctxColor, shape: BoxShape.circle)),
                        const SizedBox(height: 6),
                        Icon(
                          isLeft ? Icons.chevron_right_rounded : Icons.chevron_left_rounded,
                          size: 14,
                          color: notchMuted,
                        ),
                      ],
                    )
                  : SizedBox(
                      width: 38,
                      child: Column(
                        mainAxisSize: MainAxisSize.min,
                        children: [
                          if (!widget.alwaysVisible) ...[
                            GestureDetector(
                              onTap: () => setState(() => _collapsed = true),
                              child: Icon(
                                isLeft ? Icons.chevron_left_rounded : Icons.chevron_right_rounded,
                                size: 13,
                                color: notchMuted,
                              ),
                            ),
                            const SizedBox(height: 4),
                          ],
                          _miniRing(
                            fraction: (ctxPct ?? 0) / 100.0,
                            ringColor: ctxColor,
                            trackColor: notchTrack,
                            text: ctxPct != null ? '${ctxPct.round()}%' : '--',
                            textColor: (ctxPct != null && ctxPct >= 65) ? ctxColor : notchPrimary,
                          ),
                          _hairline(notchBorder),
                          Text(
                            ttft != null ? '${ttft.toStringAsFixed(1)}s' : '--',
                            style: TextStyle(
                              color: notchPrimary,
                              fontSize: 9.5,
                              fontFamily: 'monospace',
                              fontWeight: FontWeight.w700,
                            ),
                          ),
                          _hairline(notchBorder),
                          Text(
                            tps != null ? tps.toStringAsFixed(1) : '--',
                            style: TextStyle(
                              color: tpsColor,
                              fontSize: 9.5,
                              fontFamily: 'monospace',
                              fontWeight: FontWeight.w700,
                            ),
                          ),
                          Text('t/s', style: TextStyle(color: notchMuted, fontSize: 7.5, fontFamily: 'monospace')),
                          _hairline(notchBorder),
                          _miniRing(
                            fraction: (cacheHit ?? 0) / 100.0,
                            ringColor: cacheColor,
                            trackColor: notchTrack,
                            text: cacheHit != null ? '${cacheHit.toStringAsFixed(0)}%' : '--',
                            textColor: cacheColor,
                          ),
                        ],
                      ),
                    ),
        ),
      ),
    );
  }

  Widget _hairline(Color col) => Container(
        margin: const EdgeInsets.symmetric(vertical: 5),
        width: 18,
        height: 0.6,
        color: col,
      );

  Widget _miniRing({
    required double fraction,
    required Color ringColor,
    required Color trackColor,
    required String text,
    required Color textColor,
  }) =>
      Column(
        children: [
          SizedBox(
            width: 14,
            height: 14,
            child: CustomPaint(
              painter: _MiniArcPainter(fraction: fraction.clamp(0.0, 1.0), color: ringColor, track: trackColor),
            ),
          ),
          const SizedBox(height: 2),
          Text(
            text,
            style: TextStyle(
              color: textColor,
              fontSize: 9,
              fontFamily: 'monospace',
              fontWeight: FontWeight.w700,
            ),
          ),
        ],
      );
}

class _MiniArcPainter extends CustomPainter {
  const _MiniArcPainter({required this.fraction, required this.color, required this.track});
  final double fraction;
  final Color color;
  final Color track;

  @override
  void paint(Canvas canvas, Size size) {
    const sw = 2.1;
    final rect = Rect.fromLTWH(sw / 2, sw / 2, size.width - sw, size.height - sw);
    canvas.drawArc(
      rect,
      -math.pi / 2,
      2 * math.pi,
      false,
      Paint()
        ..color = track
        ..style = PaintingStyle.stroke
        ..strokeWidth = sw,
    );
    if (fraction > 0) {
      canvas.drawArc(
        rect,
        -math.pi / 2,
        2 * math.pi * fraction,
        false,
        Paint()
          ..color = color
          ..style = PaintingStyle.stroke
          ..strokeWidth = sw
          ..strokeCap = StrokeCap.round,
      );
    }
  }

  @override
  bool shouldRepaint(covariant _MiniArcPainter old) => old.fraction != fraction || old.color != color;
}

class _StepsIslandOverlay extends StatelessWidget {
  const _StepsIslandOverlay({
    required this.convTitle,
    required this.isRunning,
    required this.telemetry,
    required this.onRefresh,
    required this.onDismiss,
  });

  final String convTitle;
  final bool isRunning;
  final ChatSessionTelemetry? telemetry;
  final VoidCallback onRefresh;
  final VoidCallback onDismiss;

  String _fmtTok(int t) {
    if (t < 1000) return '$t';
    if (t < 1000000) return '${(t / 1000).toStringAsFixed(1)}k';
    return '${(t / 1000000).toStringAsFixed(2)}M';
  }

  @override
  Widget build(BuildContext context) {
    final c = AgyPocketColors.of(context);
    final isDark = c.isDark;
    final sheetBg = isDark ? const Color(0xFF090B10) : Colors.white;
    final cardBg = isDark ? const Color(0xFF131722) : const Color(0xFFF4F6F9);
    final borderCol = isDark ? const Color(0x1EFFFFFF) : const Color(0x17111317);
    final textMain = isDark ? const Color(0xFFF1F5F9) : const Color(0xFF111317);
    final textSub = isDark ? const Color(0xFF94A3B8) : const Color(0xFF545B66);
    final stepsDesc = (telemetry?.recentSteps ?? const []).reversed.toList();

    return Material(
      color: Colors.black.withValues(alpha: isDark ? 0.46 : 0.24),
      child: GestureDetector(
        behavior: HitTestBehavior.opaque,
        onTap: onDismiss,
        child: Center(
          child: GestureDetector(
            onTap: () {},
            child: Container(
              margin: const EdgeInsets.symmetric(horizontal: 14),
              constraints: const BoxConstraints(maxHeight: 540, maxWidth: 480),
              padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 14),
              decoration: BoxDecoration(
                color: sheetBg,
                borderRadius: BorderRadius.circular(26),
                border: Border.all(color: borderCol),
              ),
              child: Column(
                children: [
                  Row(
                    children: [
                      Expanded(
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            Text(
                              convTitle,
                              style: TextStyle(color: textMain, fontSize: 15, fontWeight: FontWeight.w600),
                              maxLines: 1,
                              overflow: TextOverflow.ellipsis,
                            ),
                            Text(
                              '按步查看 (${telemetry?.stepCount ?? stepsDesc.length} 步 · ${(telemetry?.model.isNotEmpty == true) ? telemetry!.model : "--"})',
                              style: TextStyle(color: textSub, fontSize: 11.5),
                            ),
                          ],
                        ),
                      ),
                      Container(
                        padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 3),
                        decoration: BoxDecoration(
                          color: isRunning ? const Color(0x28F97316) : const Color(0x2234D399),
                          borderRadius: BorderRadius.circular(999),
                        ),
                        child: Text(
                          isRunning ? '⚡ 生成中' : '● 已就绪',
                          style: TextStyle(
                            color: isRunning ? const Color(0xFFFB923C) : const Color(0xFF10B981),
                            fontSize: 11,
                            fontWeight: FontWeight.w600,
                          ),
                        ),
                      ),
                      const SizedBox(width: 6),
                      IconButton(onPressed: onRefresh, icon: Icon(Icons.refresh_rounded, color: textSub, size: 18)),
                      IconButton(onPressed: onDismiss, icon: Icon(Icons.close_rounded, color: textSub, size: 18)),
                    ],
                  ),
                  const SizedBox(height: 10),
                  Container(
                    padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 9),
                    decoration: BoxDecoration(
                      color: cardBg,
                      borderRadius: BorderRadius.circular(14),
                      border: Border.all(color: borderCol, width: 0.6),
                    ),
                    child: Row(
                      mainAxisAlignment: MainAxisAlignment.spaceBetween,
                      children: [
                        _summaryItem('上下文', telemetry?.usedPct != null ? '${telemetry!.usedPct!.toStringAsFixed(0)}%' : '--',
                            const Color(0xFF0284C7), textSub),
                        _summaryItem(
                          '均速',
                          (telemetry?.avgTps ?? telemetry?.tps) != null
                              ? '${(telemetry?.avgTps ?? telemetry!.tps)!.toStringAsFixed(1)} t/s'
                              : '--',
                          const Color(0xFF10B981),
                          textSub,
                        ),
                        _summaryItem('缓存命中',
                            telemetry?.cacheHitPct != null ? '${telemetry!.cacheHitPct!.toStringAsFixed(1)}%' : '--',
                            const Color(0xFF10B981), textSub),
                        _summaryItem('累计费用', telemetry != null ? '\$${telemetry!.costUsd.toStringAsFixed(3)}' : '--',
                            const Color(0xFFD97706), textSub),
                      ],
                    ),
                  ),
                  const SizedBox(height: 10),
                  Expanded(
                    child: stepsDesc.isEmpty
                        ? Center(child: Text('暂无当前会话的调用步骤记录', style: TextStyle(color: textSub, fontSize: 13.5)))
                        : ListView.separated(
                            itemCount: stepsDesc.length,
                            separatorBuilder: (_, _) => const SizedBox(height: 6),
                            itemBuilder: (_, idx) {
                              final st = stepsDesc[idx];
                              final rail = st.isCompaction
                                  ? const Color(0xFFF59E0B)
                                  : st.isSubagent
                                      ? const Color(0xFF7C3AED)
                                      : const Color(0xFF2563EB);
                              return Container(
                                padding: const EdgeInsets.symmetric(horizontal: 11, vertical: 9),
                                decoration: BoxDecoration(
                                  color: cardBg,
                                  borderRadius: BorderRadius.circular(12),
                                  border: Border.all(color: borderCol, width: 0.6),
                                ),
                                child: Row(
                                  children: [
                                    Container(
                                      width: 3,
                                      height: 32,
                                      decoration: BoxDecoration(color: rail, borderRadius: BorderRadius.circular(999)),
                                    ),
                                    const SizedBox(width: 9),
                                    Expanded(
                                      child: Column(
                                        children: [
                                          Row(
                                            mainAxisAlignment: MainAxisAlignment.spaceBetween,
                                            children: [
                                              Expanded(
                                                child: Text(
                                                  '#${st.index} ${st.model.isNotEmpty ? st.model : "--"}',
                                                  style: TextStyle(
                                                    color: textMain,
                                                    fontSize: 12,
                                                    fontFamily: 'monospace',
                                                    fontWeight: FontWeight.w600,
                                                  ),
                                                  maxLines: 1,
                                                  overflow: TextOverflow.ellipsis,
                                                ),
                                              ),
                                              Text(
                                                '${st.tps != null ? "${st.tps!.toStringAsFixed(1)} tok/s" : "--"} · ${st.ttftSec != null ? "${st.ttftSec!.toStringAsFixed(1)}s" : "--"}',
                                                style: TextStyle(color: c.accent, fontSize: 11.5, fontFamily: 'monospace', fontWeight: FontWeight.w600),
                                              ),
                                            ],
                                          ),
                                          const SizedBox(height: 4),
                                          Row(
                                            mainAxisAlignment: MainAxisAlignment.spaceBetween,
                                            children: [
                                              Text(
                                                '${_fmtTok(st.contextTokens)} / ${_fmtTok(st.thinkingTokens)} / ${_fmtTok(st.responseTokens)}',
                                                style: TextStyle(color: textSub, fontSize: 11, fontFamily: 'monospace'),
                                              ),
                                              Text(
                                                '${st.cacheHitPct != null ? "${st.cacheHitPct!.toStringAsFixed(1)}%" : "--"} · ${st.costUsd != null ? "\$${st.costUsd!.toStringAsFixed(3)}" : "--"}',
                                                style: TextStyle(color: textSub, fontSize: 11, fontFamily: 'monospace'),
                                              ),
                                            ],
                                          ),
                                        ],
                                      ),
                                    ),
                                  ],
                                ),
                              );
                            },
                          ),
                  ),
                ],
              ),
            ),
          ),
        ),
      ),
    );
  }

  Widget _summaryItem(String label, String val, Color col, Color subCol) => Column(
        children: [
          Text(val, style: TextStyle(color: col, fontSize: 13, fontFamily: 'monospace', fontWeight: FontWeight.w700)),
          Text(label, style: TextStyle(color: subCol, fontSize: 10.5)),
        ],
      );
}
