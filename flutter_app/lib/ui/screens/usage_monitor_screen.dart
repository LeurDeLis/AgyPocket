import 'dart:math' as math;

import 'package:flutter/material.dart';

import '../../core/models/models.dart';
import '../../state/agy_pocket_controller.dart';
import '../../theme/app_theme.dart';
import '../components/status_components.dart';

const _segmentColors = [
  Color(0xFF0D9488),
  Color(0xFF3B82F6),
  Color(0xFF8B5CF6),
  Color(0xFFF59E0B),
  Color(0xFFEC4899),
];

class UsageMonitorScreen extends StatefulWidget {
  const UsageMonitorScreen({
    super.key,
    required this.state,
    required this.onRefresh,
    required this.onSelectRange,
    required this.onToggleModule,
    required this.onOpenWorkspaceProject,
  });

  final AgyPocketUiState state;
  final Future<void> Function() onRefresh;
  final ValueChanged<String> onSelectRange;
  final ValueChanged<MonitorModule> onToggleModule;
  final void Function(String workspaceName, String workspacePath) onOpenWorkspaceProject;

  @override
  State<UsageMonitorScreen> createState() => _UsageMonitorScreenState();
}

class _UsageMonitorScreenState extends State<UsageMonitorScreen> {
  bool _showCustomizer = false;
  String _selectedPoolKey = '';
  bool _contextExpanded = false;
  String _chartMode = 'trend';
  String _selectedDate = '';
  String _rankMode = 'models';

