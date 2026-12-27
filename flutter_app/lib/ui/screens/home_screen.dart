import 'package:flutter/material.dart';

import '../../core/models/models.dart';
import '../../state/agy_pocket_controller.dart';
import '../../theme/app_theme.dart';
import '../components/status_components.dart';

const _projectAvatarColors = [
  Color(0xFF0D9488),
  Color(0xFF2563EB),
  Color(0xFF7C3AED),
  Color(0xFFD97706),
  Color(0xFF059669),
  Color(0xFFDB2777),
];

Color _avatarColorFor(String name) => _projectAvatarColors[name.hashCode.abs() % _projectAvatarColors.length];

String _avatarAbbrevFor(String name) {
  final clean = name.trim();
  if (clean.isEmpty) return 'AG';
  if (clean.codeUnitAt(0) > 127) return clean.substring(0, 1);
  final parts = clean.split(RegExp(r'[-_\s.]+')).where((p) => p.isNotEmpty).toList();
  if (parts.length >= 2) return '${parts[0][0]}${parts[1][0]}'.toUpperCase();
  return clean.substring(0, clean.length >= 2 ? 2 : 1).toUpperCase();
}

class HomeScreen extends StatelessWidget {
  const HomeScreen({
    super.key,
    required this.state,
    required this.onRefresh,
    required this.onOpenLiveConversation,
    required this.onOpenProject,
    required this.onSearchQueryChange,
  });

  final AgyPocketUiState state;
  final Future<void> Function() onRefresh;
  final void Function(String convId) onOpenLiveConversation;
  final void Function(String projectId) onOpenProject;
  final ValueChanged<String> onSearchQueryChange;

  @override
  Widget build(BuildContext context) {
    final c = AgyPocketColors.of(context);

    final activeBannerConv = state.conversations.where((x) => x.id == state.activeDesktopConvId).firstOrNull ??
        state.conversations.where((x) => x.runState == 'RUN_STATE_RUNNING').firstOrNull;

    final runningProjectIds = state.conversations
        .where((x) => x.runState == 'RUN_STATE_RUNNING')
        .map((x) => x.projectId)
        .toSet();

    final latestConvByProject = <String, ConversationItem>{};
    for (final conv in state.conversations) {
      latestConvByProject.putIfAbsent(conv.projectId, () => conv);
    }

    final q = state.projectSearchQuery.trim().toLowerCase();
    final filteredProjects = q.isEmpty
        ? state.projects
        : state.projects.where((p) {
            if (p.name.toLowerCase().contains(q)) return true;
            if (p.workspacePaths.any((wp) => wp.toLowerCase().contains(q))) return true;
            return state.conversations.any(
              (conv) =>
                  conv.projectId == p.id &&
                  (conv.title.toLowerCase().contains(q) || conv.summary.toLowerCase().contains(q)),
            );
          }).toList();

    final runningProjects = filteredProjects.where((p) => runningProjectIds.contains(p.id)).toList();
    final recentProjects = filteredProjects.where((p) => !runningProjectIds.contains(p.id)).toList();

    return Container(
      color: c.bg,
      child: Column(
        children: [
          Padding(
            padding: EdgeInsets.fromLTRB(20, MediaQuery.of(context).padding.top + 12, 12, 8),
            child: Row(
              children: [
                Text(
                  '消息',
                  style: TextStyle(
                    color: c.textPrimary,
                    fontSize: 23,
                    fontWeight: FontWeight.w600,
                    letterSpacing: -0.3,
                  ),
                ),
                const SizedBox(width: 10),
                StatusPill(
                  tone: state.wsConnected ? StatusTone.ok : StatusTone.err,
                  label: state.statusLabel,
                ),
                const Spacer(),
                TopBarActionButton(
                  icon: Icons.refresh_rounded,
                  tooltip: '刷新项目与对话',
                  onPressed: onRefresh,
                ),
              ],
            ),
          ),
          Expanded(
            child: RefreshIndicator(
              onRefresh: onRefresh,
              color: c.accent,
              child: ListView(
                padding: EdgeInsets.fromLTRB(16, 6, 16, MediaQuery.of(context).padding.bottom + 106),
                children: [
                  if (activeBannerConv != null) ...[
                    _LiveDesktopTelemetryBanner(
                      conv: activeBannerConv,
                      usageSnapshot: state.usageSnapshot,
                      fallbackContextPct: state.usageOverview?.session?.usedPct,
                      fallbackContextTokens: state.usageOverview?.session?.contextTokens,
                      fallbackLimitTokens: state.usageOverview?.session?.limitTokens,
                      onTap: () => onOpenLiveConversation(activeBannerConv.id),
                    ),
                    const SizedBox(height: 16),
                  ],
                  ProjectSearchField(
                    value: state.projectSearchQuery,
                    placeholder: '搜索项目、路径或子聊天',
                    onChanged: onSearchQueryChange,
                  ),
                  const SizedBox(height: 16),
                  if (filteredProjects.isEmpty)
                    Container(
                      padding: const EdgeInsets.symmetric(vertical: 44, horizontal: 16),
                      decoration: BoxDecoration(
                        color: c.surface,
                        borderRadius: BorderRadius.circular(18),
                        border: c.isDark ? Border.all(color: c.border) : null,
                      ),
                      child: Text(
                        state.projects.isEmpty ? '正在同步电脑端项目列表…' : '未找到匹配的项目或子聊天',
                        textAlign: TextAlign.center,
                        style: TextStyle(color: c.textMuted, fontSize: 14),
                      ),
                    )
                  else ...[
                    if (runningProjects.isNotEmpty) ...[
                      _ProjectGroupSection(
                        title: '运行中项目',
                        count: runningProjects.length,
                        highlightBorder: true,
                        projects: runningProjects,
                        runningProjectIds: runningProjectIds,
                        latestConvByProject: latestConvByProject,
                        onOpenProject: onOpenProject,
                      ),
                      const SizedBox(height: 16),
                    ],
                    if (recentProjects.isNotEmpty)
                      _ProjectGroupSection(
                        title: runningProjects.isNotEmpty ? '最近项目' : '项目列表',
                        count: recentProjects.length,
                        highlightBorder: false,
                        projects: recentProjects,
                        runningProjectIds: runningProjectIds,
                        latestConvByProject: latestConvByProject,
                        onOpenProject: onOpenProject,
                      ),
                  ],
                ],
              ),
            ),
          ),
        ],
      ),
    );
  }
}

