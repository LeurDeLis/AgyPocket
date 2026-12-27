import 'package:flutter/material.dart';

import '../../core/models/models.dart';
import '../../state/agy_pocket_controller.dart';
import '../../theme/app_theme.dart';
import '../components/status_components.dart';

class SettingsScreen extends StatelessWidget {
  const SettingsScreen({
    super.key,
    required this.state,
    required this.onSetThemeMode,
    required this.onSetChatFontSize,
    required this.onSetCollapseThinking,
    required this.onSetCollapseTools,
    required this.onSetDefaultTargetMode,
    required this.onSetHapticFeedback,
    required this.onSetKeepScreenAwake,
    required this.onSetChatNotchEnabled,
    required this.onSetChatNotchAlwaysVisible,
    required this.onSetChatNotchAutoHide,
    required this.onSetChatNotchIdleSec,
    required this.onSetChatNotchSide,
    required this.onSetChatNotchVertical,
    required this.onSetTaskCompleteNotify,
    required this.onSetEnterToSend,
    required this.onSetAutoReconnect,
    required this.onSetUsageRefreshSec,
    required this.onSetVoiceBargeIn,
    required this.onSetVoiceAutoTts,
    required this.onSetTabletPhoneFramePreview,
    required this.onOpenVoiceCallSheet,
    required this.onRescanQrClick,
    required this.onDisconnectClick,
    required this.onClearImageCache,
  });

  final AgyPocketUiState state;
  final ValueChanged<ThemeModePref> onSetThemeMode;
  final ValueChanged<ChatFontSize> onSetChatFontSize;
  final ValueChanged<bool> onSetCollapseThinking;
  final ValueChanged<bool> onSetCollapseTools;
  final ValueChanged<TargetMode> onSetDefaultTargetMode;
  final ValueChanged<bool> onSetHapticFeedback;
  final ValueChanged<bool> onSetKeepScreenAwake;
  final ValueChanged<bool> onSetChatNotchEnabled;
  final ValueChanged<bool> onSetChatNotchAlwaysVisible;
  final ValueChanged<bool> onSetChatNotchAutoHide;
  final ValueChanged<int> onSetChatNotchIdleSec;
  final ValueChanged<ChatNotchSide> onSetChatNotchSide;
  final ValueChanged<ChatNotchVertical> onSetChatNotchVertical;
  final ValueChanged<bool> onSetTaskCompleteNotify;
  final ValueChanged<bool> onSetEnterToSend;
  final ValueChanged<bool> onSetAutoReconnect;
  final ValueChanged<int> onSetUsageRefreshSec;
  final ValueChanged<bool> onSetVoiceBargeIn;
  final ValueChanged<bool> onSetVoiceAutoTts;
  final ValueChanged<bool> onSetTabletPhoneFramePreview;
  final VoidCallback onOpenVoiceCallSheet;
  final VoidCallback onRescanQrClick;
  final VoidCallback onDisconnectClick;
  final VoidCallback onClearImageCache;

  String _providerLabel(String id) {
    switch (id) {
      case 'ime_dictation':
        return '输入法听写';
      case 'gemini_live':
        return 'Gemini Live';
      case 'openai_realtime':
        return 'OpenAI Realtime';
      case 'custom':
        return '自定义端点';
      default:
        return id;
    }
  }

