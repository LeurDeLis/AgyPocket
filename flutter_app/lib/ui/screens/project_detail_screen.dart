import 'package:flutter/material.dart';

import '../../core/models/models.dart';
import '../../state/agy_pocket_controller.dart';
import '../../theme/app_theme.dart';
import '../components/status_components.dart';
import 'home_screen.dart';

class ProjectDetailScreen extends StatelessWidget {
  const ProjectDetailScreen({
    super.key,
    required this.state,
    required this.onBack,
    required this.onRefresh,
    required this.onSearchQueryChange,
    required this.onOpenConversation,
    required this.onNewChatClick,
  });

  final AgyPocketUiState state;
  final VoidCallback onBack;
  final Future<void> Function() onRefresh;
  final ValueChanged<String> onSearchQueryChange;
  final void Function(String convId) onOpenConversation;
  final VoidCallback onNewChatClick;

  @override
  Widget build(BuildContext context) {
    final c = AgyPocketColors.of(context);
    final project = state.activeProject;
    final q = state.projectConvSearchQuery.trim().toLowerCase();
    final convs = state.conversations.where((conv) {
      if (conv.projectId != state.activeProjectId) return false;
      if (q.isEmpty) return true;
      return conv.title.toLowerCase().contains(q) || conv.summary.toLowerCase().contains(q);
    }).toList();

    return PopScope(
      canPop: false,
      onPopInvokedWithResult: (didPop, _) {
        if (!didPop) onBack();
      },
      child: Scaffold(
        backgroundColor: c.bg,
        body: Column(
          children: [
            Padding(
              padding: EdgeInsets.fromLTRB(8, MediaQuery.of(context).padding.top + 8, 16, 8),
              child: Row(
                children: [
                  TopBarActionButton(
                    icon: Icons.arrow_back_rounded,
                    tooltip: '返回项目列表',
                    onPressed: onBack,
                  ),
                  const SizedBox(width: 4),
                  Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(
                          project?.name ?? '项目对话',
                          style: TextStyle(color: c.textPrimary, fontSize: 18, fontWeight: FontWeight.w600),
                          maxLines: 1,
                          overflow: TextOverflow.ellipsis,
                        ),
                        Text(
                          '${convs.length} 个对话 · ${formatShortPath(project?.workspacePaths ?? const [])}',
                          style: TextStyle(color: c.textMuted, fontSize: 12),
                          maxLines: 1,
                          overflow: TextOverflow.ellipsis,
                        ),
                      ],
                    ),
                  ),
                  TopBarActionButton(
                    icon: Icons.refresh_rounded,
                    tooltip: '刷新对话',
                    onPressed: onRefresh,
                  ),
                  const SizedBox(width: 4),
                  InkWell(
                    onTap: onNewChatClick,
                    borderRadius: BorderRadius.circular(999),
                    child: Container(
                      height: 34,
                      padding: const EdgeInsets.symmetric(horizontal: 12),
                      decoration: BoxDecoration(
                        color: c.btnPrimaryBg,
                        borderRadius: BorderRadius.circular(999),
                      ),
                      child: Row(
                        mainAxisSize: MainAxisSize.min,
                        children: [
                          Icon(Icons.add_rounded, color: c.btnPrimaryFg, size: 16),
                          const SizedBox(width: 4),
                          Text(
                            '新建',
                            style: TextStyle(color: c.btnPrimaryFg, fontSize: 13, fontWeight: FontWeight.w500),
                          ),
                        ],
                      ),
                    ),
                  ),
                ],
              ),
            ),
            Expanded(
              child: RefreshIndicator(
                onRefresh: onRefresh,
                color: c.accent,
                child: ListView(
                  padding: EdgeInsets.fromLTRB(16, 8, 16, MediaQuery.of(context).padding.bottom + 28),
                  children: [
                    ProjectSearchField(
                      value: state.projectConvSearchQuery,
                      placeholder: '搜索该项目内的对话',
                      onChanged: onSearchQueryChange,
                    ),
                    const SizedBox(height: 14),
                    Material(
                      color: c.surface,
                      shape: RoundedRectangleBorder(
                        borderRadius: BorderRadius.circular(16),
                        side: c.isDark ? BorderSide(color: c.border) : BorderSide.none,
                      ),
                      elevation: c.isDark ? 0 : 1,
                      clipBehavior: Clip.antiAlias,
                      child: convs.isEmpty
                          ? Padding(
                              padding: const EdgeInsets.symmetric(vertical: 40, horizontal: 20),
                              child: Text(
                                state.projectConvSearchQuery.trim().isEmpty
                                    ? '该项目下暂无对话记录，点击右上角「新建」即可开始'
                                    : '未找到匹配的对话记录',
                                textAlign: TextAlign.center,
                                style: TextStyle(color: c.textMuted, fontSize: 14),
                              ),
                            )
                          : Column(
                              children: [
                                for (var i = 0; i < convs.length; i++) ...[
                                  _ProjectConvRow(
                                    conv: convs[i],
                                    isDesktopActive: convs[i].id == state.activeDesktopConvId,
                                    onTap: () => onOpenConversation(convs[i].id),
                                  ),
                                  if (i < convs.length - 1)
                                    Padding(
                                      padding: const EdgeInsets.only(left: 48),
                                      child: Divider(color: c.border, height: 1, thickness: 0.6),
                                    ),
                                ],
                              ],
                            ),
                    ),
                  ],
                ),
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class _ProjectConvRow extends StatelessWidget {
  const _ProjectConvRow({
    required this.conv,
    required this.isDesktopActive,
    required this.onTap,
  });

  final ConversationItem conv;
  final bool isDesktopActive;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final c = AgyPocketColors.of(context);
    final timeLabel = formatRelativeTime(conv.updateTime);
    final showMeta = isDesktopActive || conv.runState == 'RUN_STATE_RUNNING' || conv.pinned;

    return InkWell(
      onTap: onTap,
      child: Padding(
        padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 14),
        child: Row(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Padding(
              padding: const EdgeInsets.only(top: 3),
              child: Icon(
                Icons.chat_bubble_outline_rounded,
                color: isDesktopActive ? c.accent : c.textMuted,
                size: 18,
              ),
            ),
            const SizedBox(width: 12),
            Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Row(
                    children: [
                      Expanded(
                        child: Text(
                          conv.title,
                          style: TextStyle(color: c.textPrimary, fontSize: 15, fontWeight: FontWeight.w500),
                          maxLines: 1,
                          overflow: TextOverflow.ellipsis,
                        ),
                      ),
                      if (timeLabel.isNotEmpty) ...[
                        const SizedBox(width: 10),
                        Text(timeLabel, style: TextStyle(color: c.textMuted, fontSize: 12)),
                      ],
                    ],
                  ),
                  if (conv.summary.isNotEmpty && conv.summary != conv.title) ...[
                    const SizedBox(height: 4),
                    Text(
                      conv.summary,
                      style: TextStyle(color: c.textSecondary, fontSize: 13, height: 1.45),
                      maxLines: 2,
                      overflow: TextOverflow.ellipsis,
                    ),
                  ],
                  if (showMeta) ...[
                    const SizedBox(height: 6),
                    Wrap(
                      spacing: 8,
                      crossAxisAlignment: WrapCrossAlignment.center,
                      children: [
                        if (isDesktopActive)
                          Container(
                            padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 2),
                            decoration: BoxDecoration(
                              color: c.accentSoft,
                              borderRadius: BorderRadius.circular(999),
                            ),
                            child: Text(
                              '桌面当前会话',
                              style: TextStyle(color: c.accent, fontSize: 11, fontWeight: FontWeight.w500),
                            ),
                          ),
                        if (conv.runState == 'RUN_STATE_RUNNING')
                          Row(
                            mainAxisSize: MainAxisSize.min,
                            children: [
                              const StatusDot(tone: StatusTone.ok, size: 6),
                              const SizedBox(width: 4),
                              Text(
                                '运行中',
                                style: TextStyle(color: c.statusOk, fontSize: 11.5, fontWeight: FontWeight.w500),
                              ),
                            ],
                          ),
                        if (conv.pinned)
                          Row(
                            mainAxisSize: MainAxisSize.min,
                            children: [
                              Icon(Icons.push_pin_outlined, color: c.textMuted, size: 12),
                              const SizedBox(width: 3),
                              Text('置顶', style: TextStyle(color: c.textMuted, fontSize: 11)),
                            ],
                          ),
                      ],
                    ),
                  ],
                ],
              ),
            ),
            const SizedBox(width: 8),
            Padding(
              padding: const EdgeInsets.only(top: 2),
              child: Icon(Icons.chevron_right_rounded, color: c.textMuted.withValues(alpha: 0.7), size: 19),
            ),
          ],
        ),
      ),
    );
  }
}