class _LiveDesktopTelemetryBanner extends StatelessWidget {
  const _LiveDesktopTelemetryBanner({
    required this.conv,
    required this.usageSnapshot,
    required this.fallbackContextPct,
    required this.fallbackContextTokens,
    required this.fallbackLimitTokens,
    required this.onTap,
  });

  final ConversationItem conv;
  final UsageLiveSnapshot? usageSnapshot;
  final double? fallbackContextPct;
  final int? fallbackContextTokens;
  final int? fallbackLimitTokens;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final c = AgyPocketColors.of(context);
    final isRunning =
        conv.runState == 'RUN_STATE_RUNNING' || usageSnapshot?.activeConversation?.isRunning == true;
    final tag = isRunning
        ? '桌面实时态势 · ${conv.projectName.isNotEmpty ? conv.projectName : "本地项目"}'
        : '桌面当前活跃 · ${conv.projectName.isNotEmpty ? conv.projectName : "本地项目"}';
    final liveTps = usageSnapshot?.health.latestTps ?? usageSnapshot?.activeConversation?.latestTps;
    final ctxPct = usageSnapshot?.activeConversation?.usedPct ??
        usageSnapshot?.health.contextUsedPct ??
        fallbackContextPct;

    return Material(
      color: c.surface,
      shape: RoundedRectangleBorder(
        borderRadius: BorderRadius.circular(18),
        side: BorderSide(color: c.accentBorder),
      ),
      elevation: c.isDark ? 0 : 1.5,
      clipBehavior: Clip.antiAlias,
      child: InkWell(
        onTap: onTap,
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 14),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Row(
                children: [
                  StatusDot(tone: isRunning ? StatusTone.ok : StatusTone.warn, size: 7),
                  const SizedBox(width: 6),
                  Expanded(
                    child: Text(
                      tag,
                      style: TextStyle(color: c.accent, fontSize: 12, fontWeight: FontWeight.w600),
                      maxLines: 1,
                      overflow: TextOverflow.ellipsis,
                    ),
                  ),
                  if (liveTps != null && liveTps > 0)
                    Container(
                      padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 3),
                      decoration: BoxDecoration(
                        color: c.surfaceRaised,
                        borderRadius: BorderRadius.circular(999),
                      ),
                      child: Text(
                        '${liveTps.toStringAsFixed(1)} tok/s',
                        style: AgyPocketTheme.monoSmallStyle.copyWith(
                          color: c.textPrimary,
                          fontWeight: FontWeight.w500,
                        ),
                      ),
                    ),
                ],
              ),
              const SizedBox(height: 10),
              Row(
                children: [
                  Expanded(
                    child: Text(
                      conv.title.isNotEmpty ? conv.title : '未命名对话',
                      style: TextStyle(color: c.textPrimary, fontSize: 15.5, fontWeight: FontWeight.w600),
                      maxLines: 1,
                      overflow: TextOverflow.ellipsis,
                    ),
                  ),
                  const SizedBox(width: 8),
                  Text('直达', style: TextStyle(color: c.accent, fontSize: 12.5, fontWeight: FontWeight.w500)),
                  Icon(Icons.chevron_right_rounded, color: c.accent, size: 18),
                ],
              ),
              if (ctxPct != null) ...[
                const SizedBox(height: 10),
                Builder(builder: (_) {
                  final clamped = ctxPct.clamp(0.0, 100.0);
                  final barColor = clamped >= 82
                      ? c.statusErr
                      : clamped >= 65
                          ? c.statusWarn
                          : c.accent;
                  final ctxLabel = (fallbackContextTokens != null &&
                          fallbackLimitTokens != null &&
                          fallbackLimitTokens! > 0)
                      ? '上下文窗口 ${fallbackContextTokens! ~/ 1000}k / ${fallbackLimitTokens! ~/ 1000}k'
                      : '当前会话上下文占用';
                  return Column(
                    children: [
                      Row(
                        mainAxisAlignment: MainAxisAlignment.spaceBetween,
                        children: [
                          Text(ctxLabel, style: TextStyle(color: c.textMuted, fontSize: 11.5)),
                          Text(
                            '${clamped.toStringAsFixed(0)}%',
                            style: AgyPocketTheme.monoSmallStyle.copyWith(
                              color: barColor,
                              fontWeight: FontWeight.w600,
                            ),
                          ),
                        ],
                      ),
                      const SizedBox(height: 5),
                      ClipRRect(
                        borderRadius: BorderRadius.circular(999),
                        child: LinearProgressIndicator(
                          value: (clamped / 100.0).clamp(0.02, 1.0),
                          minHeight: 5,
                          backgroundColor: c.surfaceRaised,
                          valueColor: AlwaysStoppedAnimation(barColor),
                        ),
                      ),
                    ],
                  );
                }),
              ],
            ],
          ),
        ),
      ),
    );
  }
}

