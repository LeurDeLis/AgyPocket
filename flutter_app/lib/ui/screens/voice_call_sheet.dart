import 'package:flutter/material.dart';

import '../../core/voice/voice_client.dart';
import '../../theme/app_theme.dart';
import '../components/status_components.dart';

/// Combined Phone-Style Full-Duplex Voice Call Panel & Protocol Diagnostic Sheet.
class VoiceCallSheet extends StatelessWidget {
  const VoiceCallSheet({
    super.key,
    required this.voiceState,
    required this.desktopHost,
    required this.onDismiss,
    required this.onStartCall,
    required this.onEndCall,
    required this.onToggleMute,
    required this.onToggleSpeaker,
    required this.onBargeIn,
    required this.onTestPipeline,
    required this.onSendViaVoiceRoute,
  });

  final VoiceClientUiState voiceState;
  final String desktopHost;
  final VoidCallback onDismiss;
  final VoidCallback onStartCall;
  final VoidCallback onEndCall;
  final VoidCallback onToggleMute;
  final VoidCallback onToggleSpeaker;
  final VoidCallback onBargeIn;
  final VoidCallback onTestPipeline;
  final VoidCallback onSendViaVoiceRoute;

  String _formatDuration(int sec) {
    final m = (sec ~/ 60).toString().padLeft(2, '0');
    final s = (sec % 60).toString().padLeft(2, '0');
    return '$m:$s';
  }