  @override
  Widget build(BuildContext context) {
    final c = AgyPocketColors.of(context);
    final state = widget.state;
    final overview = state.usageOverview;
    final visible = state.preferences.visibleMonitorModules;

    final sourceHint = overview == null && state.isLoadingUsage
        ? '正在读取电脑端用量账本…'
        : (overview?.installed == true ? '数据源 · usage-monitor 本地账本' : '基础桥接视图');

    return Container(
      color: c.bg,
      child: Column(
        children: [
          Padding(
            padding: EdgeInsets.fromLTRB(20, MediaQuery.of(context).padding.top + 12, 12, 8),
            child: Row(
              children: [
                Expanded(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(
                        '监控态势',
                        style: TextStyle(
                          color: c.textPrimary,
                          fontSize: 23,
                          fontWeight: FontWeight.w600,
                          letterSpacing: -0.3,
                        ),
                      ),
                      Text(sourceHint, style: TextStyle(color: c.textMuted, fontSize: 12)),
                    ],
                  ),
                ),
                InkWell(
                  onTap: () => setState(() => _showCustomizer = !_showCustomizer),
                  borderRadius: BorderRadius.circular(999),
                  child: Container(
                    padding: const EdgeInsets.symmetric(horizontal: 11, vertical: 6),
                    decoration: BoxDecoration(
                      color: _showCustomizer ? c.accentSoft : c.surfaceRaised,
                      borderRadius: BorderRadius.circular(999),
                    ),
                    child: Row(
                      mainAxisSize: MainAxisSize.min,
                      children: [
                        Icon(
                          Icons.tune_rounded,
                          size: 15,
                          color: _showCustomizer ? c.accent : c.textSecondary,
                        ),
                        const SizedBox(width: 4),
                        Text(
                          _showCustomizer ? '完成' : '模块',
                          style: TextStyle(
                            color: _showCustomizer ? c.accent : c.textSecondary,
                            fontSize: 12,
                            fontWeight: FontWeight.w500,
                          ),
                        ),
                      ],
                    ),
                  ),
                ),
                const SizedBox(width: 4),
                TopBarActionButton(
                  icon: Icons.refresh_rounded,
                  tooltip: '刷新监控数据',
                  onPressed: widget.onRefresh,
                ),
              ],
            ),
          ),
          Expanded(
            child: RefreshIndicator(
              onRefresh: widget.onRefresh,
              color: c.accent,
              child: ListView(
                padding: EdgeInsets.fromLTRB(16, 6, 16, MediaQuery.of(context).padding.bottom + 108),
                children: [
                  if (_showCustomizer) ...[
                    Container(
                      padding: const EdgeInsets.all(14),
                      decoration: BoxDecoration(
                        color: c.surface,
                        borderRadius: BorderRadius.circular(16),
                        border: Border.all(color: c.accentBorder),
                      ),
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Text(
                            '自定义显示模块（勾选立即生效并保存）',
                            style: TextStyle(color: c.textSecondary, fontSize: 12.5, fontWeight: FontWeight.w500),
                          ),
                          const SizedBox(height: 10),
                          Wrap(
                            spacing: 8,
                            runSpacing: 8,
                            children: MonitorModule.values.map((mod) {
                              final sel = visible.contains(mod);
                              return GestureDetector(
                                onTap: () => widget.onToggleModule(mod),
                                child: Container(
                                  padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 6),
                                  decoration: BoxDecoration(
                                    color: sel ? c.accentSoft : c.surfaceRaised,
                                    borderRadius: BorderRadius.circular(999),
                                  ),
                                  child: Text(
                                    sel ? '✓ ${mod.label}' : '+ ${mod.label}',
                                    style: TextStyle(
                                      color: sel ? c.accent : c.textMuted,
                                      fontSize: 12.5,
                                      fontWeight: FontWeight.w500,
                                    ),
                                  ),
                                ),
                              );
                            }).toList(),
                          ),
                        ],
                      ),
                    ),
                    const SizedBox(height: 14),
                  ],
                  if (state.usageError != null && state.usageError!.isNotEmpty) ...[
                    Container(
                      padding: const EdgeInsets.all(14),
                      decoration: BoxDecoration(
                        color: c.statusErr.withValues(alpha: c.isDark ? 0.14 : 0.08),
                        borderRadius: BorderRadius.circular(16),
                        border: Border.all(color: c.statusErr.withValues(alpha: 0.30)),
                      ),
                      child: Text(
                        '同步用量失败：${state.usageError}',
                        style: TextStyle(color: c.statusErr, fontSize: 13),
                      ),
                    ),
                    const SizedBox(height: 14),
                  ],
                  if (overview != null && !overview.installed)
                    _buildFallbackCard(c, overview.reason, state)
                  else ...[
                    _buildHeroCard(
                      c,
                      health: overview?.health ?? state.usageSnapshot?.health ?? const UsageHealthSummary(),
                      session: overview?.session,
                      pools: visible.contains(MonitorModule.quota)
                          ? (overview?.quotas?.pools ?? state.usageSnapshot?.quotas?.pools ?? const [])
                          : const [],
                      showQuotas: visible.contains(MonitorModule.quota),
                      isStale: overview?.quotas?.isStale ?? state.usageSnapshot?.quotas?.isStale ?? false,
                    ),
                    const SizedBox(height: 14),
                    _buildRangePills(c, state.usageRange),
                    if (visible.contains(MonitorModule.context) && overview?.session != null) ...[
                      const SizedBox(height: 14),
                      _buildContextCard(c, overview!.session!, overview.contextComposition),
                    ],
                    if (visible.contains(MonitorModule.kpi)) ...[
                      Builder(builder: (_) {
                        final bucket = overview?.windows[state.usageRange] ??
                            overview?.windows['selected'] ??
                            overview?.windows['7d'];
                        if (bucket == null) return const SizedBox.shrink();
                        return Padding(
                          padding: const EdgeInsets.only(top: 14),
                          child: _buildKpiGrid(c, bucket, state.usageRange),
                        );
                      }),
                    ],
                    if (visible.contains(MonitorModule.chart) &&
                        overview != null &&
                        (overview.daily14.isNotEmpty || overview.heatmapDays.isNotEmpty)) ...[
                      const SizedBox(height: 14),
                      _buildTrendHeatmapCard(c, overview.daily14, overview.heatmapDays),
                    ],
                    if (visible.contains(MonitorModule.rank) &&
                        overview != null &&
                        (overview.models.isNotEmpty || overview.workspaces.isNotEmpty)) ...[
                      const SizedBox(height: 14),
                      _buildRankingCard(c, overview.models, overview.workspaces),
                    ],
                  ],
                ],
              ),
            ),
          ),
        ],
      ),
    );
  }

  Widget _buildFallbackCard(AgyPocketColors c, String reason, AgyPocketUiState state) {
    return Container(
      padding: const EdgeInsets.all(18),
      decoration: BoxDecoration(
        color: c.surface,
        borderRadius: BorderRadius.circular(18),
        border: Border.all(color: c.borderStrong),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text('未检测到桌面 usage-monitor 插件', style: TextStyle(color: c.textPrimary, fontSize: 15, fontWeight: FontWeight.w600)),
          const SizedBox(height: 6),
          Text(
            reason.isNotEmpty ? reason : '请在电脑端安装并开启 usage-monitor 插件以查看完整配额环与趋势监控。',
            style: TextStyle(color: c.textSecondary, fontSize: 13, height: 1.45),
          ),
          const SizedBox(height: 14),
          Row(
            mainAxisAlignment: MainAxisAlignment.spaceAround,
            children: [
              _miniStat(c, '已同步项目', '${state.projects.length}'),
              _miniStat(c, '会话总数', '${state.conversations.length}'),
              _miniStat(c, '局域网桥接', state.wsConnected ? '在线' : '断开'),
            ],
          ),
        ],
      ),
    );
  }

  Widget _miniStat(AgyPocketColors c, String label, String val) => Column(
        children: [
          Text(val, style: TextStyle(color: c.textPrimary, fontSize: 18, fontWeight: FontWeight.w700)),
          const SizedBox(height: 2),
          Text(label, style: TextStyle(color: c.textMuted, fontSize: 11.5)),
        ],
      );

  Widget _buildHeroCard(
    AgyPocketColors c, {
    required UsageHealthSummary health,
    required UsageSessionStats? session,
    required List<UsageQuotaPool> pools,
    required bool showQuotas,
    required bool isStale,
  }) {
    final ctxPct = (health.contextUsedPct ?? session?.usedPct)?.clamp(0.0, 100.0);
    final weeklyBlue = c.isDark ? const Color(0xFF60A5FA) : const Color(0xFF3B82F6);
    final ctxColor = ctxPct == null
        ? c.textMuted
        : ctxPct >= 82
            ? c.statusErr
            : ctxPct >= 65
                ? c.statusWarn
                : c.accent;
    final ctxSub = (session?.contextTokens != null && session?.limitTokens != null && session!.limitTokens! > 0)
        ? '${session.contextTokens! ~/ 1000}k/${session.limitTokens! ~/ 1000}k'
        : '会话窗口';
    final selectedPool = pools.where((p) => p.poolKey == _selectedPoolKey).firstOrNull;
    final toneBg = health.tone == 'err'
        ? c.statusErr.withValues(alpha: c.isDark ? 0.16 : 0.10)
        : health.tone == 'warn'
            ? c.statusWarn.withValues(alpha: c.isDark ? 0.16 : 0.10)
            : c.surfaceSubtle;
    final toneFg = health.tone == 'err'
        ? c.statusErr
        : health.tone == 'warn'
            ? c.statusWarn
            : c.textSecondary;

    final totalCount = pools.length + 1;
    Widget buildContextRing() => _SingleHealthRing(
          fraction: (ctxPct ?? 0) / 100.0,
          valueText: ctxPct != null ? '${ctxPct.toStringAsFixed(0)}%' : '--',
          label: '当前上下文',
          subLabel: ctxSub,
          color: ctxColor,
        );

    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 16),
      decoration: BoxDecoration(
        color: c.surface,
        borderRadius: BorderRadius.circular(20),
        border: Border.all(color: c.accentBorder),
        boxShadow: c.isDark
            ? null
            : [
                BoxShadow(
                  color: Colors.black.withValues(alpha: 0.05),
                  blurRadius: 8,
                  offset: const Offset(0, 2),
                ),
              ],
      ),
      child: Column(
        children: [
          if (showQuotas && pools.isNotEmpty) ...[
            if (totalCount <= 3)
              Row(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  for (final pool in pools)
                    Expanded(
                      child: _ConcentricQuotaRing(
                        pool: pool,
                        weeklyColor: weeklyBlue,
                        selected: _selectedPoolKey == pool.poolKey,
                        onTap: () =>
                            setState(() => _selectedPoolKey = _selectedPoolKey == pool.poolKey ? '' : pool.poolKey),
                      ),
                    ),
                  Expanded(child: buildContextRing()),
                ],
              )
            else ...[
              for (var rowIdx = 0; rowIdx < pools.length; rowIdx += 2) ...[
                if (rowIdx > 0) const SizedBox(height: 12),
                Row(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    for (final pool in pools.sublist(rowIdx, math.min(rowIdx + 2, pools.length)))
                      Expanded(
                        child: _ConcentricQuotaRing(
                          pool: pool,
                          weeklyColor: weeklyBlue,
                          selected: _selectedPoolKey == pool.poolKey,
                          onTap: () =>
                              setState(() => _selectedPoolKey = _selectedPoolKey == pool.poolKey ? '' : pool.poolKey),
                        ),
                      ),
                    if (rowIdx + 2 > pools.length) Expanded(child: buildContextRing()),
                  ],
                ),
              ],
              if (pools.length % 2 == 0) ...[
                const SizedBox(height: 12),
                Center(child: SizedBox(width: 112, child: buildContextRing())),
              ],
            ],
            const SizedBox(height: 12),
            Row(
              mainAxisAlignment: MainAxisAlignment.center,
              children: [
                _legendDot(c.statusOk, '外环 5h额度', c),
                const SizedBox(width: 12),
                _legendDot(weeklyBlue, '内环 周额度', c),
                if (isStale) ...[
                  const SizedBox(width: 10),
                  Text('· 缓存快照', style: TextStyle(color: c.statusWarn, fontSize: 11)),
                ],
              ],
            ),
            if (selectedPool != null) ...[
              const SizedBox(height: 10),
              Container(
                padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 9),
                decoration: BoxDecoration(color: c.surfaceSubtle, borderRadius: BorderRadius.circular(12)),
                child: Column(
                  children: [
                    Row(
                      mainAxisAlignment: MainAxisAlignment.spaceBetween,
                      children: [
                        Text(selectedPool.poolName, style: TextStyle(color: c.textPrimary, fontSize: 12.5, fontWeight: FontWeight.w600)),
                        Text('点击圆环收起', style: TextStyle(color: c.textMuted, fontSize: 11)),
                      ],
                    ),
                    if (selectedPool.remaining5hPct != null) ...[
                      const SizedBox(height: 4),
                      Row(
                        mainAxisAlignment: MainAxisAlignment.spaceBetween,
                        children: [
                          Text(
                            '5h 池剩余 ${selectedPool.remaining5hPct}%${_countdownSuffix(selectedPool.reset5hMs)}',
                            style: TextStyle(color: c.textSecondary, fontSize: 11.5),
                          ),
                          if (selectedPool.cycle5hCostUsd > 0)
                            Text(_formatUsd(selectedPool.cycle5hCostUsd), style: AgyPocketTheme.monoSmallStyle.copyWith(color: c.textPrimary)),
                        ],
                      ),
                    ],
                    if (selectedPool.remainingWeeklyPct != null) ...[
                      const SizedBox(height: 4),
                      Row(
                        mainAxisAlignment: MainAxisAlignment.spaceBetween,
                        children: [
                          Text(
                            '每周剩余 ${selectedPool.remainingWeeklyPct}%${_countdownSuffix(selectedPool.resetWeeklyMs)}',
                            style: TextStyle(color: c.textSecondary, fontSize: 11.5),
                          ),
                          if (selectedPool.cycleWeeklyCostUsd > 0)
                            Text(_formatUsd(selectedPool.cycleWeeklyCostUsd), style: AgyPocketTheme.monoSmallStyle.copyWith(color: c.textPrimary)),
                        ],
                      ),
                    ],
                  ],
                ),
              ),
            ],
          ] else
            Row(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                if (showQuotas)
                  Expanded(
                    child: _SingleHealthRing(
                      fraction: ((health.tightestPoolPct ?? 0).clamp(0, 100)) / 100.0,
                      valueText: health.tightestPoolPct != null ? '${health.tightestPoolPct}%' : '--',
                      label:
                          '${health.tightestPoolName.length > 10 ? health.tightestPoolName.substring(0, 10) : health.tightestPoolName}余量',
                      subLabel: '配额池',
                      color: (health.tightestPoolPct ?? 100) <= 15 ? c.statusErr : c.statusOk,
                    ),
                  ),
                Expanded(child: buildContextRing()),
              ],
            ),
          if (health.latestTps != null || health.latestTtftSec != null) ...[
            const SizedBox(height: 12),
            Wrap(
              spacing: 8,
              runSpacing: 6,
              alignment: WrapAlignment.center,
              children: [
                if (health.latestTps != null) _metricBadge(c, '输出速率', '${health.latestTps!.toStringAsFixed(1)} tok/s'),
                if (health.latestTtftSec != null) _metricBadge(c, '首字延迟', '${health.latestTtftSec!.toStringAsFixed(2)}s'),
              ],
            ),
          ],
          const SizedBox(height: 12),
          Container(
            width: double.infinity,
            padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 9),
            decoration: BoxDecoration(color: toneBg, borderRadius: BorderRadius.circular(12)),
            child: Text(
              health.statusText,
              textAlign: TextAlign.center,
              style: TextStyle(color: toneFg, fontSize: 12.5, fontWeight: FontWeight.w500),
            ),
          ),
        ],
      ),
    );
  }

  Widget _legendDot(Color color, String label, AgyPocketColors c) => Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          Container(width: 7, height: 7, decoration: BoxDecoration(color: color, shape: BoxShape.circle)),
          const SizedBox(width: 5),
          Text(label, style: TextStyle(color: c.textMuted, fontSize: 11, fontWeight: FontWeight.w500)),
        ],
      );

  Widget _metricBadge(AgyPocketColors c, String label, String val) => Container(
        padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 4),
        decoration: BoxDecoration(color: c.surfaceRaised, borderRadius: BorderRadius.circular(999)),
        child: Row(
          mainAxisSize: MainAxisSize.min,
          children: [
            Text(label, style: TextStyle(color: c.textMuted, fontSize: 11.5)),
            const SizedBox(width: 5),
            Text(val, style: AgyPocketTheme.monoSmallStyle.copyWith(color: c.textPrimary, fontWeight: FontWeight.w600)),
          ],
        ),
      );

  Widget _buildRangePills(AgyPocketColors c, String selected) {
    const ranges = [('today', '今天'), ('7d', '7天'), ('30d', '30天'), ('all', '全部')];
    return Row(
      children: [
        for (var i = 0; i < ranges.length; i++) ...[
          if (i > 0) const SizedBox(width: 8),
          Expanded(
            child: GestureDetector(
              onTap: () => widget.onSelectRange(ranges[i].$1),
              child: Container(
                padding: const EdgeInsets.symmetric(vertical: 8),
                decoration: BoxDecoration(
                  color: selected == ranges[i].$1 ? c.btnPrimaryBg : c.surfaceRaised,
                  borderRadius: BorderRadius.circular(999),
                ),
                alignment: Alignment.center,
                child: Text(
                  ranges[i].$2,
                  style: TextStyle(
                    color: selected == ranges[i].$1 ? c.btnPrimaryFg : c.textSecondary,
                    fontSize: 12.5,
                    fontWeight: selected == ranges[i].$1 ? FontWeight.w600 : FontWeight.w500,
                  ),
                ),
              ),
            ),
          ),
        ],
      ],
    );
  }

  Widget _buildContextCard(AgyPocketColors c, UsageSessionStats session, List<UsageContextSegment> comp) {
    final fillFrac = ((session.usedPct ?? 100.0) / 100.0).clamp(0.05, 1.0);
    final ctxText = (session.contextTokens != null && session.limitTokens != null)
        ? '${_formatCompactTokens(session.contextTokens!)} / ${_formatCompactTokens(session.limitTokens!)}'
        : '累计 ${_formatCompactTokens(session.totalTokens)}';

    return Container(
      padding: const EdgeInsets.all(16),
      decoration: BoxDecoration(
        color: c.surface,
        borderRadius: BorderRadius.circular(18),
        border: c.isDark ? Border.all(color: c.border) : null,
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            mainAxisAlignment: MainAxisAlignment.spaceBetween,
            children: [
              Text('活跃会话与上下文构成', style: TextStyle(color: c.textPrimary, fontSize: 14.5, fontWeight: FontWeight.w600)),
              Text(session.model, style: AgyPocketTheme.monoSmallStyle.copyWith(color: c.accent)),
            ],
          ),
          const SizedBox(height: 6),
          Text(
            session.title.isNotEmpty
                ? session.title
                : '最近会话 (${session.cascadeId.length > 8 ? session.cascadeId.substring(0, 8) : session.cascadeId})',
            style: TextStyle(color: c.textSecondary, fontSize: 13),
            maxLines: 1,
            overflow: TextOverflow.ellipsis,
          ),
          const SizedBox(height: 8),
          InkWell(
            onTap: () => setState(() => _contextExpanded = !_contextExpanded),
            borderRadius: BorderRadius.circular(10),
            child: Padding(
              padding: const EdgeInsets.symmetric(vertical: 4),
              child: Column(
                children: [
                  Row(
                    mainAxisAlignment: MainAxisAlignment.spaceBetween,
                    children: [
                      Text(ctxText, style: TextStyle(color: c.textMuted, fontSize: 12)),
                      Row(
                        children: [
                          Text(
                            session.usedPct != null ? '${session.usedPct!.toStringAsFixed(1)}%' : '明细',
                            style: AgyPocketTheme.monoSmallStyle.copyWith(color: c.accent, fontWeight: FontWeight.w600),
                          ),
                          Icon(
                            _contextExpanded ? Icons.expand_less_rounded : Icons.expand_more_rounded,
                            size: 16,
                            color: c.textMuted,
                          ),
                        ],
                      ),
                    ],
                  ),
                  const SizedBox(height: 6),
                  ClipRRect(
                    borderRadius: BorderRadius.circular(999),
                    child: Container(
                      height: 8,
                      color: c.surfaceRaised,
                      alignment: Alignment.centerLeft,
                      child: FractionallySizedBox(
                        widthFactor: fillFrac,
                        child: comp.isEmpty
                            ? Container(color: c.accent)
                            : Row(
                                children: [
                                  for (var i = 0; i < comp.length; i++)
                                    Expanded(
                                      flex: math.max(2, (comp[i].pct * 10).round()),
                                      child: Container(color: _segmentColors[i % _segmentColors.length]),
                                    ),
                                ],
                              ),
                      ),
                    ),
                  ),
                ],
              ),
            ),
          ),
          if (_contextExpanded) ...[
            const SizedBox(height: 8),
            Divider(color: c.border, height: 1, thickness: 0.6),
            const SizedBox(height: 10),
            for (var i = 0; i < comp.length; i++) ...[
              Container(
                margin: const EdgeInsets.only(bottom: 7),
                padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 8),
                decoration: BoxDecoration(color: c.surfaceSubtle, borderRadius: BorderRadius.circular(12)),
                child: Column(
                  children: [
                    Row(
                      mainAxisAlignment: MainAxisAlignment.spaceBetween,
                      children: [
                        Row(
                          children: [
                            Container(
                              width: 8,
                              height: 8,
                              decoration: BoxDecoration(
                                color: _segmentColors[i % _segmentColors.length],
                                shape: BoxShape.circle,
                              ),
                            ),
                            const SizedBox(width: 7),
                            Text(comp[i].label, style: TextStyle(color: c.textPrimary, fontSize: 12.5, fontWeight: FontWeight.w500)),
                          ],
                        ),
                        Text(
                          '${_formatCompactTokens(comp[i].tokens)} · ${comp[i].pct.toStringAsFixed(1)}%',
                          style: AgyPocketTheme.monoSmallStyle.copyWith(
                            color: _segmentColors[i % _segmentColors.length],
                            fontWeight: FontWeight.w600,
                          ),
                        ),
                      ],
                    ),
                    const SizedBox(height: 5),
                    ClipRRect(
                      borderRadius: BorderRadius.circular(999),
                      child: LinearProgressIndicator(
                        value: (comp[i].pct / 100.0).clamp(0.02, 1.0),
                        minHeight: 6,
                        backgroundColor: c.surfaceRaised,
                        valueColor: AlwaysStoppedAnimation(_segmentColors[i % _segmentColors.length]),
                      ),
                    ),
                  ],
                ),
              ),
            ],
          ],
        ],
      ),
    );
  }

  Widget _buildKpiGrid(AgyPocketColors c, UsageWindowBucket b, String range) {
    final titlePrefix = switch (range) {
      'today' => '今日',
      '7d' => '近 7 天',
      '30d' => '近 30 天',
      _ => '累计',
    };
    return Column(
      children: [
        Row(
          children: [
            Expanded(
              child: _kpiTile(c, '$titlePrefix总 Token', _formatCompactTokens(b.totalTokens), '${b.calls} 次调用 · ${b.sessions} 会话', c.textPrimary),
            ),
            const SizedBox(width: 10),
            Expanded(
              child: _kpiTile(c, '$titlePrefix估算费用', _formatUsd(b.costUsd), '输入 ${_formatCompactTokens(b.inputTokens)}', c.textPrimary),
            ),
          ],
        ),
        const SizedBox(height: 10),
        Row(
          children: [
            Expanded(
              child: _kpiTile(
                c,
                '缓存命中率',
                b.cacheHitPct != null ? '${b.cacheHitPct!.toStringAsFixed(1)}%' : '--',
                '读取 ${_formatCompactTokens(b.cacheReadTokens)}',
                c.accent,
              ),
            ),
            const SizedBox(width: 10),
            Expanded(
              child: _kpiTile(c, '缓存节省金额', _formatUsd(b.savedCostUsd), '相对无缓存费用', c.statusOk),
            ),
          ],
        ),
      ],
    );
  }

  Widget _kpiTile(AgyPocketColors c, String label, String val, String sub, Color valColor) => Container(
        padding: const EdgeInsets.all(14),
        decoration: BoxDecoration(
          color: c.surface,
          borderRadius: BorderRadius.circular(16),
          border: c.isDark ? Border.all(color: c.border) : null,
        ),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(label, style: TextStyle(color: c.textMuted, fontSize: 12)),
            const SizedBox(height: 4),
            Text(val, style: TextStyle(color: valColor, fontSize: 20, fontWeight: FontWeight.w700), maxLines: 1),
            const SizedBox(height: 3),
            Text(sub, style: TextStyle(color: c.textSecondary, fontSize: 11.5), maxLines: 1, overflow: TextOverflow.ellipsis),
          ],
        ),
      );

  Widget _buildTrendHeatmapCard(AgyPocketColors c, List<UsageDailyPoint> daily14, List<UsageDailyPoint> heatmap) {
    final activeList = (_chartMode == 'heatmap' && heatmap.isNotEmpty) ? heatmap : daily14;
    final selectedPt = activeList.where((p) => p.date == _selectedDate).firstOrNull ??
        activeList.where((p) => p.totalTokens > 0).lastOrNull ??
        activeList.lastOrNull;

    return Container(
      padding: const EdgeInsets.all(16),
      decoration: BoxDecoration(
        color: c.surface,
        borderRadius: BorderRadius.circular(18),
        border: c.isDark ? Border.all(color: c.border) : null,
      ),
      child: Column(
        children: [
          Row(
            mainAxisAlignment: MainAxisAlignment.spaceBetween,
            children: [
              Text('消耗走势', style: TextStyle(color: c.textPrimary, fontSize: 14.5, fontWeight: FontWeight.w600)),
              _twoTabs(c, '趋势图', '热力图', _chartMode == 'trend', () => setState(() => _chartMode = 'trend'),
                  () => setState(() => _chartMode = 'heatmap')),
            ],
          ),
          if (selectedPt != null) ...[
            const SizedBox(height: 10),
            Container(
              padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 7),
              decoration: BoxDecoration(color: c.surfaceSubtle, borderRadius: BorderRadius.circular(10)),
              child: Row(
                mainAxisAlignment: MainAxisAlignment.spaceBetween,
                children: [
                  Text(selectedPt.date, style: AgyPocketTheme.monoSmallStyle.copyWith(color: c.textPrimary, fontWeight: FontWeight.w600)),
                  Text(
                    '${_formatCompactTokens(selectedPt.totalTokens)} · ${_formatUsd(selectedPt.costUsd)} · ${selectedPt.calls}次',
                    style: AgyPocketTheme.monoSmallStyle.copyWith(color: c.textSecondary),
                  ),
                ],
              ),
            ),
          ],
          const SizedBox(height: 12),
          if (_chartMode == 'trend') ...[
            SizedBox(
              height: 104,
              child: Builder(builder: (_) {
                final maxTok = math.max(1, daily14.fold<int>(0, (m, p) => math.max(m, p.totalTokens)));
                return Row(
                  crossAxisAlignment: CrossAxisAlignment.end,
                  children: [
                    for (var i = 0; i < daily14.length; i++) ...[
                      if (i > 0) const SizedBox(width: 5),
                      Expanded(
                        child: GestureDetector(
                          onTap: () => setState(() => _selectedDate = daily14[i].date),
                          child: FractionallySizedBox(
                            heightFactor: daily14[i].totalTokens > 0
                                ? (daily14[i].totalTokens / maxTok).clamp(0.06, 1.0)
                                : 0.06,
                            alignment: Alignment.bottomCenter,
                            child: Container(
                              decoration: BoxDecoration(
                                color: daily14[i].date == selectedPt?.date
                                    ? c.accent
                                    : daily14[i].totalTokens > 0
                                        ? c.accent.withValues(alpha: 0.35)
                                        : c.surfaceRaised,
                                borderRadius: const BorderRadius.vertical(top: Radius.circular(5)),
                              ),
                            ),
                          ),
                        ),
                      ),
                    ],
                  ],
                );
              }),
            ),
            const SizedBox(height: 6),
            Row(
              mainAxisAlignment: MainAxisAlignment.spaceBetween,
              children: [
                Text(_tailDate(daily14.firstOrNull?.date), style: TextStyle(color: c.textMuted, fontSize: 11)),
                Text('点击柱条查看单日明细', style: TextStyle(color: c.textMuted, fontSize: 11)),
                Text(_tailDate(daily14.lastOrNull?.date), style: TextStyle(color: c.textMuted, fontSize: 11)),
              ],
            ),
          ] else ...[
            GridView.builder(
              shrinkWrap: true,
              physics: const NeverScrollableScrollPhysics(),
              gridDelegate: const SliverGridDelegateWithFixedCrossAxisCount(
                crossAxisCount: 7,
                mainAxisSpacing: 5,
                crossAxisSpacing: 5,
              ),
              itemCount: heatmap.length,
              itemBuilder: (_, idx) {
                final d = heatmap[idx];
                final alpha = switch (d.level) { 4 => 0.95, 3 => 0.68, 2 => 0.42, 1 => 0.22, _ => 0.08 };
                return GestureDetector(
                  onTap: () => setState(() => _selectedDate = d.date),
                  child: Container(
                    decoration: BoxDecoration(
                      color: d.level > 0 ? c.accent.withValues(alpha: alpha) : c.surfaceRaised,
                      borderRadius: BorderRadius.circular(6),
                      border: d.date == selectedPt?.date ? Border.all(color: c.textPrimary, width: 1.2) : null,
                    ),
                  ),
                );
              },
            ),
            const SizedBox(height: 6),
            Row(
              mainAxisAlignment: MainAxisAlignment.spaceBetween,
              children: [
                Text('近 6 周每日消耗热度', style: TextStyle(color: c.textMuted, fontSize: 11)),
                Text('点击色块查明细', style: TextStyle(color: c.textMuted, fontSize: 11)),
              ],
            ),
          ],
        ],
      ),
    );
  }

  Widget _buildRankingCard(AgyPocketColors c, List<UsageModelRank> models, List<UsageWorkspaceRank> workspaces) {
    return Container(
      padding: const EdgeInsets.all(16),
      decoration: BoxDecoration(
        color: c.surface,
        borderRadius: BorderRadius.circular(18),
        border: c.isDark ? Border.all(color: c.border) : null,
      ),
      child: Column(
        children: [
          Row(
            mainAxisAlignment: MainAxisAlignment.spaceBetween,
            children: [
              Text('消耗排行', style: TextStyle(color: c.textPrimary, fontSize: 14.5, fontWeight: FontWeight.w600)),
              _twoTabs(c, '按模型', '按项目', _rankMode == 'models', () => setState(() => _rankMode = 'models'),
                  () => setState(() => _rankMode = 'projects')),
            ],
          ),
          const SizedBox(height: 12),
          if (_rankMode == 'models') ...[
            Builder(builder: (_) {
              final list = models.take(6).toList();
              final maxTok = math.max(1, list.fold<int>(0, (m, x) => math.max(m, x.totalTokens)));
              return Column(
                children: [
                  for (var i = 0; i < list.length; i++)
                    Padding(
                      padding: const EdgeInsets.only(bottom: 10),
                      child: _rankBar(
                        c,
                        label: list[i].label,
                        trailing: '${_formatCompactTokens(list[i].totalTokens)} · ${_formatUsd(list[i].costUsd)}',
                        fraction: (list[i].totalTokens / maxTok).clamp(0.04, 1.0),
                        color: _segmentColors[i % _segmentColors.length],
                      ),
                    ),
                ],
              );
            }),
          ] else ...[
            Builder(builder: (_) {
              final list = workspaces.take(6).toList();
              final maxTok = math.max(1, list.fold<int>(0, (m, x) => math.max(m, x.totalTokens)));
              return Column(
                children: [
                  for (var i = 0; i < list.length; i++)
                    InkWell(
                      onTap: () => widget.onOpenWorkspaceProject(list[i].workspaceName, list[i].workspacePath),
                      borderRadius: BorderRadius.circular(10),
                      child: Padding(
                        padding: const EdgeInsets.only(bottom: 10),
                        child: _rankBar(
                          c,
                          label: list[i].workspaceName,
                          trailing: '${_formatCompactTokens(list[i].totalTokens)} · ${_formatUsd(list[i].costUsd)}',
                          fraction: (list[i].totalTokens / maxTok).clamp(0.04, 1.0),
                          color: _segmentColors[i % _segmentColors.length],
                          showArrow: true,
                        ),
                      ),
                    ),
                ],
              );
            }),
          ],
        ],
      ),
    );
  }

  Widget _rankBar(
    AgyPocketColors c, {
    required String label,
    required String trailing,
    required double fraction,
    required Color color,
    bool showArrow = false,
  }) =>
      Column(
        children: [
          Row(
            children: [
              Expanded(
                child: Row(
                  children: [
                    Flexible(
                      child: Text(
                        label,
                        style: TextStyle(color: c.textPrimary, fontSize: 13, fontWeight: FontWeight.w500),
                        maxLines: 1,
                        overflow: TextOverflow.ellipsis,
                      ),
                    ),
                    if (showArrow) Icon(Icons.chevron_right_rounded, color: c.textMuted, size: 15),
                  ],
                ),
              ),
              const SizedBox(width: 8),
              Text(trailing, style: AgyPocketTheme.monoSmallStyle.copyWith(color: c.textSecondary)),
            ],
          ),
          const SizedBox(height: 5),
          ClipRRect(
            borderRadius: BorderRadius.circular(999),
            child: LinearProgressIndicator(
              value: fraction,
              minHeight: 6,
              backgroundColor: c.surfaceRaised,
              valueColor: AlwaysStoppedAnimation(color),
            ),
          ),
        ],
      );

  Widget _twoTabs(
    AgyPocketColors c,
    String left,
    String right,
    bool leftSel,
    VoidCallback onLeft,
    VoidCallback onRight,
  ) =>
      Container(
        padding: const EdgeInsets.all(2),
        decoration: BoxDecoration(color: c.surfaceRaised, borderRadius: BorderRadius.circular(10)),
        child: Row(
          mainAxisSize: MainAxisSize.min,
          children: [
            GestureDetector(
              onTap: onLeft,
              child: Container(
                padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 4),
                decoration: BoxDecoration(
                  color: leftSel ? c.surface : Colors.transparent,
                  borderRadius: BorderRadius.circular(8),
                ),
                child: Text(
                  left,
                  style: TextStyle(
                    color: leftSel ? c.textPrimary : c.textMuted,
                    fontSize: 12,
                    fontWeight: leftSel ? FontWeight.w600 : FontWeight.w500,
                  ),
                ),
              ),
            ),
            GestureDetector(
              onTap: onRight,
              child: Container(
                padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 4),
                decoration: BoxDecoration(
                  color: !leftSel ? c.surface : Colors.transparent,
                  borderRadius: BorderRadius.circular(8),
                ),
                child: Text(
                  right,
                  style: TextStyle(
                    color: !leftSel ? c.textPrimary : c.textMuted,
                    fontSize: 12,
                    fontWeight: !leftSel ? FontWeight.w600 : FontWeight.w500,
                  ),
                ),
              ),
            ),
          ],
        ),
      );
}