class _ProjectGroupSection extends StatelessWidget {
  const _ProjectGroupSection({
    required this.title,
    required this.count,
    required this.highlightBorder,
    required this.projects,
    required this.runningProjectIds,
    required this.latestConvByProject,
    required this.onOpenProject,
  });

  final String title;
  final int count;
  final bool highlightBorder;
  final List<ProjectItem> projects;
  final Set<String> runningProjectIds;
  final Map<String, ConversationItem> latestConvByProject;
  final void Function(String projectId) onOpenProject;

  @override
  Widget build(BuildContext context) {
    final c = AgyPocketColors.of(context);
    return Column(
      children: [
        Padding(
          padding: const EdgeInsets.symmetric(horizontal: 4),
          child: Row(
            mainAxisAlignment: MainAxisAlignment.spaceBetween,
            children: [
              Text(
                title,
                style: TextStyle(
                  color: highlightBorder ? c.accent : c.textSecondary,
                  fontSize: 13,
                  fontWeight: FontWeight.w500,
                ),
              ),
              Text('$count 个项目', style: TextStyle(color: c.textMuted, fontSize: 12)),
            ],
          ),
        ),
        const SizedBox(height: 8),
        Material(
          color: c.surface,
          shape: RoundedRectangleBorder(
            borderRadius: BorderRadius.circular(18),
            side: highlightBorder
                ? BorderSide(color: c.accentBorder)
                : (c.isDark ? BorderSide(color: c.border) : BorderSide.none),
          ),
          elevation: c.isDark ? 0 : 1,
          clipBehavior: Clip.antiAlias,
          child: Column(
            children: [
              for (var i = 0; i < projects.length; i++) ...[
                _ImProjectRow(
                  project: projects[i],
                  latestConv: latestConvByProject[projects[i].id],
                  hasRunningTask: runningProjectIds.contains(projects[i].id),
                  onTap: () => onOpenProject(projects[i].id),
                ),
                if (i < projects.length - 1)
                  Padding(
                    padding: const EdgeInsets.only(left: 74),
                    child: Divider(color: c.border, height: 1, thickness: 0.6),
                  ),
              ],
            ],
          ),
        ),
      ],
    );
  }
}

class _ImProjectRow extends StatelessWidget {
  const _ImProjectRow({
    required this.project,
    required this.latestConv,
    required this.hasRunningTask,
    required this.onTap,
  });

  final ProjectItem project;
  final ConversationItem? latestConv;
  final bool hasRunningTask;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final c = AgyPocketColors.of(context);
    final avatarBg = _avatarColorFor(project.name);
    final previewLine = (latestConv != null && latestConv!.title.isNotEmpty)
        ? latestConv!.title
        : (latestConv != null && latestConv!.summary.isNotEmpty)
            ? latestConv!.summary
            : formatShortPath(project.workspacePaths);
    final timeIso = (latestConv != null && latestConv!.updateTime.isNotEmpty)
        ? latestConv!.updateTime
        : project.lastUpdateTime;
    final rel = formatRelativeTime(timeIso);