  @override
  Widget build(BuildContext context) {
    final c = AgyPocketColors.of(context);
    final inCall = voiceState.isInPhoneCall;

    return Material(
      color: Colors.black.withValues(alpha: 0.45),
      child: Align(
        alignment: Alignment.bottomCenter,
        child: Container(
          constraints: BoxConstraints(maxHeight: MediaQuery.of(context).size.height * 0.86),
          decoration: BoxDecoration(
            color: c.surface,
            borderRadius: const BorderRadius.vertical(top: Radius.circular(22)),
          ),
          child: SafeArea(
            top: false,
            child: Column(
              mainAxisSize: MainAxisSize.min,
              children: [
                const SizedBox(height: 10),
                Container(
                  width: 36,
                  height: 4,
                  decoration: BoxDecoration(color: c.borderStrong, borderRadius: BorderRadius.circular(999)),
                ),
                Padding(
                  padding: const EdgeInsets.fromLTRB(20, 8, 12, 8),
                  child: Row(
                    mainAxisAlignment: MainAxisAlignment.spaceBetween,
                    children: [
                      Expanded(
                        child: Row(
                          children: [
                            Flexible(
                              child: Text(
                                inCall ? '桌面语音通话中' : '语音实时控制与通话',
                                style: TextStyle(color: c.textPrimary, fontSize: 17, fontWeight: FontWeight.w600),
                                maxLines: 1,
                                overflow: TextOverflow.ellipsis,
                              ),
                            ),
                            if (inCall) ...[
                              const SizedBox(width: 8),
                              StatusPill(tone: StatusTone.ok, label: _formatDuration(voiceState.callDurationSec)),
                            ],
                          ],
                        ),
                      ),
                      TopBarActionButton(
                        icon: Icons.close_rounded,
                        tooltip: '关闭',
                        onPressed: onDismiss,
                      ),
                    ],
                  ),
                ),
                Flexible(
                  child: SingleChildScrollView(
                    padding: const EdgeInsets.fromLTRB(20, 4, 20, 20),
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.stretch,
                      children: [
                        // Phone-style Full-Duplex Call Card
                        Container(
                          padding: const EdgeInsets.all(18),
                          decoration: BoxDecoration(
                            color: inCall ? const Color(0xFF0E1722) : c.surfaceSubtle,
                            borderRadius: BorderRadius.circular(18),
                            border: Border.all(color: inCall ? c.accentBorder : c.border),
                          ),
                          child: Column(
                            children: [
                              Row(
                                crossAxisAlignment: CrossAxisAlignment.start,
                                children: [
                                  Expanded(
                                    child: Column(
                                      crossAxisAlignment: CrossAxisAlignment.start,
                                      children: [
                                        Text(
                                          inCall ? '正在与电脑端语音对话' : '电话模式 · 语音操控电脑',
                                          style: TextStyle(
                                            color: inCall ? Colors.white : c.textPrimary,
                                            fontSize: 15,
                                            fontWeight: FontWeight.w600,
                                          ),
                                        ),
                                        const SizedBox(height: 2),
                                        Text(
                                          inCall
                                              ? '${voiceState.engineName} · 已发 ${voiceState.framesSent} 帧'
                                              : '双端硬件 AEC 防自打断 · 16kHz PCM16 实时上行 ($desktopHost)',
                                          style: TextStyle(
                                            color: inCall ? const Color(0xFF94A3B8) : c.textMuted,
                                            fontSize: 11.5,
                                          ),
                                        ),
                                      ],
                                    ),
                                  ),
                                  const SizedBox(width: 10),
                                  Padding(
                                    padding: const EdgeInsets.only(top: 4),
                                    child: StatusDot(tone: inCall ? StatusTone.ok : StatusTone.muted, size: 9),
                                  ),
                                ],
                              ),
                              const SizedBox(height: 16),
                              // Live Mic Waveform Visualizer
                              SizedBox(
                                height: 34,
                                child: Row(
                                  mainAxisAlignment: MainAxisAlignment.center,
                                  children: List.generate(15, (idx) {
                                    final dist = (idx - 7).abs();
                                    final factor = (1.0 - dist * 0.11).clamp(0.2, 1.0);
                                    final h = inCall && !voiceState.isMuted
                                        ? (6 + voiceState.micLevel * 26 * factor).clamp(6.0, 32.0)
                                        : 6.0;
                                    return AnimatedContainer(
                                      duration: const Duration(milliseconds: 90),
                                      width: 4,
                                      height: h,
                                      margin: const EdgeInsets.symmetric(horizontal: 2.5),
                                      decoration: BoxDecoration(
                                        color: inCall
                                            ? (voiceState.isMuted ? const Color(0xFF64748B) : c.accent)
                                            : c.borderStrong,
                                        borderRadius: BorderRadius.circular(999),
                                      ),
                                    );
                                  }),
                                ),
                              ),
                              const SizedBox(height: 12),
                              if (inCall)
                                Wrap(
                                  spacing: 8,
                                  runSpacing: 6,
                                  alignment: WrapAlignment.center,
                                  children: [
                                    _CallTagChip(label: voiceState.aecEnabled ? '硬件 AEC 已激活' : '通话 AEC 路由'),
                                    _CallTagChip(
                                      label: voiceState.backgroundTaskActive ? '后台保活运行中' : '前台通话',
                                    ),
                                    _CallTagChip(label: '状态: ${voiceState.sessionState}'),
                                  ],
                                ),
                              const SizedBox(height: 16),
                              // Phone Call Control Buttons
                              Row(
                                mainAxisAlignment: MainAxisAlignment.spaceEvenly,
                                children: [
                                  if (inCall) ...[
                                    _CallCircleButton(
                                      icon: voiceState.isMuted ? Icons.mic_off_rounded : Icons.mic_rounded,
                                      label: voiceState.isMuted ? '已静音' : '静音',
                                      bg: voiceState.isMuted ? const Color(0xFF334155) : const Color(0xFF1E293B),
                                      fg: Colors.white,
                                      onTap: onToggleMute,
                                    ),
                                    _CallCircleButton(
                                      icon: Icons.front_hand_outlined,
                                      label: '打断',
                                      bg: const Color(0x33F59E0B),
                                      fg: const Color(0xFFFBBF24),
                                      onTap: onBargeIn,
                                    ),
                                    _CallCircleButton(
                                      icon: voiceState.isSpeakerOn
                                          ? Icons.volume_up_rounded
                                          : Icons.hearing_rounded,
                                      label: voiceState.isSpeakerOn ? '免提' : '听筒',
                                      bg: voiceState.isSpeakerOn ? c.accentSoft : const Color(0xFF1E293B),
                                      fg: voiceState.isSpeakerOn ? c.accent : Colors.white,
                                      onTap: onToggleSpeaker,
                                    ),
                                    _CallCircleButton(
                                      icon: Icons.call_end_rounded,
                                      label: '挂断',
                                      bg: const Color(0xFFDC2626),
                                      fg: Colors.white,
                                      onTap: onEndCall,
                                    ),
                                  ] else
                                    Expanded(
                                      child: SizedBox(
                                        height: 46,
                                        child: FilledButton.icon(
                                          onPressed: onStartCall,
                                          style: FilledButton.styleFrom(
                                            backgroundColor: c.statusOk,
                                            foregroundColor: Colors.white,
                                            shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(12)),
                                          ),
                                          icon: const Icon(Icons.call_rounded, size: 19),
                                          label: const Text(
                                            '拨通电脑端语音控制',
                                            style: TextStyle(fontSize: 14.5, fontWeight: FontWeight.w600),
                                          ),
                                        ),
                                      ),
                                    ),
                                ],
                              ),
                            ],
                          ),
                        ),
                        const SizedBox(height: 12),

                        // Registered Server Adapters
                        _InfoCard(
                          title: '已注册服务端适配器',
                          child: voiceState.capabilities == null
                              ? Text('连接电脑端后自动加载能力清单', style: TextStyle(color: c.textSecondary, fontSize: 13))
                              : Column(
                                  crossAxisAlignment: CrossAxisAlignment.start,
                                  children: [
                                    Text(
                                      '协议 ${voiceState.capabilities!.protocolVersion}',
                                      style: AgyPocketTheme.monoSmallStyle.copyWith(color: c.textMuted),
                                    ),
                                    for (final adapter in voiceState.capabilities!.providers) ...[
                                      Padding(
                                        padding: const EdgeInsets.symmetric(vertical: 6),
                                        child: Divider(color: c.border, height: 1, thickness: 0.5),
                                      ),
                                      Row(
                                        crossAxisAlignment: CrossAxisAlignment.start,
                                        children: [
                                          Expanded(
                                            child: Column(
                                              crossAxisAlignment: CrossAxisAlignment.start,
                                              children: [
                                                Text(
                                                  adapter.displayName,
                                                  style: TextStyle(
                                                    color: c.textPrimary,
                                                    fontSize: 13.5,
                                                    fontWeight: FontWeight.w500,
                                                  ),
                                                ),
                                                Text(
                                                  adapter.id,
                                                  style: AgyPocketTheme.monoSmallStyle.copyWith(color: c.textMuted),
                                                ),
                                              ],
                                            ),
                                          ),
                                          Container(
                                            padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 3),
                                            decoration: BoxDecoration(
                                              color: (adapter.status == 'active' ? c.statusOk : c.accent)
                                                  .withValues(alpha: 0.12),
                                              borderRadius: BorderRadius.circular(999),
                                            ),
                                            child: Text(
                                              adapter.status,
                                              style: TextStyle(
                                                color: adapter.status == 'active' ? c.statusOk : c.accent,
                                                fontSize: 11.5,
                                                fontWeight: FontWeight.w500,
                                              ),
                                            ),
                                          ),
                                        ],
                                      ),
                                    ],
                                  ],
                                ),
                        ),
                        const SizedBox(height: 12),

                        // Diagnostic Controls
                        _InfoCard(
                          title: '预留信令联调',
                          child: Column(
                            crossAxisAlignment: CrossAxisAlignment.start,
                            children: [
                              Text(
                                '测试会话握手、PCM16 探测帧上行、Barge-in 语音打断与会话关闭全链路。',
                                style: TextStyle(color: c.textSecondary, fontSize: 13, height: 1.45),
                              ),
                              const SizedBox(height: 10),
                              Wrap(
                                spacing: 8,
                                runSpacing: 8,
                                children: [
                                  FilledButton(
                                    onPressed: onTestPipeline,
                                    style: FilledButton.styleFrom(
                                      backgroundColor: c.btnPrimaryBg,
                                      foregroundColor: c.btnPrimaryFg,
                                      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(10)),
                                    ),
                                    child: const Text('测试预留语音信令', style: TextStyle(fontSize: 13)),
                                  ),
                                  FilledButton(
                                    onPressed: onSendViaVoiceRoute,
                                    style: FilledButton.styleFrom(
                                      backgroundColor: c.surfaceRaised,
                                      foregroundColor: c.textPrimary,
                                      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(10)),
                                    ),
                                    child: const Text('经语音路由发送当前输入', style: TextStyle(fontSize: 13)),
                                  ),
                                ],
                              ),
                            ],
                          ),
                        ),
                        const SizedBox(height: 12),

                        // Logs Console
                        Container(
                          constraints: const BoxConstraints(minHeight: 96, maxHeight: 160),
                          padding: const EdgeInsets.all(14),
                          decoration: BoxDecoration(
                            color: c.codeBg,
                            borderRadius: BorderRadius.circular(12),
                          ),
                          child: SingleChildScrollView(
                            reverse: true,
                            child: Text(
                              voiceState.logs.join('\n'),
                              style: AgyPocketTheme.monoSmallStyle.copyWith(color: c.codeText, height: 1.5),
                            ),
                          ),
                        ),
                      ],
                    ),
                  ),
                ),
              ],
            ),
          ),
        ),
      ),
    );
  }
}

