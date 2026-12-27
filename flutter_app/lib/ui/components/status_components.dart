import 'package:flutter/material.dart';

import '../../core/models/models.dart';
import '../../theme/app_theme.dart';

enum StatusTone { ok, warn, err, muted }

class StatusDot extends StatelessWidget {
  const StatusDot({super.key, required this.tone, this.size = 7});
  final StatusTone tone;
  final double size;

  @override
  Widget build(BuildContext context) {
    final c = AgyPocketColors.of(context);
    final color = switch (tone) {
      StatusTone.ok => c.statusOk,
      StatusTone.warn => c.statusWarn,
      StatusTone.err => c.statusErr,
      StatusTone.muted => c.textMuted,
    };
    return Container(
      width: size,
      height: size,
      decoration: BoxDecoration(color: color, shape: BoxShape.circle),
    );
  }
}

class StatusPill extends StatelessWidget {
  const StatusPill({super.key, required this.tone, required this.label});
  final StatusTone tone;
  final String label;

  @override
  Widget build(BuildContext context) {
    final c = AgyPocketColors.of(context);
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 9, vertical: 4),
      decoration: BoxDecoration(
        color: c.surfaceRaised,
        borderRadius: BorderRadius.circular(999),
      ),
      child: Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          StatusDot(tone: tone, size: 6),
          const SizedBox(width: 6),
          Text(
            label,
            style: TextStyle(
              color: c.textSecondary,
              fontSize: 11.5,
              fontWeight: FontWeight.w500,
            ),
          ),
        ],
      ),
    );
  }
}

class BrandMark extends StatelessWidget {
  const BrandMark({super.key, this.size = 32});
  final double size;

  @override
  Widget build(BuildContext context) {
    final c = AgyPocketColors.of(context);
    final tileBg = c.isDark ? c.surfaceRaised : const Color(0xFF111317);
    final iconTint = c.isDark ? c.accent : const Color(0xFF2DD4BF);
    final corner = size >= 40 ? 14.0 : 10.0;
    return Container(
      width: size,
      height: size,
      decoration: BoxDecoration(
        color: tileBg,
        borderRadius: BorderRadius.circular(corner),
      ),
      alignment: Alignment.center,
      child: Icon(Icons.smartphone_rounded, color: iconTint, size: size * 0.54),
    );
  }
}

class TopBarActionButton extends StatelessWidget {
  const TopBarActionButton({
    super.key,
    required this.icon,
    required this.tooltip,
    required this.onPressed,
    this.active = false,
    this.enabled = true,
    this.tint,
  });

  final IconData icon;
  final String tooltip;
  final VoidCallback onPressed;
  final bool active;
  final bool enabled;
  final Color? tint;

  @override
  Widget build(BuildContext context) {
    final c = AgyPocketColors.of(context);
    final bgColor = (active && enabled) ? c.accentSoft : Colors.transparent;
    final fgColor = !enabled
        ? c.textMuted.withValues(alpha: 0.36)
        : (tint ?? (active ? c.accent : c.textPrimary.withValues(alpha: 0.78)));

    return Tooltip(
      message: tooltip,
      child: Material(
        color: bgColor,
        shape: const CircleBorder(),
        clipBehavior: Clip.antiAlias,
        child: InkWell(
          onTap: enabled ? onPressed : null,
          child: SizedBox(
            width: 40,
            height: 40,
            child: Icon(icon, color: fgColor, size: 20),
          ),
        ),
      ),
    );
  }
}

class DeliveryStatusChip extends StatelessWidget {
  const DeliveryStatusChip({super.key, required this.item});
  final DeliveryItem item;

  @override
  Widget build(BuildContext context) {
    final c = AgyPocketColors.of(context);
    final posSuffix = item.queuePosition > 0 ? '（第 ${item.queuePosition} 位）' : '';
    late final Color color;
    late final IconData icon;
    late final String label;

    switch (item.status) {
      case 'queued':
        color = c.statusWarn;
        icon = Icons.schedule_rounded;
        if (item.waitReason == 'desktop_busy') {
          label = '电脑任务执行中，已排队$posSuffix，完成后自动发送';
        } else if (item.waitReason == 'manual_approval') {
          label = '已入队$posSuffix，等待电脑端确认注入';
        } else if (item.continuationMode == 'relay') {
          label = '已入队$posSuffix，等待开启接力续写';
        } else {
          label = '已入队$posSuffix，等待电脑侧边栏发送';
        }
        break;
      case 'dispatching':
        color = c.statusWarn;
        icon = Icons.schedule_rounded;
        label = '正在送入电脑对话';
        break;
      case 'delivered':
        color = c.statusOk;
        icon = Icons.check_rounded;
        label = item.continuationMode == 'relay' ? '已送达（接力续写会话）' : '已送达电脑对话';
        break;
      case 'failed':
        color = c.statusErr;
        icon = Icons.error_outline_rounded;
        label = '送达失败：${item.error.isNotEmpty ? item.error : "未知错误"}';
        break;
      case 'cancelled':
        color = c.statusErr;
        icon = Icons.error_outline_rounded;
        label = '已在电脑端取消';
        break;
      default:
        color = c.textSecondary;
        icon = Icons.schedule_rounded;
        label = item.status;
    }

    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 5),
      decoration: BoxDecoration(
        color: color.withValues(alpha: c.isDark ? 0.14 : 0.10),
        borderRadius: BorderRadius.circular(999),
      ),
      child: Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          Icon(icon, color: color, size: 13),
          const SizedBox(width: 5),
          Flexible(
            child: Text(
              label,
              style: TextStyle(color: color, fontSize: 11.5, fontWeight: FontWeight.w500),
              maxLines: 2,
              overflow: TextOverflow.ellipsis,
            ),
          ),
        ],
      ),
    );
  }
}

String formatRelativeTime(String iso) {
  if (iso.trim().isEmpty) return '';
  final dt = DateTime.tryParse(iso);
  if (dt == null) return '';
  final diff = DateTime.now().difference(dt.toLocal());
  if (diff.inSeconds < 60) return '刚刚';
  if (diff.inMinutes < 60) return '${diff.inMinutes}m';
  if (diff.inHours < 24) return '${diff.inHours}h';
  final local = dt.toLocal();
  return '${local.month}/${local.day}';
}

String formatShortPath(List<String> paths) {
  if (paths.isEmpty) return '本地对话记录';
  final first = paths.first.replaceAll('\\', '/');
  final parts = first.split('/').where((s) => s.isNotEmpty).toList();
  return parts.length >= 2 ? '${parts[parts.length - 2]}/${parts.last}' : first;
}