class _ConcentricQuotaRing extends StatelessWidget {
  const _ConcentricQuotaRing({
    required this.pool,
    required this.weeklyColor,
    required this.selected,
    required this.onTap,
  });

  final UsageQuotaPool pool;
  final Color weeklyColor;
  final bool selected;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final c = AgyPocketColors.of(context);
    final pct5h = pool.remaining5hPct?.clamp(0, 100);
    final pctWk = pool.remainingWeeklyPct?.clamp(0, 100);
    final outerColor = pct5h == null
        ? c.textMuted
        : pct5h <= 15
            ? c.statusErr
            : pct5h <= 35
                ? c.statusWarn
                : c.statusOk;
    final innerColor = pctWk == null
        ? c.textMuted
        : pctWk <= 15
            ? c.statusErr
            : pctWk <= 35
                ? c.statusWarn
                : weeklyColor;
    final title = pool.poolName.replaceAll('模型池', '').trim();
    final r5 = _formatCountdown(pool.reset5hMs);
    final rw = _formatCountdown(pool.resetWeeklyMs);
    final hint = r5.isNotEmpty
        ? '5h $r5'
        : rw.isNotEmpty
            ? '周 $rw'
            : (pct5h == 100 && (pctWk == null || pctWk == 100))
                ? '满额'
                : '配额池';