    return InkWell(
      onTap: onTap,
      child: Padding(
        padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 13),
        child: Row(
          children: [
            SizedBox(
              width: 44,
              height: 44,
              child: Stack(
                children: [
                  Container(
                    width: 44,
                    height: 44,
                    decoration: BoxDecoration(
                      color: avatarBg.withValues(alpha: c.isDark ? 0.85 : 0.92),
                      borderRadius: BorderRadius.circular(13),
                    ),
                    alignment: Alignment.center,
                    child: Text(
                      _avatarAbbrevFor(project.name),
                      style: const TextStyle(color: Colors.white, fontSize: 14, fontWeight: FontWeight.w600),
                    ),
                  ),
                  if (hasRunningTask)
                    Positioned(
                      right: 0,
                      bottom: 0,
                      child: Container(
                        width: 12,
                        height: 12,
                        decoration: BoxDecoration(
                          color: c.statusOk,
                          shape: BoxShape.circle,
                          border: Border.all(color: c.surface, width: 2),
                        ),
                      ),
                    ),
                ],
              ),
            ),
            const SizedBox(width: 14),
            Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Row(
                    children: [
                      Flexible(
                        child: Text(
                          project.name,
                          style: TextStyle(color: c.textPrimary, fontSize: 15.5, fontWeight: FontWeight.w600),
                          maxLines: 1,
                          overflow: TextOverflow.ellipsis,
                        ),
                      ),
                      const SizedBox(width: 6),
                      Container(
                        padding: const EdgeInsets.symmetric(horizontal: 6, vertical: 1),
                        decoration: BoxDecoration(
                          color: c.surfaceRaised,
                          borderRadius: BorderRadius.circular(6),
                        ),
                        child: Text(
                          '${project.count}',
                          style: TextStyle(color: c.textMuted, fontSize: 11, fontWeight: FontWeight.w500),
                        ),
                      ),
                      const Spacer(),
                      if (rel.isNotEmpty) Text(rel, style: TextStyle(color: c.textMuted, fontSize: 12)),
                    ],
                  ),
                  const SizedBox(height: 4),
                  Row(
                    children: [
                      if (hasRunningTask) ...[
                        Text(
                          '[运行中]',
                          style: TextStyle(color: c.statusOk, fontSize: 12.5, fontWeight: FontWeight.w500),
                        ),
                        const SizedBox(width: 6),
                      ],
                      Expanded(
                        child: Text(
                          previewLine,
                          style: TextStyle(color: c.textSecondary, fontSize: 13),
                          maxLines: 1,
                          overflow: TextOverflow.ellipsis,
                        ),
                      ),
                    ],
                  ),
                ],
              ),
            ),
            const SizedBox(width: 8),
            Icon(Icons.chevron_right_rounded, color: c.textMuted.withValues(alpha: 0.65), size: 18),
          ],
        ),
      ),
    );
  }
}

class ProjectSearchField extends StatefulWidget {
  const ProjectSearchField({
    super.key,
    required this.value,
    required this.placeholder,
    required this.onChanged,
  });

  final String value;
  final String placeholder;
  final ValueChanged<String> onChanged;

  @override
  State<ProjectSearchField> createState() => _ProjectSearchFieldState();
}

class _ProjectSearchFieldState extends State<ProjectSearchField> {
  late final TextEditingController _ctrl;

  @override
  void initState() {
    super.initState();
    _ctrl = TextEditingController(text: widget.value);
  }

  @override
  void didUpdateWidget(covariant ProjectSearchField oldWidget) {
    super.didUpdateWidget(oldWidget);
    if (_ctrl.text != widget.value) {
      _ctrl.value = TextEditingValue(
        text: widget.value,
        selection: TextSelection.collapsed(offset: widget.value.length),
      );
    }
  }

  @override
  void dispose() {
    _ctrl.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final c = AgyPocketColors.of(context);
    return Container(
      height: 44,
      padding: const EdgeInsets.symmetric(horizontal: 14),
      decoration: BoxDecoration(
        color: c.surfaceRaised,
        borderRadius: BorderRadius.circular(14),
      ),
      child: Row(
        children: [
          Icon(Icons.search_rounded, color: c.textMuted, size: 18),
          const SizedBox(width: 10),
          Expanded(
            child: TextField(
              controller: _ctrl,
              onChanged: widget.onChanged,
              style: TextStyle(color: c.textPrimary, fontSize: 14),
              decoration: InputDecoration(
                border: InputBorder.none,
                isDense: true,
                hintText: widget.placeholder,
                hintStyle: TextStyle(color: c.textMuted, fontSize: 14),
              ),
            ),
          ),
          if (widget.value.isNotEmpty)
            GestureDetector(
              onTap: () => widget.onChanged(''),
              child: Icon(Icons.close_rounded, color: c.textMuted, size: 18),
            ),
        ],
      ),
    );
  }
}