  @override
  Widget build(BuildContext context) {
    final c = AgyPocketColors.of(context);
    final prefs = state.preferences;
    final cfg = state.voiceConfig;
    final callReady = state.voiceCallReady;

    return Container(
      color: c.bg,
      child: Column(
        children: [
          Padding(
            padding: EdgeInsets.fromLTRB(20, MediaQuery.of(context).padding.top + 12, 20, 8),
            child: Row(
              mainAxisAlignment: MainAxisAlignment.spaceBetween,
              children: [
                Text(
                  '设置',
                  style: TextStyle(
                    color: c.textPrimary,
                    fontSize: 23,
                    fontWeight: FontWeight.w600,
                    letterSpacing: -0.3,
                  ),
                ),
                Text(
                  'v${state.bridgeStatus?.version ?? "0.1.0"} · ${state.deviceInfo.deviceType}',
                  style: AgyPocketTheme.monoSmallStyle.copyWith(color: c.textMuted),
                ),
              ],
            ),
          ),
          Expanded(
            child: ListView(
              padding: EdgeInsets.fromLTRB(16, 6, 16, MediaQuery.of(context).padding.bottom + 108),
              children: [
                // Group 1: Voice Call & Control Center
                _SettingsGroupCard(
                  title: '语音通话开关（API 在电脑侧边栏配置）',
                  child: Column(
                    children: [
                      InkWell(
                        onTap: callReady ? onOpenVoiceCallSheet : null,
                        child: Padding(
                          padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 12),
                          child: Row(
                            children: [
                              Container(
                                width: 32,
                                height: 32,
                                decoration: BoxDecoration(
                                  color: callReady ? c.accentSoft : c.surfaceRaised,
                                  borderRadius: BorderRadius.circular(10),
                                ),
                                alignment: Alignment.center,
                                child: Icon(
                                  Icons.graphic_eq_rounded,
                                  color: callReady ? c.accent : c.textMuted,
                                  size: 18,
                                ),
                              ),
                              const SizedBox(width: 10),
                              Expanded(
                                child: Column(
                                  crossAxisAlignment: CrossAxisAlignment.start,
                                  children: [
                                    Text(
                                      callReady ? '语音通话已激活' : '语音通话未启用',
                                      style: TextStyle(
                                        color: c.textPrimary,
                                        fontSize: 14,
                                        fontWeight: FontWeight.w600,
                                      ),
                                    ),
                                    const SizedBox(height: 2),
                                    Text(
                                      callReady
                                          ? '电脑端已配置：${[
                                              if (cfg.provider != 'ime_dictation') _providerLabel(cfg.provider),
                                              if (cfg.computerControlEnabled) '电脑控制',
                                            ].join(' · ')}'
                                          : '请在电脑端 AgyPocket 侧边栏配置语音 API 或开启电脑控制',
                                      style: TextStyle(color: c.textMuted, fontSize: 11.5),
                                    ),
                                  ],
                                ),
                              ),
                              const SizedBox(width: 8),
                              StatusDot(tone: callReady ? StatusTone.ok : StatusTone.muted, size: 8),
                            ],
                          ),
                        ),
                      ),
                      _indentDivider(c),
                      _SwitchRow(
                        title: '语音打断（Barge-in）',
                        subtitle: '说话时自动打断当前语音播报并清空本地音频缓冲',
                        checked: cfg.bargeInEnabled,
                        onChanged: onSetVoiceBargeIn,
                      ),
                      _indentDivider(c),
                      _SwitchRow(
                        title: '回复自动语音播报（TTS）',
                        subtitle: '接入实时语音适配器后自动朗读摘要',
                        checked: cfg.autoTts,
                        onChanged: onSetVoiceAutoTts,
                      ),
                    ],
                  ),
                ),
                const SizedBox(height: 18),

                // Group 2: Desktop Bridge Connection
                _SettingsGroupCard(
                  title: '已连接电脑桥接',
                  child: Padding(
                    padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 14),
                    child: Row(
                      children: [
                        Expanded(
                          child: Column(
                            crossAxisAlignment: CrossAxisAlignment.start,
                            children: [
                              Row(
                                children: [
                                  StatusDot(tone: state.wsConnected ? StatusTone.ok : StatusTone.err, size: 7),
                                  const SizedBox(width: 6),
                                  Text(
                                    state.statusLabel,
                                    style: TextStyle(
                                      color: c.textPrimary,
                                      fontSize: 14.5,
                                      fontWeight: FontWeight.w600,
                                    ),
                                  ),
                                ],
                              ),
                              const SizedBox(height: 3),
                              Text(
                                state.displayServerHost,
                                style: AgyPocketTheme.monoSmallStyle.copyWith(color: c.textMuted),
                                maxLines: 1,
                                overflow: TextOverflow.ellipsis,
                              ),
                            ],
                          ),
                        ),
                        InkWell(
                          onTap: onRescanQrClick,
                          borderRadius: BorderRadius.circular(10),
                          child: Container(
                            padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 7),
                            decoration: BoxDecoration(
                              color: c.surfaceRaised,
                              borderRadius: BorderRadius.circular(10),
                            ),
                            child: Row(
                              mainAxisSize: MainAxisSize.min,
                              children: [
                                Icon(Icons.qr_code_scanner_rounded, color: c.textPrimary, size: 15),
                                const SizedBox(width: 4),
                                Text('重扫', style: TextStyle(color: c.textPrimary, fontSize: 12.5, fontWeight: FontWeight.w500)),
                              ],
                            ),
                          ),
                        ),
                        const SizedBox(width: 8),
                        InkWell(
                          onTap: onDisconnectClick,
                          borderRadius: BorderRadius.circular(10),
                          child: Container(
                            padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 7),
                            decoration: BoxDecoration(
                              color: c.statusErr.withValues(alpha: c.isDark ? 0.16 : 0.10),
                              borderRadius: BorderRadius.circular(10),
                            ),
                            child: Text('断开', style: TextStyle(color: c.statusErr, fontSize: 12.5, fontWeight: FontWeight.w500)),
                          ),
                        ),
                      ],
                    ),
                  ),
                ),
                const SizedBox(height: 18),

                // Group 2.5: Tablet Phone-Size Verification Mode (ideal for Huawei HarmonyOS Tablet testing)
                _SettingsGroupCard(
                  title: '多端形态验证（平板 / 手机适配）',
                  child: _SwitchRow(
                    title: '平板手机画框模拟（390×844）',
                    subtitle: '在平板大屏上居中锁定手机竖屏视口，方便精准验证手机端排版（也可配合鸿蒙自由多窗使用）',
                    checked: prefs.tabletPhoneFramePreview,
                    onChanged: onSetTabletPhoneFramePreview,
                  ),
                ),
                const SizedBox(height: 18),

                // Group 3: Appearance & Reading
                _SettingsGroupCard(
                  title: '外观与阅读偏好',
                  child: Column(
                    children: [
                      _SegmentedRow<ThemeModePref>(
                        title: '界面主题',
                        options: ThemeModePref.values.map((e) => (e, e.label)).toList(),
                        selected: prefs.themeMode,
                        onSelect: onSetThemeMode,
                      ),
                      _indentDivider(c),
                      _SegmentedRow<ChatFontSize>(
                        title: '聊天字号',
                        options: ChatFontSize.values.map((e) => (e, e.label)).toList(),
                        selected: prefs.chatFontSize,
                        onSelect: onSetChatFontSize,
                      ),
                      _indentDivider(c),
                      _SwitchRow(
                        title: '默认折叠 AI 思考过程',
                        subtitle: '保持对话界面整洁，需要时手动展开',
                        checked: prefs.collapseThinkingByDefault,
                        onChanged: onSetCollapseThinking,
                      ),
                      _indentDivider(c),
                      _SwitchRow(
                        title: '默认折叠工具调用明细',
                        subtitle: '折叠文件读取、命令执行等步骤列表',
                        checked: prefs.collapseToolsByDefault,
                        onChanged: onSetCollapseTools,
                      ),
                    ],
                  ),
                ),
                const SizedBox(height: 18),

                // Group 3.5: Chat Telemetry Side Notch
                _SettingsGroupCard(
                  title: '聊天侧边数据刘海',
                  child: Column(
                    children: [
                      _SwitchRow(
                        title: '显示聊天侧边刘海',
                        subtitle: '实时显示当前会话上下文占用、首字延迟、生成速率与缓存命中率',
                        checked: prefs.chatNotchEnabled,
                        onChanged: onSetChatNotchEnabled,
                      ),
                      if (prefs.chatNotchEnabled) ...[
                        _indentDivider(c),
                        _SwitchRow(
                          title: '默认常驻展开',
                          subtitle: '开启时始终展开灵动刘海；关闭后默认收起为极窄边耳',
                          checked: prefs.chatNotchAlwaysVisible,
                          onChanged: onSetChatNotchAlwaysVisible,
                        ),
                        _indentDivider(c),
                        _SwitchRow(
                          title: '闲置自动淡化收起',
                          subtitle: '无操作一段时间后降低透明度贴边收起',
                          checked: prefs.chatNotchAutoHide,
                          onChanged: onSetChatNotchAutoHide,
                        ),
                        if (prefs.chatNotchAutoHide) ...[
                          _indentDivider(c),
                          _SegmentedRow<int>(
                            title: '闲置收起时长',
                            options: const [(5, '5秒'), (10, '10秒'), (20, '20秒')],
                            selected: prefs.chatNotchIdleSec,
                            onSelect: onSetChatNotchIdleSec,
                          ),
                        ],
                        _indentDivider(c),
                        _SegmentedRow<ChatNotchSide>(
                          title: '停靠侧边',
                          options: ChatNotchSide.values.map((e) => (e, e.label)).toList(),
                          selected: prefs.chatNotchSide,
                          onSelect: onSetChatNotchSide,
                        ),
                        _indentDivider(c),
                        _SegmentedRow<ChatNotchVertical>(
                          title: '上下位置',
                          options: ChatNotchVertical.values.map((e) => (e, e.label)).toList(),
                          selected: prefs.chatNotchVertical,
                          onSelect: onSetChatNotchVertical,
                        ),
                      ],
                    ],
                  ),
                ),
                const SizedBox(height: 18),

                // Group 4: Sending & Interaction
                _SettingsGroupCard(
                  title: '发送与交互开关',
                  child: Column(
                    children: [
                      _SegmentedRow<TargetMode>(
                        title: '默认发送目标',
                        options: const [
                          (TargetMode.continueChat, '续写'),
                          (TargetMode.current, '桌面当前'),
                          (TargetMode.newChat, '新建'),
                        ],
                        selected: prefs.defaultTargetMode,
                        onSelect: onSetDefaultTargetMode,
                      ),
                      _indentDivider(c),
                      _SwitchRow(
                        title: '回车键发送消息',
                        subtitle: '开启后按输入法回车直接发送；关闭时回车仅换行',
                        checked: prefs.enterToSend,
                        onChanged: onSetEnterToSend,
                      ),
                      _indentDivider(c),
                      _SwitchRow(
                        title: '任务完成通知弹窗',
                        subtitle: '电脑端任务执行完成后触发系统顶部通知与应用内弹窗',
                        checked: prefs.taskCompleteNotifyEnabled,
                        onChanged: onSetTaskCompleteNotify,
                      ),
                      _indentDivider(c),
                      _SwitchRow(
                        title: '消息发送震动反馈',
                        subtitle: '发送或切换状态时给予轻触觉反馈',
                        checked: prefs.hapticFeedbackEnabled,
                        onChanged: onSetHapticFeedback,
                      ),
                      _indentDivider(c),
                      _SwitchRow(
                        title: '聊天页保持屏幕常亮',
                        subtitle: '盯长任务输出时不自动息屏',
                        checked: prefs.keepScreenAwakeInChat,
                        onChanged: onSetKeepScreenAwake,
                      ),
                    ],
                  ),
                ),
                const SizedBox(height: 18),

                // Group 5: Connection & Maintenance
                _SettingsGroupCard(
                  title: '连接与维护',
                  child: Column(
                    children: [
                      _SwitchRow(
                        title: '局域网断线自动重连',
                        subtitle: '切回前台或 Wi-Fi 抖动时自动恢复 WebSocket',
                        checked: prefs.autoReconnectEnabled,
                        onChanged: onSetAutoReconnect,
                      ),
                      _indentDivider(c),
                      _SegmentedRow<int>(
                        title: '监控自动刷新',
                        options: const [(0, '手动'), (15, '15秒'), (30, '30秒')],
                        selected: prefs.usageAutoRefreshSec,
                        onSelect: onSetUsageRefreshSec,
                      ),
                      _indentDivider(c),
                      InkWell(
                        onTap: onClearImageCache,
                        child: Padding(
                          padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 14),
                          child: Row(
                            mainAxisAlignment: MainAxisAlignment.spaceBetween,
                            children: [
                              Row(
                                children: [
                                  Icon(Icons.delete_outline_rounded, color: c.textSecondary, size: 18),
                                  const SizedBox(width: 8),
                                  Text(
                                    '清理本地图片缓存',
                                    style: TextStyle(color: c.textPrimary, fontSize: 14, fontWeight: FontWeight.w500),
                                  ),
                                ],
                              ),
                              Text(
                                state.imageCacheSizeLabel,
                                style: AgyPocketTheme.monoSmallStyle.copyWith(color: c.textMuted),
                              ),
                            ],
                          ),
                        ),
                      ),
                    ],
                  ),
                ),
              ],
            ),
          ),
        ],
      ),
    );
  }

  Widget _indentDivider(AgyPocketColors c) => Padding(
        padding: const EdgeInsets.only(left: 16),
        child: Divider(color: c.border, height: 1, thickness: 0.6),
      );
}