    return GestureDetector(
      onTap: onTap,
      child: Container(
        padding: const EdgeInsets.symmetric(vertical: 4, horizontal: 2),
        decoration: BoxDecoration(
          color: selected ? c.accentSoft : Colors.transparent,
          borderRadius: BorderRadius.circular(14),
        ),
        child: LayoutBuilder(
          builder: (context, constraints) {
            final ringSize = constraints.maxWidth.isFinite
                ? math.min(90.0, math.max(64.0, constraints.maxWidth - 4))
                : 90.0;
            return Column(
              children: [
                SizedBox(
                  width: ringSize,
                  height: ringSize,
                  child: CustomPaint(
                    painter: _ConcentricRingPainter(
                      outerFraction: pct5h != null ? pct5h / 100.0 : 0,
                      innerFraction: pctWk != null ? pctWk / 100.0 : 0,
                      outerColor: outerColor,
                      innerColor: innerColor,
                      trackColor: c.surfaceRaised,
                    ),
                    child: Center(
                      child: Column(
                        mainAxisSize: MainAxisSize.min,
                        children: [
                          Text(
                            pct5h != null ? '$pct5h%' : '--',
                            style: TextStyle(color: c.textPrimary, fontSize: 13.5, fontWeight: FontWeight.w700, height: 1.1),
                          ),
                          Text(
                            pctWk != null ? '周$pctWk%' : '--',
                            style: TextStyle(color: innerColor, fontSize: 10, fontWeight: FontWeight.w600, height: 1.2),
                          ),
                        ],
                      ),
                    ),
                  ),
                ),
                const SizedBox(height: 5),
                Text(
                  title.isNotEmpty ? title : pool.poolKey,
                  style: TextStyle(color: c.textPrimary, fontSize: 12, fontWeight: FontWeight.w600),
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                ),
                Text(
                  hint,
                  style: TextStyle(color: c.textMuted, fontSize: 10.5),
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                ),
              ],
            );
          },
        ),
      ),
    );
  }
}