class _CallTagChip extends StatelessWidget {
  const _CallTagChip({required this.label});
  final String label;

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 3),
      decoration: BoxDecoration(
        color: const Color(0x1FFFFFFF),
        borderRadius: BorderRadius.circular(999),
      ),
      child: Text(label, style: const TextStyle(color: Color(0xFFCBD5E1), fontSize: 10.5)),
    );
  }
}

class _CallCircleButton extends StatelessWidget {
  const _CallCircleButton({
    required this.icon,
    required this.label,
    required this.bg,
    required this.fg,
    required this.onTap,
  });

  final IconData icon;
  final String label;
  final Color bg;
  final Color fg;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    return Column(
      mainAxisSize: MainAxisSize.min,
      children: [
        Material(
          color: bg,
          shape: const CircleBorder(),
          clipBehavior: Clip.antiAlias,
          child: InkWell(
            onTap: onTap,
            child: SizedBox(width: 48, height: 48, child: Icon(icon, color: fg, size: 22)),
          ),
        ),
        const SizedBox(height: 5),
        Text(label, style: const TextStyle(color: Color(0xFFCBD5E1), fontSize: 11)),
      ],
    );
  }
}

class _InfoCard extends StatelessWidget {
  const _InfoCard({required this.title, required this.child});
  final String title;
  final Widget child;

  @override
  Widget build(BuildContext context) {
    final c = AgyPocketColors.of(context);
    return Container(
      padding: const EdgeInsets.all(16),
      decoration: BoxDecoration(color: c.surfaceSubtle, borderRadius: BorderRadius.circular(14)),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(title, style: TextStyle(color: c.textPrimary, fontSize: 14, fontWeight: FontWeight.w600)),
          const SizedBox(height: 6),
          child,
        ],
      ),
    );
  }
}