class _SettingsGroupCard extends StatelessWidget {
  const _SettingsGroupCard({required this.title, required this.child});
  final String title;
  final Widget child;

  @override
  Widget build(BuildContext context) {
    final c = AgyPocketColors.of(context);
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Padding(
          padding: const EdgeInsets.only(left: 4, bottom: 8),
          child: Text(title, style: TextStyle(color: c.textSecondary, fontSize: 13, fontWeight: FontWeight.w500)),
        ),
        Material(
          color: c.surface,
          shape: RoundedRectangleBorder(
            borderRadius: BorderRadius.circular(18),
            side: c.isDark ? BorderSide(color: c.border) : BorderSide.none,
          ),
          elevation: c.isDark ? 0 : 1,
          clipBehavior: Clip.antiAlias,
          child: child,
        ),
      ],
    );
  }
}

class _SegmentedRow<T> extends StatelessWidget {
  const _SegmentedRow({
    required this.title,
    required this.options,
    required this.selected,
    required this.onSelect,
  });

  final String title;
  final List<(T, String)> options;
  final T selected;
  final ValueChanged<T> onSelect;

  @override
  Widget build(BuildContext context) {
    final c = AgyPocketColors.of(context);
    return Padding(
      padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 12),
      child: Row(
        mainAxisAlignment: MainAxisAlignment.spaceBetween,
        children: [
          Flexible(
            child: Text(title, style: TextStyle(color: c.textPrimary, fontSize: 14, fontWeight: FontWeight.w500)),
          ),
          const SizedBox(width: 8),
          Container(
            padding: const EdgeInsets.all(2),
            decoration: BoxDecoration(color: c.surfaceRaised, borderRadius: BorderRadius.circular(10)),
            child: Row(
              mainAxisSize: MainAxisSize.min,
              children: options.map((opt) {
                final isSel = opt.$1 == selected;
                return GestureDetector(
                  onTap: () => onSelect(opt.$1),
                  child: Container(
                    padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 5),
                    decoration: BoxDecoration(
                      color: isSel ? c.surface : Colors.transparent,
                      borderRadius: BorderRadius.circular(8),
                    ),
                    child: Text(
                      opt.$2,
                      style: TextStyle(
                        color: isSel ? c.textPrimary : c.textMuted,
                        fontSize: 12,
                        fontWeight: isSel ? FontWeight.w600 : FontWeight.w500,
                      ),
                    ),
                  ),
                );
              }).toList(),
            ),
          ),
        ],
      ),
    );
  }
}

class _SwitchRow extends StatelessWidget {
  const _SwitchRow({
    required this.title,
    required this.subtitle,
    required this.checked,
    required this.onChanged,
  });

  final String title;
  final String subtitle;
  final bool checked;
  final ValueChanged<bool> onChanged;

  @override
  Widget build(BuildContext context) {
    final c = AgyPocketColors.of(context);
    return Padding(
      padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 8),
      child: Row(
        children: [
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(title, style: TextStyle(color: c.textPrimary, fontSize: 14, fontWeight: FontWeight.w500)),
                const SizedBox(height: 2),
                Text(subtitle, style: TextStyle(color: c.textMuted, fontSize: 11.5, height: 1.38)),
              ],
            ),
          ),
          const SizedBox(width: 10),
          Switch(
            value: checked,
            onChanged: onChanged,
            activeTrackColor: c.accent,
            activeThumbColor: Colors.white,
          ),
        ],
      ),
    );
  }
}