class _SingleHealthRing extends StatelessWidget {
  const _SingleHealthRing({
    required this.fraction,
    required this.valueText,
    required this.label,
    required this.subLabel,
    required this.color,
  });

  final double fraction;
  final String valueText;
  final String label;
  final String subLabel;
  final Color color;

  @override
  Widget build(BuildContext context) {
    final c = AgyPocketColors.of(context);
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 4, horizontal: 2),
      child: LayoutBuilder(
        builder: (context, constraints) {
          final ringSize = constraints.maxWidth.isFinite
              ? math.min(90.0, math.max(64.0, constraints.maxWidth - 4))
              : 90.0;
          return Column(
            children: [
              SizedBox(
                width: ringSize,
                height: ringSize,
                child: CustomPaint(
                  painter: _SingleRingPainter(
                    fraction: fraction.clamp(0.0, 1.0),
                    color: color,
                    trackColor: c.surfaceRaised,
                  ),
                  child: Center(
                    child: Text(
                      valueText,
                      style: TextStyle(color: c.textPrimary, fontSize: 16, fontWeight: FontWeight.w700),
                    ),
                  ),
                ),
              ),
              const SizedBox(height: 5),
              Text(
                label,
                style: TextStyle(color: c.textPrimary, fontSize: 12, fontWeight: FontWeight.w600),
                maxLines: 1,
                overflow: TextOverflow.ellipsis,
              ),
              if (subLabel.isNotEmpty)
                Text(
                  subLabel,
                  style: TextStyle(color: c.textMuted, fontSize: 10.5),
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                ),
            ],
          );
        },
      ),
    );
  }
}

class _ConcentricRingPainter extends CustomPainter {
  const _ConcentricRingPainter({
    required this.outerFraction,
    required this.innerFraction,
    required this.outerColor,
    required this.innerColor,
    required this.trackColor,
  });

  final double outerFraction;
  final double innerFraction;
  final Color outerColor;
  final Color innerColor;
  final Color trackColor;

  @override
  void paint(Canvas canvas, Size size) {
    const outerStroke = 7.0;
    const gap = 3.5;
    const innerStroke = 6.0;

    final outerRect = Rect.fromLTWH(outerStroke / 2, outerStroke / 2, size.width - outerStroke, size.height - outerStroke);
    final trackPaint = Paint()
      ..color = trackColor
      ..style = PaintingStyle.stroke
      ..strokeWidth = outerStroke
      ..strokeCap = StrokeCap.round;
    canvas.drawArc(outerRect, -math.pi / 2, 2 * math.pi, false, trackPaint);

    if (outerFraction > 0) {
      canvas.drawArc(
        outerRect,
        -math.pi / 2,
        2 * math.pi * outerFraction,
        false,
        Paint()
          ..color = outerColor
          ..style = PaintingStyle.stroke
          ..strokeWidth = outerStroke
          ..strokeCap = StrokeCap.round,
      );
    }

    const innerInset = outerStroke + gap + innerStroke / 2;
    final innerRect = Rect.fromLTWH(innerInset, innerInset, size.width - innerInset * 2, size.height - innerInset * 2);
    canvas.drawArc(
      innerRect,
      -math.pi / 2,
      2 * math.pi,
      false,
      Paint()
        ..color = trackColor
        ..style = PaintingStyle.stroke
        ..strokeWidth = innerStroke
        ..strokeCap = StrokeCap.round,
    );
    if (innerFraction > 0) {
      canvas.drawArc(
        innerRect,
        -math.pi / 2,
        2 * math.pi * innerFraction,
        false,
        Paint()
          ..color = innerColor
          ..style = PaintingStyle.stroke
          ..strokeWidth = innerStroke
          ..strokeCap = StrokeCap.round,
      );
    }
  }

  @override
  bool shouldRepaint(covariant _ConcentricRingPainter old) =>
      old.outerFraction != outerFraction ||
      old.innerFraction != innerFraction ||
      old.outerColor != outerColor ||
      old.innerColor != innerColor;
}

class _SingleRingPainter extends CustomPainter {
  const _SingleRingPainter({required this.fraction, required this.color, required this.trackColor});
  final double fraction;
  final Color color;
  final Color trackColor;

  @override
  void paint(Canvas canvas, Size size) {
    const sw = 7.5;
    final rect = Rect.fromLTWH(sw / 2, sw / 2, size.width - sw, size.height - sw);
    canvas.drawArc(
      rect,
      -math.pi / 2,
      2 * math.pi,
      false,
      Paint()
        ..color = trackColor
        ..style = PaintingStyle.stroke
        ..strokeWidth = sw
        ..strokeCap = StrokeCap.round,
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
  bool shouldRepaint(covariant _SingleRingPainter old) => old.fraction != fraction || old.color != color;
}

String _formatCompactTokens(int tokens) {
  if (tokens < 1000) return '$tokens';
  if (tokens < 1000000) return '${(tokens / 1000).toStringAsFixed(1)}k';
  if (tokens < 1000000000) return '${(tokens / 1000000).toStringAsFixed(2)}M';
  return '${(tokens / 1000000000).toStringAsFixed(2)}B';
}

String _formatUsd(double cost) {
  if (cost <= 0) return '\$0.00';
  return cost < 0.01 ? '\$${cost.toStringAsFixed(4)}' : '\$${cost.toStringAsFixed(2)}';
}

String _formatCountdown(int? targetMs) {
  if (targetMs == null || targetMs <= 0) return '';
  final diffMs = targetMs - DateTime.now().millisecondsSinceEpoch;
  if (diffMs <= 0) return '即将重置';
  final totalMin = diffMs ~/ 60000;
  final days = totalMin ~/ (24 * 60);
  final hours = (totalMin % (24 * 60)) ~/ 60;
  final mins = totalMin % 60;
  if (days > 0) return '${days}d ${hours}h';
  if (hours > 0) return '${hours}h ${mins}m';
  return '${mins}m';
}

String _countdownSuffix(int? targetMs) {
  final s = _formatCountdown(targetMs);
  return s.isNotEmpty ? ' · 重置 $s' : '';
}

String _tailDate(String? d) {
  if (d == null || d.isEmpty) return '';
  return d.length > 5 ? d.substring(d.length - 5) : d;
}
