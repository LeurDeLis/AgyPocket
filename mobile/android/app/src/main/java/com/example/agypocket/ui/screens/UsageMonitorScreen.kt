package com.example.agypocket.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.agypocket.data.model.MonitorModule
import com.example.agypocket.data.model.PlanBadgeStyle
import com.example.agypocket.data.model.UsageContextSegment
import com.example.agypocket.data.model.UsageDailyPoint
import com.example.agypocket.data.model.UsageHealthSummary
import com.example.agypocket.data.model.UsageModelRank
import com.example.agypocket.data.model.UsagePlanTier
import com.example.agypocket.data.model.UsageQuotaPool
import com.example.agypocket.data.model.UsageSessionStats
import com.example.agypocket.data.model.UsageWindowBucket
import com.example.agypocket.data.model.UsageWorkspaceRank
import com.example.agypocket.ui.components.LocalWorkBuddyShell
import com.example.agypocket.ui.components.WorkBuddyCircleButton
import com.example.agypocket.ui.components.WorkBuddyEmeraldDot
import com.example.agypocket.ui.components.WorkBuddySegmentItem
import com.example.agypocket.ui.components.WorkBuddySegmentedControl
import com.example.agypocket.ui.components.WorkBuddyTopFadeHeader
import com.example.agypocket.ui.state.AgyPocketUiState
import com.example.agypocket.ui.theme.LocalWorkBuddyPalette
import com.example.agypocket.ui.theme.MonoSmallStyle
import com.example.agypocket.ui.theme.TabularNumStyle
import com.example.agypocket.ui.theme.WorkBuddyMotion
import com.example.agypocket.ui.theme.WorkBuddyPalette
import com.example.agypocket.ui.theme.WorkBuddyRadii
import java.util.Locale
import kotlin.math.max

private enum class MonitorPerspective {
    QUOTA,
    HISTORY,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UsageMonitorScreen(
    state: AgyPocketUiState,
    onRefresh: () -> Unit,
    onSelectRange: (String) -> Unit,
    onToggleModule: (MonitorModule) -> Unit,
    onOpenWorkspaceProject: (String, String) -> Unit,
    onOpenConversation: (String) -> Unit = {},
) {
    val p = LocalWorkBuddyPalette.current
    val shell = LocalWorkBuddyShell.current
    val density = LocalDensity.current

    val overview = state.usageOverview
    val visibleModules = state.preferences.visibleMonitorModules

    var perspective by rememberSaveable { mutableStateOf(MonitorPerspective.QUOTA) }
    var showCustomizerSheet by rememberSaveable { mutableStateOf(false) }
    var selectedPoolKey by rememberSaveable { mutableStateOf("") }
    var selectedSessionId by rememberSaveable { mutableStateOf("") }
    var contextExpanded by rememberSaveable { mutableStateOf(true) }
    var chartMode by rememberSaveable { mutableStateOf("trend") }
    var selectedDate by rememberSaveable { mutableStateOf("") }
    var rankMode by rememberSaveable { mutableStateOf("models") }

    val statusBarTop = with(density) { WindowInsets.statusBars.getTop(density).toDp() }
    val navBarBottom = with(density) { WindowInsets.navigationBars.getBottom(density).toDp() }
    val bottomClearance = maxOf(shell.navBarClearance, navBarBottom) + 24.dp

    val sourceHint = when {
        overview == null && state.isLoadingUsage -> "正在读取电脑端用量账本…"
        overview?.source == "native" -> "数据源 · AgyPocket 内置监控"
        overview?.source == "usage-monitor" -> "数据源 · usage-monitor 本地账本"
        overview?.installed == true -> "数据源 · 本地用量账本"
        else -> "基础桥接视图"
    }

    val effectiveHealth = overview?.health
        ?: state.usageSnapshot?.health
        ?: UsageHealthSummary()
    val planTier = overview?.planTier ?: state.usageSnapshot?.planTier
    val pools = overview?.quotas?.pools
        ?: state.usageSnapshot?.quotas?.pools.orEmpty()
    val isQuotaStale = overview?.quotas?.isStale
        ?: state.usageSnapshot?.quotas?.isStale
        ?: false

    val activeSessions = remember(overview?.activeSessions, overview?.session, overview?.contextComposition) {
        val overviewComp = overview?.contextComposition.orEmpty()
        val list = overview?.activeSessions.orEmpty()
        if (list.isNotEmpty()) {
            list.mapIndexed { idx, s ->
                if (s.contextComposition.isEmpty() && idx == 0 && overviewComp.isNotEmpty()) {
                    s.copy(contextComposition = overviewComp)
                } else {
                    s
                }
            }
        } else {
            val single = overview?.session
            if (single != null) {
                listOf(
                    if (single.contextComposition.isEmpty()) {
                        single.copy(contextComposition = overviewComp)
                    } else {
                        single
                    },
                )
            } else {
                emptyList()
            }
        }
    }

    val displayedSession = remember(activeSessions, selectedSessionId, overview?.session) {
        activeSessions.find { it.cascadeId.equals(selectedSessionId, ignoreCase = true) }
            ?: activeSessions.firstOrNull()
            ?: overview?.session
    }

    val contextSegments = remember(displayedSession, overview?.contextComposition) {
        displayedSession?.contextComposition?.takeIf { it.isNotEmpty() }
            ?: overview?.contextComposition?.takeIf { it.isNotEmpty() }
            ?: emptyList()
    }

    val showQuotaCard = visibleModules.contains(MonitorModule.QUOTA)
    val showContextCard = visibleModules.contains(MonitorModule.CONTEXT)
    val showKpiCard = visibleModules.contains(MonitorModule.KPI)
    val showChartCard = visibleModules.contains(MonitorModule.CHART)
    val showRankCard = visibleModules.contains(MonitorModule.RANK)

    val pullToRefreshState = rememberPullToRefreshState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(p.canvas),
    ) {
        PullToRefreshBox(
            isRefreshing = state.isRefreshingUsage,
            onRefresh = onRefresh,
            state = pullToRefreshState,
            indicator = {
                PullToRefreshDefaults.Indicator(
                    state = pullToRefreshState,
                    isRefreshing = state.isRefreshingUsage,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = statusBarTop + 56.dp),
                    containerColor = p.surface,
                    color = p.emerald,
                )
            },
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = WorkBuddyRadii.PagePadding,
                    end = WorkBuddyRadii.PagePadding,
                    top = statusBarTop + 72.dp,
                    bottom = bottomClearance,
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Plan B Dual-Perspective Segmented Controller
                item(key = "monitor-perspective-seg") {
                    WorkBuddySegmentedControl(
                        items = listOf(
                            WorkBuddySegmentItem(
                                value = MonitorPerspective.QUOTA,
                                label = "配额与实时",
                            ),
                            WorkBuddySegmentItem(
                                value = MonitorPerspective.HISTORY,
                                label = "历史与排行",
                            ),
                        ),
                        value = perspective,
                        onValueChange = { perspective = it },
                    )
                }

                // Error banner
                if (!state.usageError.isNullOrBlank()) {
                    item(key = "usage-error") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = p.dangerRedSoft,
                            border = BorderStroke(1.dp, p.dangerRed.copy(alpha = 0.30f)),
                        ) {
                            Text(
                                text = "同步用量失败：${state.usageError}",
                                color = p.dangerRed,
                                fontSize = 13.sp,
                                lineHeight = 18.5.sp,
                                modifier = Modifier.padding(14.dp),
                            )
                        }
                    }
                }

                // Fallback when desktop usage ledger is not installed
                if (overview != null && !overview.installed) {
                    item(key = "usage-fallback") {
                        FallbackMonitorCard(
                            reason = overview.reason,
                            projectsCount = state.projects.size,
                            conversationsCount = state.conversations.size,
                            wsConnected = state.wsConnected,
                            onRetry = onRefresh,
                        )
                    }
                } else if (perspective == MonitorPerspective.QUOTA) {
                    // ===== Perspective 1: Quota & Real-Time =====
                    if (showQuotaCard) {
                        item(key = "hero-quota-card") {
                            HeroQuotaPoolsCard(
                                health = effectiveHealth,
                                planTier = planTier,
                                badgeStyle = state.preferences.planBadgeStyle,
                                pools = pools,
                                isQuotaStale = isQuotaStale,
                                selectedPoolKey = selectedPoolKey,
                                onSelectPoolKey = { key ->
                                    selectedPoolKey = if (selectedPoolKey == key) "" else key
                                },
                            )
                        }
                    }

                    if (showContextCard) {
                        item(key = "live-context-card") {
                            LiveContextCard(
                                health = effectiveHealth,
                                session = displayedSession,
                                activeSessions = activeSessions,
                                comp = contextSegments,
                                contextExpanded = contextExpanded,
                                onToggleContextExpanded = { contextExpanded = !contextExpanded },
                                onSelectSession = { cid -> selectedSessionId = cid },
                                onJumpConversation = { sess ->
                                    if (sess.cascadeId.isNotBlank()) {
                                        onOpenConversation(sess.cascadeId)
                                    }
                                },
                            )
                        }
                    }

                    if (!showQuotaCard && !showContextCard) {
                        item(key = "quota-hidden-hint") {
                            HiddenModulesHintCard(
                                message = "当前「配额与实时」视角下的模块已隐藏",
                                onCustomize = { showCustomizerSheet = true },
                            )
                        }
                    }
                } else {
                    // ===== Perspective 2: History & Ranking =====
                    if (showKpiCard) {
                        val bucket = overview?.windows?.get(state.usageRange)
                            ?: overview?.windows?.get("selected")
                            ?: overview?.windows?.get("7d")
                        item(key = "history-kpi-card") {
                            KpiSummaryCard(
                                range = state.usageRange,
                                bucket = bucket,
                                onSelectRange = onSelectRange,
                            )
                        }
                    }

                    if (showChartCard && overview != null &&
                        (overview.daily14.isNotEmpty() || overview.heatmapDays.isNotEmpty())
                    ) {
                        item(key = "history-chart-card") {
                            TrendAndHeatmapCard(
                                daily14 = overview.daily14,
                                heatmapDays = overview.heatmapDays,
                                chartMode = chartMode,
                                selectedDate = selectedDate,
                                onChartModeChange = { chartMode = it },
                                onSelectDate = { selectedDate = it },
                            )
                        }
                    }

                    if (showRankCard && overview != null &&
                        (overview.models.isNotEmpty() || overview.workspaces.isNotEmpty())
                    ) {
                        item(key = "history-rank-card") {
                            RankingCard(
                                models = overview.models,
                                workspaces = overview.workspaces,
                                rankMode = rankMode,
                                onRankModeChange = { rankMode = it },
                                onOpenWorkspaceProject = onOpenWorkspaceProject,
                            )
                        }
                    }

                    if (!showKpiCard && !showChartCard && !showRankCard) {
                        item(key = "history-hidden-hint") {
                            HiddenModulesHintCard(
                                message = "当前「历史与排行」视角下的模块已隐藏",
                                onCustomize = { showCustomizerSheet = true },
                            )
                        }
                    }
                }
            }
        }

        // Borderless top-fade header: Title + Source subtitle + Module & Refresh circle buttons
        WorkBuddyTopFadeHeader(
            modifier = Modifier.align(Alignment.TopCenter),
            bottomFadePadding = 22.dp,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "监控态势",
                        color = p.inkPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.3).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = sourceHint,
                        color = p.inkSecondary,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(10.dp))
                WorkBuddyCircleButton(
                    icon = Icons.Outlined.Tune,
                    size = 42.dp,
                    iconSize = 19.dp,
                    contentDescription = "定制显示模块",
                    onClick = { showCustomizerSheet = true },
                )
                Spacer(Modifier.width(8.dp))
                WorkBuddyCircleButton(
                    icon = Icons.Outlined.Refresh,
                    size = 42.dp,
                    iconSize = 19.dp,
                    contentDescription = "刷新监控数据",
                    onClick = onRefresh,
                )
            }
        }

        // Ceramic white bottom sheet for 5 Monitor Module Emerald Switches
        if (showCustomizerSheet) {
            MonitorModulesBottomSheet(
                visibleModules = visibleModules,
                onToggleModule = onToggleModule,
                onDismiss = { showCustomizerSheet = false },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MonitorModulesBottomSheet(
    visibleModules: Set<MonitorModule>,
    onToggleModule: (MonitorModule) -> Unit,
    onDismiss: () -> Unit,
) {
    val p = LocalWorkBuddyPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = p.surface,
        contentColor = p.inkPrimary,
        scrimColor = p.scrimModal,
        shape = RoundedCornerShape(topStart = WorkBuddyRadii.Sheet, topEnd = WorkBuddyRadii.Sheet),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 6.dp)
                    .width(38.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
                    .background(p.mutedStrong),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 22.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "定制监控模块",
                        color = p.inkPrimary,
                        fontSize = 16.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "开关立即生效并持久化，至少保留 1 项显示",
                        color = p.inkSecondary,
                        fontSize = 11.5.sp,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(p.muted)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "关闭",
                        tint = p.inkSecondary,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            MonitorModule.entries.forEachIndexed { idx, mod ->
                if (idx > 0) {
                    HorizontalDivider(color = p.hairline, thickness = 0.7.dp)
                }
                val enabled = visibleModules.contains(mod)
                val lockedLast = enabled && visibleModules.size <= 1
                MonitorModuleToggleRow(
                    module = mod,
                    enabled = enabled,
                    lockedLast = lockedLast,
                    onToggle = {
                        if (!lockedLast) {
                            onToggleModule(mod)
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun MonitorModuleToggleRow(
    module: MonitorModule,
    enabled: Boolean,
    lockedLast: Boolean,
    onToggle: () -> Unit,
) {
    val p = LocalWorkBuddyPalette.current
    val subtitle = when (module) {
        MonitorModule.QUOTA -> "「配额与实时」3 池同心双环与只读套餐徽章"
        MonitorModule.CONTEXT -> "「配额与实时」当前上下文环与 4 色构成条"
        MonitorModule.KPI -> "「历史与排行」4 时域 2×2 指标汇总"
        MonitorModule.CHART -> "「历史与排行」14 天柱状图与 42 天热力图"
        MonitorModule.RANK -> "「历史与排行」模型与项目 Top 6 排行"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !lockedLast, onClick = onToggle)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = module.label,
                color = p.inkPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = p.inkSecondary,
                fontSize = 11.5.sp,
            )
        }
        WorkBuddyEmeraldSwitch(
            checked = enabled,
            enabled = !lockedLast,
            onCheckedChange = { onToggle() },
        )
    }
}

@Composable
private fun WorkBuddyEmeraldSwitch(
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val p = LocalWorkBuddyPalette.current
    val trackColor by animateColorAsState(
        targetValue = if (checked) p.emerald else p.mutedStrong,
        animationSpec = tween(220, easing = WorkBuddyMotion.SpringEasing),
        label = "emerald-switch-track",
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 18.dp else 0.dp,
        animationSpec = tween(220, easing = WorkBuddyMotion.SpringEasing),
        label = "emerald-switch-thumb",
    )
    val interaction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .alpha(if (enabled) 1f else 0.55f)
            .size(width = 44.dp, height = 26.dp)
            .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
            .background(trackColor)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                onClick = { onCheckedChange(!checked) },
            )
            .padding(2.5.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(21.dp)
                .shadow(
                    elevation = 2.dp,
                    shape = CircleShape,
                    ambientColor = Color(0x26000000),
                    spotColor = Color(0x2E000000),
                )
                .clip(CircleShape)
                .background(Color.White),
        )
    }
}

@Composable
private fun HiddenModulesHintCard(
    message: String,
    onCustomize: () -> Unit,
) {
    val p = LocalWorkBuddyPalette.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(WorkBuddyRadii.Card),
        color = p.surface,
        shadowElevation = if (p.isDark) 0.dp else 1.5.dp,
        border = if (p.isDark) BorderStroke(1.dp, p.cardBorderColor) else null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 34.dp, horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.Tune,
                contentDescription = null,
                tint = p.inkTertiary,
                modifier = Modifier.size(24.dp),
            )
            Text(
                text = message,
                color = p.inkSecondary,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
                    .background(p.btnPrimaryBg)
                    .clickable(onClick = onCustomize)
                    .padding(horizontal = 14.dp, vertical = 7.dp),
            ) {
                Text(
                    text = "定制显示模块",
                    color = p.btnPrimaryInk,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun FallbackMonitorCard(
    reason: String,
    projectsCount: Int,
    conversationsCount: Int,
    wsConnected: Boolean,
    onRetry: () -> Unit,
) {
    val p = LocalWorkBuddyPalette.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(WorkBuddyRadii.Card),
        color = p.surface,
        shadowElevation = if (p.isDark) 0.dp else 1.5.dp,
        border = BorderStroke(1.dp, p.cardBorderColor),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = null,
                    tint = p.emerald,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = "未检测到桌面用量账本",
                    color = p.inkPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Text(
                text = reason.ifBlank {
                    "请在电脑端升级 AgyPocket 插件或开启 usage-monitor，手机端即可自动零配额同步配额池、Token 费用、趋势热力图与上下文构成。"
                },
                color = p.inkSecondary,
                fontSize = 13.sp,
                lineHeight = 19.sp,
            )
            HorizontalDivider(color = p.hairline, thickness = 0.8.dp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround,
            ) {
                MiniStatCol("已同步项目", "$projectsCount")
                MiniStatCol("会话总数", "$conversationsCount")
                MiniStatCol("局域网桥接", if (wsConnected) "在线" else "断开")
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(p.btnPrimaryBg)
                    .clickable(onClick = onRetry)
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "重新检测电脑端监控数据",
                    color = p.btnPrimaryInk,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun MiniStatCol(label: String, value: String) {
    val p = LocalWorkBuddyPalette.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            color = p.inkPrimary,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            style = TabularNumStyle,
        )
        Text(label, color = p.inkSecondary, fontSize = 11.5.sp)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeroQuotaPoolsCard(
    health: UsageHealthSummary,
    planTier: UsagePlanTier?,
    badgeStyle: PlanBadgeStyle,
    pools: List<UsageQuotaPool>,
    isQuotaStale: Boolean,
    selectedPoolKey: String,
    onSelectPoolKey: (String) -> Unit,
) {
    val p = LocalWorkBuddyPalette.current
    val selectedPool = remember(pools, selectedPoolKey) {
        pools.find { it.poolKey == selectedPoolKey }
    }
    val hasTierBadge = planTier != null && planTier.displayLabel.isNotBlank()

    val cardBorderColor = if (hasTierBadge) {
        when (badgeStyle) {
            PlanBadgeStyle.PRISM -> if (p.isDark) Color(0x47A78BFA) else Color(0x368B5CF6)
            PlanBadgeStyle.AURORA -> if (p.isDark) Color(0x472DD4BF) else Color(0x3D00A885)
            PlanBadgeStyle.GOLD -> if (p.isDark) Color(0x47FBBF24) else Color(0x3DD97706)
            PlanBadgeStyle.CUTOUT -> p.subtleBorder
        }
    } else {
        p.cardBorderColor
    }

    Box(modifier = Modifier.fillMaxWidth()) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = if (hasTierBadge) 13.dp else 0.dp),
            shape = RoundedCornerShape(WorkBuddyRadii.Card),
            color = p.surface,
            shadowElevation = if (p.isDark) 0.dp else 1.5.dp,
            border = BorderStroke(1.dp, cardBorderColor),
        ) {
            Column(
                modifier = Modifier.padding(
                    start = 14.dp,
                    end = 14.dp,
                    top = if (hasTierBadge) 23.dp else 16.dp,
                    bottom = 15.dp,
                ),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(11.dp),
            ) {
                Text(
                    text = if (hasTierBadge) {
                        "Antigravity 桌面账号只读同步 · 点环查看周期明细"
                    } else {
                        "点按配额池圆环查看 5h / 周剩余与周期费用"
                    },
                    color = p.inkTertiary,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                )

                if (pools.isNotEmpty()) {
                    if (pools.size <= 3) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.Top,
                        ) {
                            pools.forEach { pool ->
                                ConcentricQuotaRingGauge(
                                    pool = pool,
                                    weeklyColor = p.linkBlue,
                                    selected = selectedPoolKey == pool.poolKey,
                                    onClick = { onSelectPoolKey(pool.poolKey) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    } else {
                        val rows = pools.chunked(2)
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            rows.forEach { rowPools ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    rowPools.forEach { pool ->
                                        ConcentricQuotaRingGauge(
                                            pool = pool,
                                            weeklyColor = p.linkBlue,
                                            selected = selectedPoolKey == pool.poolKey,
                                            onClick = { onSelectPoolKey(pool.poolKey) },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    if (rowPools.size == 1) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = selectedPool != null,
                        enter = expandVertically(tween(220, easing = WorkBuddyMotion.SpringEasing)) + fadeIn(tween(180)),
                        exit = shrinkVertically(tween(200, easing = WorkBuddyMotion.SpringEasing)) + fadeOut(tween(140)),
                    ) {
                        selectedPool?.let { sp ->
                            PoolDetailDrawer(pool = sp)
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        LegendSquareChip(color = p.emerald, label = "外环 5h 剩余")
                        LegendSquareChip(color = p.linkBlue, label = "内环 周剩余")
                        LegendSquareChip(color = p.warnAmber, label = "<35% 警戒")
                        if (isQuotaStale) {
                            Text(
                                text = "· 缓存快照",
                                color = p.warnAmber,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                } else {
                    val poolPct = health.tightestPoolPct?.coerceIn(0, 100)
                    val poolColor = when {
                        poolPct == null -> p.inkTertiary
                        poolPct <= 15 -> p.dangerRed
                        poolPct <= 35 -> p.warnAmber
                        else -> p.emerald
                    }
                    SingleHealthRingGauge(
                        fraction = (poolPct ?: 0) / 100f,
                        valueText = poolPct?.let { "$it%" } ?: "--",
                        label = "${health.tightestPoolName.take(10)}余量",
                        subLabel = "配额池",
                        color = poolColor,
                        modifier = Modifier.width(116.dp),
                    )
                }
            }
        }

        if (hasTierBadge && planTier != null) {
            PlanTierCrestBadge(
                planTier = planTier,
                style = badgeStyle,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        }
    }
}

@Composable
private fun PoolDetailDrawer(pool: UsageQuotaPool) {
    val p = LocalWorkBuddyPalette.current
    val r5 = formatCountdown(pool.reset5hMs)
    val rw = formatCountdown(pool.resetWeeklyMs)
    val cycleCost = when {
        pool.cycleWeeklyCostUsd > 0.0 -> formatUsd(pool.cycleWeeklyCostUsd)
        pool.cycle5hCostUsd > 0.0 -> formatUsd(pool.cycle5hCostUsd)
        else -> "$0.00"
    }
    val costLabel = if (pool.cycleWeeklyCostUsd > 0.0) "本周估算" else "5h 估算"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(p.muted)
            .padding(11.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "${pool.poolName} 明细",
                color = p.inkPrimary,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = when {
                    r5.isNotBlank() -> "5h 重置 $r5"
                    rw.isNotBlank() -> "周重置 $rw"
                    else -> "点击圆环收起"
                },
                color = p.inkSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                softWrap = false,
                style = TabularNumStyle,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            PoolMetricTile(
                label = "5h 剩余",
                value = pool.remaining5hPct?.let { "$it%" } ?: "--",
                sub = when {
                    pool.cycle5hTokens > 0L -> formatCompactTokens(pool.cycle5hTokens)
                    r5.isNotBlank() -> r5
                    else -> "5h 周期"
                },
                modifier = Modifier.weight(1f),
            )
            PoolMetricTile(
                label = "本周剩余",
                value = pool.remainingWeeklyPct?.let { "$it%" } ?: "--",
                sub = when {
                    rw.isNotBlank() -> "重置 $rw"
                    pool.cycleWeeklyTokens > 0L -> formatCompactTokens(pool.cycleWeeklyTokens)
                    else -> "周周期"
                },
                modifier = Modifier.weight(1f),
            )
            PoolMetricTile(
                label = costLabel,
                value = cycleCost,
                sub = if (pool.cycle5hCostUsd > 0.0 && pool.cycleWeeklyCostUsd > 0.0) {
                    "5h ${formatUsd(pool.cycle5hCostUsd)}"
                } else {
                    "周期估算"
                },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun PoolMetricTile(
    label: String,
    value: String,
    sub: String,
    modifier: Modifier = Modifier,
) {
    val p = LocalWorkBuddyPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(p.surface)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(1.5.dp),
    ) {
        Text(
            text = label,
            color = p.inkSecondary,
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            color = p.inkPrimary,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TabularNumStyle,
        )
        Text(
            text = sub,
            color = p.inkTertiary,
            fontSize = 9.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TabularNumStyle,
        )
    }
}

@Composable
private fun PlanTierCrestBadge(
    planTier: UsagePlanTier,
    style: PlanBadgeStyle,
    modifier: Modifier = Modifier,
) {
    val p = LocalWorkBuddyPalette.current
    val isDark = p.isDark
    val isCutout = style == PlanBadgeStyle.CUTOUT

    val gradColors = when (style) {
        PlanBadgeStyle.PRISM -> if (isDark) {
            listOf(Color(0xFF60A5FA), Color(0xFFA78BFA), Color(0xFFF472B6), Color(0xFFFBBF24))
        } else {
            listOf(Color(0xFF2563EB), Color(0xFF7C3AED), Color(0xFFEC4899), Color(0xFFF59E0B))
        }
        PlanBadgeStyle.AURORA -> if (isDark) {
            listOf(Color(0xFF2DD4BF), Color(0xFF38BDF8), Color(0xFF60A5FA), Color(0xFFC084FC))
        } else {
            listOf(Color(0xFF00A885), Color(0xFF0EA5E9), Color(0xFF3B82F6), Color(0xFF8B5CF6))
        }
        PlanBadgeStyle.GOLD -> if (isDark) {
            listOf(Color(0xFFFBBF24), Color(0xFFFB923C), Color(0xFFF472B6), Color(0xFFFDE047))
        } else {
            listOf(Color(0xFFB45309), Color(0xFFEA580C), Color(0xFFDB2777), Color(0xFFD97706))
        }
        PlanBadgeStyle.CUTOUT -> if (isDark) {
            listOf(Color(0xFF60A5FA), Color(0xFFC084FC), Color(0xFFF472B6), Color(0xFFFBBF24))
        } else {
            listOf(Color(0xFF2563EB), Color(0xFF9333EA), Color(0xFFEC4899), Color(0xFFF59E0B))
        }
    }

    val chipTint = when (style) {
        PlanBadgeStyle.PRISM, PlanBadgeStyle.CUTOUT ->
            if (isDark) Color(0x29A78BFA) else Color(0x177C3AED)
        PlanBadgeStyle.AURORA ->
            if (isDark) Color(0x2938BDF8) else Color(0x1A0EA5E9)
        PlanBadgeStyle.GOLD ->
            if (isDark) Color(0x26FBBF24) else Color(0x1AEA580C)
    }

    val transition = rememberInfiniteTransition(label = "plan-badge-flow")
    val flowProgress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "plan-badge-flow-phase",
    )
    val spanPx = with(LocalDensity.current) { 180.dp.toPx() }
    val shiftPx = flowProgress * spanPx * 1.15f
    val textBrush = Brush.linearGradient(
        colors = gradColors,
        start = Offset(-shiftPx, 0f),
        end = Offset(spanPx - shiftPx, spanPx * 0.10f),
        tileMode = TileMode.Mirror,
    )
    val borderBrush = Brush.linearGradient(
        colors = gradColors.map { it.copy(alpha = if (isDark) 0.65f else 0.55f) },
        start = Offset(-shiftPx, 0f),
        end = Offset(spanPx - shiftPx, spanPx * 0.10f),
        tileMode = TileMode.Mirror,
    )
    val starBrush = Brush.linearGradient(
        colors = listOf(gradColors.first(), gradColors[gradColors.size / 2], gradColors.last()),
    )

    val baseTitle = planTier.tierName.ifBlank { planTier.displayLabel }
    val multiplier = planTier.tierMultiplier
    val showStar = planTier.tierKey.lowercase(Locale.US) in setOf("ultra", "pro", "team")
    val showMultiplier = multiplier.isNotBlank() && !baseTitle.contains(multiplier, ignoreCase = true)

    val content: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .widthIn(max = 320.dp)
                .padding(
                    horizontal = if (isCutout) 11.dp else 12.dp,
                    vertical = if (isCutout) 3.dp else 4.5.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (showStar) {
                Canvas(modifier = Modifier.size(12.dp)) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val r = size.minDimension / 2f
                    val inner = r * 0.30f
                    val star = Path().apply {
                        moveTo(cx, cy - r)
                        quadraticTo(cx + inner * 0.35f, cy - inner * 0.35f, cx + r, cy)
                        quadraticTo(cx + inner * 0.35f, cy + inner * 0.35f, cx, cy + r)
                        quadraticTo(cx - inner * 0.35f, cy + inner * 0.35f, cx - r, cy)
                        quadraticTo(cx - inner * 0.35f, cy - inner * 0.35f, cx, cy - r)
                        close()
                    }
                    drawPath(path = star, brush = starBrush)
                }
            }
            Text(
                text = baseTitle,
                style = TextStyle(
                    brush = textBrush,
                    fontSize = if (isCutout) 12.5.sp else 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.2.sp,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (showMultiplier) {
                Text(
                    text = "·",
                    modifier = Modifier.graphicsLayer { alpha = 0.65f },
                    style = TextStyle(
                        brush = textBrush,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
                        .background(chipTint)
                        .padding(horizontal = 6.dp, vertical = 1.5.dp),
                ) {
                    Text(
                        text = multiplier,
                        maxLines = 1,
                        softWrap = false,
                        style = TextStyle(
                            brush = textBrush,
                            fontFamily = MonoSmallStyle.fontFamily,
                            fontSize = if (isCutout) 11.sp else 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                        ),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
                    .background(p.muted)
                    .padding(horizontal = 5.5.dp, vertical = 1.5.dp),
            ) {
                Text(
                    text = "桌面账号只读",
                    color = p.inkSecondary,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }

    if (isCutout) {
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
                .background(p.canvas),
        ) {
            content()
        }
    } else {
        Surface(
            modifier = modifier,
            shape = RoundedCornerShape(WorkBuddyRadii.Pill),
            color = p.surface,
            shadowElevation = if (isDark) 3.dp else 4.dp,
            border = BorderStroke(1.2.dp, borderBrush),
        ) {
            content()
        }
    }
}

@Composable
private fun LegendSquareChip(color: Color, label: String) {
    val p = LocalWorkBuddyPalette.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(7.5.dp)
                .clip(RoundedCornerShape(2.5.dp))
                .background(color),
        )
        Text(
            text = label,
            color = p.inkTertiary,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun ConcentricQuotaRingGauge(
    pool: UsageQuotaPool,
    weeklyColor: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = LocalWorkBuddyPalette.current
    val pct5h = pool.remaining5hPct?.coerceIn(0, 100)
    val pctWk = pool.remainingWeeklyPct?.coerceIn(0, 100)
    val isWarn = (pct5h != null && pct5h <= 35) || (pctWk != null && pctWk <= 35)

    val outerColor = when {
        pct5h == null -> p.inkTertiary
        pct5h <= 15 -> p.dangerRed
        pct5h <= 35 -> p.warnAmber
        else -> p.emerald
    }
    val innerColor = when {
        pctWk == null -> p.inkTertiary
        pctWk <= 15 -> p.dangerRed
        pctWk <= 35 -> p.warnAmber
        else -> weeklyColor
    }

    val shortTitle = remember(pool.poolName, pool.poolKey) {
        pool.poolName
            .replace("模型池", "")
            .trim()
            .ifBlank { pool.poolKey }
    }
    val resetHint = remember(pool.reset5hMs, pool.resetWeeklyMs, pct5h, pctWk) {
        val r5 = formatCountdown(pool.reset5hMs)
        val rw = formatCountdown(pool.resetWeeklyMs)
        when {
            r5.isNotBlank() -> "5h $r5"
            rw.isNotBlank() -> "周 $rw"
            pct5h == 100 && (pctWk == null || pctWk == 100) -> "满额"
            else -> "配额池"
        }
    }

    val tileBg by animateColorAsState(
        targetValue = if (selected) p.muted else Color.Transparent,
        animationSpec = tween(180),
        label = "quota-ring-bg",
    )

    BoxWithConstraints(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(tileBg)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        val ringSize: Dp = minOf(82.dp, maxOf(62.dp, maxWidth - 6.dp))
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(
                modifier = Modifier.size(ringSize),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val outerStroke = 6.2.dp.toPx()
                    val ringGap = 3.2.dp.toPx()
                    val innerStroke = 5.2.dp.toPx()

                    // Outer ring (5h quota)
                    val outerPad = outerStroke / 2f
                    val outerSize = Size(size.width - outerStroke, size.height - outerStroke)
                    drawArc(
                        color = p.muted,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(outerPad, outerPad),
                        size = outerSize,
                        style = Stroke(width = outerStroke, cap = StrokeCap.Round),
                    )
                    if (pct5h != null && pct5h > 0) {
                        drawArc(
                            color = outerColor,
                            startAngle = -90f,
                            sweepAngle = 360f * (pct5h / 100f),
                            useCenter = false,
                            topLeft = Offset(outerPad, outerPad),
                            size = outerSize,
                            style = Stroke(width = outerStroke, cap = StrokeCap.Round),
                        )
                    }

                    // Inner ring (Weekly quota)
                    val innerInset = outerStroke + ringGap + innerStroke / 2f
                    val innerDiameter = (size.width - innerInset * 2f).coerceAtLeast(10f)
                    val innerSize = Size(innerDiameter, innerDiameter)
                    drawArc(
                        color = p.muted,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(innerInset, innerInset),
                        size = innerSize,
                        style = Stroke(width = innerStroke, cap = StrokeCap.Round),
                    )
                    if (pctWk != null && pctWk > 0) {
                        drawArc(
                            color = innerColor,
                            startAngle = -90f,
                            sweepAngle = 360f * (pctWk / 100f),
                            useCenter = false,
                            topLeft = Offset(innerInset, innerInset),
                            size = innerSize,
                            style = Stroke(width = innerStroke, cap = StrokeCap.Round),
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = pct5h?.let { "$it%" } ?: "--",
                        color = p.inkPrimary,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 15.sp,
                        maxLines = 1,
                        softWrap = false,
                        style = TabularNumStyle,
                    )
                    Text(
                        text = pctWk?.let { "周$it%" } ?: "--",
                        color = innerColor,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = 11.5.sp,
                        maxLines = 1,
                        softWrap = false,
                        style = TabularNumStyle,
                    )
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = shortTitle,
                    color = p.inkPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = resetHint,
                    color = if (isWarn) p.warnAmber else p.inkSecondary,
                    fontSize = 10.5.sp,
                    fontWeight = if (isWarn) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TabularNumStyle,
                )
            }
        }
    }
}

@Composable
private fun SingleHealthRingGauge(
    fraction: Float,
    valueText: String,
    label: String,
    subLabel: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val p = LocalWorkBuddyPalette.current
    Column(
        modifier = modifier.padding(vertical = 4.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier.size(82.dp),
            contentAlignment = Alignment.Center,
        ) {
            SingleRingCanvas(
                fraction = fraction,
                color = color,
                trackColor = p.muted,
                strokeWidth = 7.dp,
                modifier = Modifier.fillMaxSize(),
            )
            Text(
                text = valueText,
                color = p.inkPrimary,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Bold,
                style = TabularNumStyle,
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = label,
                color = p.inkPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subLabel.isNotBlank()) {
                Text(
                    text = subLabel,
                    color = p.inkSecondary,
                    fontSize = 10.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun SingleRingCanvas(
    fraction: Float,
    color: Color,
    trackColor: Color,
    strokeWidth: Dp,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val sw = strokeWidth.toPx()
        val pad = sw / 2f
        val arcSize = Size(size.width - sw, size.height - sw)
        drawArc(
            color = trackColor,
            startAngle = -90f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = Offset(pad, pad),
            size = arcSize,
            style = Stroke(width = sw, cap = StrokeCap.Round),
        )
        val clamped = fraction.coerceIn(0f, 1f)
        if (clamped > 0f) {
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = 360f * clamped,
                useCenter = false,
                topLeft = Offset(pad, pad),
                size = arcSize,
                style = Stroke(width = sw, cap = StrokeCap.Round),
            )
        }
    }
}

private fun contextSegmentColors(p: WorkBuddyPalette): List<Color> = listOf(
    p.emerald,
    p.linkBlue,
    p.inkPrimary.copy(alpha = if (p.isDark) 0.80f else 0.78f),
    p.warnAmber,
    p.subagentSlate,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LiveContextCard(
    health: UsageHealthSummary,
    session: UsageSessionStats?,
    activeSessions: List<UsageSessionStats>,
    comp: List<UsageContextSegment>,
    contextExpanded: Boolean,
    onToggleContextExpanded: () -> Unit,
    onSelectSession: (String) -> Unit,
    onJumpConversation: (UsageSessionStats) -> Unit,
) {
    val p = LocalWorkBuddyPalette.current
    val ctxPct = (session?.usedPct ?: health.contextUsedPct)?.coerceIn(0.0, 100.0)
    val ctxColor = when {
        ctxPct == null -> p.inkTertiary
        ctxPct >= 82.0 -> p.dangerRed
        ctxPct >= 65.0 -> p.warnAmber
        else -> p.emerald
    }

    val liveTps = session?.latestTps ?: session?.avgTps ?: health.latestTps
    val liveTtft = session?.latestTtftSec ?: session?.avgTtftSec ?: health.latestTtftSec
    val isRunning = session?.isRunning == true || health.runningCount > 0

    val sessionTitle = when {
        session == null -> "暂无近期活跃会话"
        session.title.isNotBlank() -> session.title
        else -> "最近会话 (${session.cascadeId.take(8)})"
    }

    val ctxSubParts = buildList {
        if (session?.contextTokens != null && session.limitTokens != null && session.limitTokens > 0L) {
            add("${formatCompactTokens(session.contextTokens)} / ${formatCompactTokens(session.limitTokens)}")
        } else if (session != null && session.totalTokens > 0L) {
            add("累计 ${formatCompactTokens(session.totalTokens)}")
        } else {
            add("等待桌面会话遥测")
        }
        val projLabel = session?.projectName?.ifBlank { session.workspaceName }.orEmpty()
        if (projLabel.isNotBlank()) add(projLabel)
    }

    val segColors = remember(p) { contextSegmentColors(p) }
    val fillFrac = ((ctxPct ?: 100.0) / 100.0).toFloat().coerceIn(0.05f, 1f)
    val canJumpSession = session != null && session.cascadeId.isNotBlank()

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(WorkBuddyRadii.Card),
        color = p.surface,
        shadowElevation = if (p.isDark) 0.dp else 1.5.dp,
        border = if (p.isDark) BorderStroke(1.dp, p.cardBorderColor) else null,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Optional multi-session switcher chips when 2+ desktop sessions are concurrently active
            if (activeSessions.size >= 2) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    activeSessions.forEachIndexed { idx, s ->
                        val selected = session?.cascadeId.equals(s.cascadeId, ignoreCase = true)
                        val label = s.projectName.ifBlank { s.workspaceName.ifBlank { "会话 ${idx + 1}" } }
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
                                .background(if (selected) p.btnPrimaryBg else p.muted)
                                .clickable { onSelectSession(s.cascadeId) }
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            if (s.isRunning) {
                                WorkBuddyEmeraldDot(active = true, pulse = false, size = 5.5.dp)
                            }
                            Text(
                                text = label,
                                color = if (selected) p.btnPrimaryInk else p.inkSecondary,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }

            // Compact context ring + active session details & direct jump
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(13.dp),
            ) {
                Box(
                    modifier = Modifier.size(62.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    SingleRingCanvas(
                        fraction = ((ctxPct ?: 0.0) / 100.0).toFloat(),
                        color = ctxColor,
                        trackColor = p.muted,
                        strokeWidth = 6.dp,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = ctxPct?.let { String.format(Locale.US, "%.0f%%", it) } ?: "--",
                            color = p.inkPrimary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 15.sp,
                            style = TabularNumStyle,
                        )
                        Text(
                            text = "上下文",
                            color = p.inkTertiary,
                            fontSize = 9.sp,
                            lineHeight = 11.sp,
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            WorkBuddyEmeraldDot(active = isRunning, pulse = isRunning, size = 6.5.dp)
                            Text(
                                text = "当前活跃会话",
                                color = p.inkSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                        if (session != null && session.model.isNotBlank() && session.model != "--") {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = session.model,
                                style = MonoSmallStyle,
                                color = p.inkSecondary,
                                fontSize = 10.5.sp,
                                textAlign = TextAlign.End,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (canJumpSession && session != null) {
                                    Modifier.clickable { onJumpConversation(session) }
                                } else {
                                    Modifier
                                },
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = sessionTitle,
                            color = p.inkPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (canJumpSession) {
                            Icon(
                                imageVector = Icons.Outlined.ChevronRight,
                                contentDescription = "直达会话",
                                tint = p.inkTertiary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }

                    Text(
                        text = ctxSubParts.joinToString(" · "),
                        color = p.inkSecondary,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TabularNumStyle,
                    )

                    if (liveTps != null || liveTtft != null || session?.cacheHitPct != null) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.padding(top = 4.dp),
                        ) {
                            if (liveTps != null) {
                                LiveMetricPill(
                                    text = String.format(Locale.US, "%.1f tok/s", liveTps),
                                    bg = p.emeraldSoft,
                                    fg = p.emerald,
                                )
                            }
                            if (liveTtft != null) {
                                LiveMetricPill(
                                    text = String.format(Locale.US, "TTFT %.2fs", liveTtft),
                                    bg = p.muted,
                                    fg = p.inkPrimary,
                                )
                            }
                            session?.cacheHitPct?.let { cachePct ->
                                LiveMetricPill(
                                    text = String.format(Locale.US, "缓存 %.0f%%", cachePct),
                                    bg = p.muted,
                                    fg = p.inkSecondary,
                                )
                            }
                        }
                    }
                }
            }

            // Collapsible 4-Color Context Composition Bar & 360dp-safe 2-line legend tiles
            if (session != null || comp.isNotEmpty()) {
                HorizontalDivider(color = p.hairline, thickness = 0.8.dp)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (comp.isNotEmpty()) {
                                Modifier.clickable(onClick = onToggleContextExpanded)
                            } else {
                                Modifier
                            },
                        ),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "4 色上下文构成",
                            color = p.inkSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false,
                        )
                        Spacer(Modifier.width(8.dp))
                        if (comp.isNotEmpty()) {
                            Row(
                                modifier = Modifier.weight(1f, fill = false),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = String.format(
                                        Locale.US,
                                        "%s %.0f%% · %s",
                                        comp.first().label,
                                        comp.first().pct,
                                        if (contextExpanded) "收起明细" else "展开明细",
                                    ),
                                    color = p.linkBlue,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = TabularNumStyle,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                Icon(
                                    imageVector = if (contextExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                    contentDescription = if (contextExpanded) "收起明细" else "展开明细",
                                    tint = p.linkBlue,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        } else {
                            Text(
                                text = ctxPct?.let { String.format(Locale.US, "已占 %.1f%%", it) } ?: "等待构成明细",
                                color = p.inkTertiary,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                softWrap = false,
                                style = TabularNumStyle,
                            )
                        }
                    }

                    // 4-color segmented bar
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(9.dp)
                            .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
                            .background(p.muted),
                    ) {
                        if (comp.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fillFrac)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
                                    .background(p.emerald),
                            )
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth(fillFrac)
                                    .fillMaxHeight(),
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                comp.forEachIndexed { idx, seg ->
                                    val w = (seg.pct / 100.0).toFloat().coerceAtLeast(0.02f)
                                    Box(
                                        modifier = Modifier
                                            .weight(w)
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(segColors[idx % segColors.size]),
                                    )
                                }
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = contextExpanded && comp.isNotEmpty(),
                    enter = expandVertically(tween(220, easing = WorkBuddyMotion.SpringEasing)) + fadeIn(tween(180)),
                    exit = shrinkVertically(tween(200, easing = WorkBuddyMotion.SpringEasing)) + fadeOut(tween(140)),
                ) {
                    ContextLegendGrid(comp = comp, segColors = segColors)
                }
            }
        }
    }
}

/**
 * 2-column 4-color context legend grid with strict 2-line tile layout
 * (Line 1: color dot + Chinese label; Line 2: percentage + token count)
 * so narrow 360dp viewports never clip or awkwardly break numbers.
 */
@Composable
private fun ContextLegendGrid(
    comp: List<UsageContextSegment>,
    segColors: List<Color>,
) {
    val pairs = remember(comp) { comp.chunked(2) }
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        pairs.forEachIndexed { rowIdx, pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val leftIdx = rowIdx * 2
                ContextLegendTile(
                    seg = pair[0],
                    color = segColors[leftIdx % segColors.size],
                    modifier = Modifier.weight(1f),
                )
                if (pair.size > 1) {
                    ContextLegendTile(
                        seg = pair[1],
                        color = segColors[(leftIdx + 1) % segColors.size],
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun ContextLegendTile(
    seg: UsageContextSegment,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val p = LocalWorkBuddyPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(11.dp))
            .background(p.canvas)
            .border(0.8.dp, p.subtleBorder, RoundedCornerShape(11.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(3.5.dp),
    ) {
        // Line 1: Color swatch + Chinese label
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(RoundedCornerShape(2.5.dp))
                    .background(color),
            )
            Text(
                text = seg.label,
                color = p.inkSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        // Line 2: Share % + Compact Token count
        Text(
            text = String.format(Locale.US, "%.0f%% · %s", seg.pct, formatCompactTokens(seg.tokens)),
            color = p.inkPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            style = TabularNumStyle,
        )
    }
}

@Composable
private fun LiveMetricPill(
    text: String,
    bg: Color,
    fg: Color,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
            .background(bg)
            .padding(horizontal = 8.5.dp, vertical = 3.dp),
    ) {
        Text(
            text = text,
            style = MonoSmallStyle,
            color = fg,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun KpiSummaryCard(
    range: String,
    bucket: UsageWindowBucket?,
    onSelectRange: (String) -> Unit,
) {
    val p = LocalWorkBuddyPalette.current
    val b = bucket ?: UsageWindowBucket()
    val titlePrefix = when (range) {
        "today" -> "今日"
        "7d" -> "近 7 天"
        "30d" -> "近 30 天"
        else -> "累计"
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(WorkBuddyRadii.Card),
        color = p.surface,
        shadowElevation = if (p.isDark) 0.dp else 1.5.dp,
        border = if (p.isDark) BorderStroke(1.dp, p.cardBorderColor) else null,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "指标汇总",
                    color = p.inkPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "本地估算账本",
                    color = p.inkSecondary,
                    fontSize = 11.5.sp,
                )
            }

            WorkBuddySegmentedControl(
                items = listOf(
                    WorkBuddySegmentItem("today", "今天"),
                    WorkBuddySegmentItem("7d", "7天"),
                    WorkBuddySegmentItem("30d", "30天"),
                    WorkBuddySegmentItem("all", "全部"),
                ),
                value = range,
                onValueChange = onSelectRange,
            )

            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    KpiInsetTile(
                        label = "${titlePrefix}总 Token",
                        value = if (bucket != null) formatCompactTokens(b.totalTokens) else "--",
                        subtitle = if (bucket != null) "${b.calls} 次调用 · ${b.sessions} 会话" else "等待同步",
                        valueColor = p.inkPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    KpiInsetTile(
                        label = "${titlePrefix}估算费用",
                        value = if (bucket != null) formatUsd(b.costUsd) else "--",
                        subtitle = if (bucket != null) "输入 ${formatCompactTokens(b.inputTokens)}" else "等待同步",
                        valueColor = p.inkPrimary,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    KpiInsetTile(
                        label = "缓存命中率",
                        value = b.cacheHitPct?.let { String.format(Locale.US, "%.1f%%", it) } ?: "--",
                        subtitle = if (bucket != null) "读取 ${formatCompactTokens(b.cacheReadTokens)}" else "等待同步",
                        valueColor = p.emerald,
                        modifier = Modifier.weight(1f),
                    )
                    KpiInsetTile(
                        label = "缓存节省金额",
                        value = if (bucket != null) formatUsd(b.savedCostUsd) else "--",
                        subtitle = "相对无缓存费用",
                        valueColor = p.emerald,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun KpiInsetTile(
    label: String,
    value: String,
    subtitle: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    val p = LocalWorkBuddyPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(15.dp))
            .background(p.canvas)
            .border(1.dp, p.subtleBorder, RoundedCornerShape(15.dp))
            .padding(horizontal = 13.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(3.5.dp),
    ) {
        Text(
            text = label,
            color = p.inkSecondary,
            fontSize = 11.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            color = valueColor,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.4).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TabularNumStyle,
        )
        Text(
            text = subtitle,
            color = p.inkSecondary,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TabularNumStyle,
        )
    }
}

@Composable
private fun TrendAndHeatmapCard(
    daily14: List<UsageDailyPoint>,
    heatmapDays: List<UsageDailyPoint>,
    chartMode: String,
    selectedDate: String,
    onChartModeChange: (String) -> Unit,
    onSelectDate: (String) -> Unit,
) {
    val p = LocalWorkBuddyPalette.current
    val activeList = if (chartMode == "heatmap" && heatmapDays.isNotEmpty()) heatmapDays else daily14
    val selectedPoint = remember(activeList, selectedDate) {
        activeList.find { it.date == selectedDate }
            ?: activeList.lastOrNull { it.totalTokens > 0L }
            ?: activeList.lastOrNull()
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(WorkBuddyRadii.Card),
        color = p.surface,
        shadowElevation = if (p.isDark) 0.dp else 1.5.dp,
        border = if (p.isDark) BorderStroke(1.dp, p.cardBorderColor) else null,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "消耗走势",
                    color = p.inkPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Box(modifier = Modifier.width(152.dp)) {
                    WorkBuddySegmentedControl(
                        items = listOf(
                            WorkBuddySegmentItem("trend", "14天柱状"),
                            WorkBuddySegmentItem("heatmap", "42天热力"),
                        ),
                        value = chartMode,
                        onValueChange = onChartModeChange,
                        compact = true,
                    )
                }
            }

            if (selectedPoint != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(p.muted)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(color = p.inkPrimary, fontWeight = FontWeight.SemiBold)) {
                                append(selectedPoint.date)
                            }
                            withStyle(SpanStyle(color = p.inkSecondary)) {
                                append(" · ${selectedPoint.calls} 次调用")
                            }
                        },
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TabularNumStyle,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${formatCompactTokens(selectedPoint.totalTokens)} · ${formatUsd(selectedPoint.costUsd)}",
                        style = MonoSmallStyle,
                        color = p.inkPrimary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }

            if (chartMode == "trend") {
                val maxTok = max(1L, daily14.maxOfOrNull { it.totalTokens } ?: 1L)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(116.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    daily14.forEachIndexed { idx, pt ->
                        val frac = if (pt.totalTokens > 0L) {
                            (pt.totalTokens.toDouble() / maxTok.toDouble()).toFloat().coerceIn(0.08f, 1f)
                        } else {
                            0.08f
                        }
                        val isLast = idx == daily14.lastIndex
                        val isSel = pt.date == selectedPoint?.date
                        val barColor = when {
                            isSel -> if (isLast) p.emerald else p.inkPrimary
                            isLast && pt.totalTokens > 0L -> p.emerald.copy(alpha = 0.72f)
                            pt.totalTokens > 0L -> p.mutedStrong
                            else -> p.muted
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clickable { onSelectDate(pt.date) },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom,
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                contentAlignment = Alignment.BottomCenter,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.85f)
                                        .fillMaxHeight(frac)
                                        .clip(
                                            RoundedCornerShape(
                                                topStart = 5.dp,
                                                topEnd = 5.dp,
                                                bottomStart = 2.dp,
                                                bottomEnd = 2.dp,
                                            ),
                                        )
                                        .background(barColor),
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = if (isLast) "今" else tailDay(pt.date),
                                color = if (isSel) p.inkPrimary else p.inkTertiary,
                                fontSize = 9.5.sp,
                                fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                softWrap = false,
                                style = TabularNumStyle,
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(tailDate(daily14.firstOrNull()?.date), color = p.inkTertiary, fontSize = 10.5.sp)
                    Text("点击柱条查看单日明细", color = p.inkTertiary, fontSize = 10.5.sp)
                    Text(tailDate(daily14.lastOrNull()?.date), color = p.inkTertiary, fontSize = 10.5.sp)
                }
            } else {
                // 6 rows x 7 cols = 42 days emerald heatmap
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        listOf("一", "二", "三", "四", "五", "六", "日").forEach { w ->
                            Text(
                                text = w,
                                color = p.inkTertiary,
                                fontSize = 10.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    val rows = heatmapDays.chunked(7)
                    rows.forEach { week ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            week.forEach { day ->
                                val cellColor = when (day.level) {
                                    4 -> p.emerald
                                    3 -> lerp(p.muted, p.emerald, 0.72f)
                                    2 -> lerp(p.muted, p.emerald, 0.45f)
                                    1 -> lerp(p.muted, p.emerald, 0.22f)
                                    else -> p.muted
                                }
                                val isSel = day.date == selectedPoint?.date
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1.32f)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(cellColor)
                                        .then(
                                            if (isSel) {
                                                Modifier.border(1.5.dp, p.inkPrimary, RoundedCornerShape(6.dp))
                                            } else {
                                                Modifier
                                            },
                                        )
                                        .clickable { onSelectDate(day.date) },
                                )
                            }
                            repeat(7 - week.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("近 6 周每日消耗热度", color = p.inkTertiary, fontSize = 10.5.sp)
                    Text("点击色块查明细", color = p.inkTertiary, fontSize = 10.5.sp)
                }
            }
        }
    }
}

@Composable
private fun RankingCard(
    models: List<UsageModelRank>,
    workspaces: List<UsageWorkspaceRank>,
    rankMode: String,
    onRankModeChange: (String) -> Unit,
    onOpenWorkspaceProject: (String, String) -> Unit,
) {
    val p = LocalWorkBuddyPalette.current

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(WorkBuddyRadii.Card),
        color = p.surface,
        shadowElevation = if (p.isDark) 0.dp else 1.5.dp,
        border = if (p.isDark) BorderStroke(1.dp, p.cardBorderColor) else null,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "消耗排行",
                    color = p.inkPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Box(modifier = Modifier.width(136.dp)) {
                    WorkBuddySegmentedControl(
                        items = listOf(
                            WorkBuddySegmentItem("models", "按模型"),
                            WorkBuddySegmentItem("projects", "按项目"),
                        ),
                        value = rankMode,
                        onValueChange = onRankModeChange,
                        compact = true,
                    )
                }
            }

            if (rankMode == "models") {
                val list = remember(models) { models.take(6) }
                if (list.isEmpty()) {
                    Text(
                        text = "暂无模型消耗记录",
                        color = p.inkSecondary,
                        fontSize = 12.5.sp,
                        modifier = Modifier.padding(vertical = 10.dp),
                    )
                } else {
                    val maxTok = max(1L, list.maxOfOrNull { it.totalTokens } ?: 1L)
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        list.forEachIndexed { idx, m ->
                            val frac = (m.totalTokens.toDouble() / maxTok.toDouble()).toFloat().coerceIn(0.05f, 1f)
                            RankBarRow(
                                label = m.label,
                                sessionHint = null,
                                trailingTokens = formatCompactTokens(m.totalTokens),
                                trailingCost = formatUsd(m.costUsd),
                                fraction = frac,
                                barColor = if (idx == 0) {
                                    p.emerald
                                } else {
                                    p.inkPrimary.copy(alpha = if (p.isDark) 0.72f else 0.78f)
                                },
                                showArrow = false,
                            )
                        }
                    }
                }
            } else {
                val list = remember(workspaces) { workspaces.take(6) }
                if (list.isEmpty()) {
                    Text(
                        text = "暂无项目消耗记录",
                        color = p.inkSecondary,
                        fontSize = 12.5.sp,
                        modifier = Modifier.padding(vertical = 10.dp),
                    )
                } else {
                    val maxTok = max(1L, list.maxOfOrNull { it.totalTokens } ?: 1L)
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        list.forEachIndexed { idx, ws ->
                            val frac = (ws.totalTokens.toDouble() / maxTok.toDouble()).toFloat().coerceIn(0.05f, 1f)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onOpenWorkspaceProject(ws.workspaceName, ws.workspacePath) }
                                    .padding(horizontal = 4.dp, vertical = 4.dp),
                            ) {
                                RankBarRow(
                                    label = ws.workspaceName,
                                    sessionHint = if (ws.sessions > 0) "${ws.sessions} 会话" else null,
                                    trailingTokens = formatCompactTokens(ws.totalTokens),
                                    trailingCost = formatUsd(ws.costUsd),
                                    fraction = frac,
                                    barColor = if (idx == 0) {
                                        p.emerald
                                    } else {
                                        p.inkPrimary.copy(alpha = if (p.isDark) 0.72f else 0.78f)
                                    },
                                    showArrow = true,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RankBarRow(
    label: String,
    sessionHint: String?,
    trailingTokens: String,
    trailingCost: String,
    fraction: Float,
    barColor: Color,
    showArrow: Boolean,
) {
    val p = LocalWorkBuddyPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = label,
                    color = p.inkPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (sessionHint != null) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = sessionHint,
                        color = p.inkSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        softWrap = false,
                        style = TabularNumStyle,
                    )
                }
                if (showArrow) {
                    Icon(
                        imageVector = Icons.Outlined.ChevronRight,
                        contentDescription = null,
                        tint = p.inkTertiary,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = p.inkPrimary, fontWeight = FontWeight.SemiBold)) {
                        append(trailingTokens)
                    }
                    withStyle(SpanStyle(color = p.inkSecondary)) {
                        append(" · $trailingCost")
                    }
                },
                style = MonoSmallStyle,
                maxLines = 1,
                softWrap = false,
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
                .background(p.muted),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction.coerceIn(0.05f, 1f))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
                    .background(barColor),
            )
        }
    }
}

private fun formatCompactTokens(tokens: Long): String {
    if (tokens < 1_000L) return "$tokens"
    if (tokens < 1_000_000L) return String.format(Locale.US, "%.1fk", tokens / 1_000.0)
    if (tokens < 1_000_000_000L) return String.format(Locale.US, "%.2fM", tokens / 1_000_000.0)
    return String.format(Locale.US, "%.2fB", tokens / 1_000_000_000.0)
}

private fun formatUsd(cost: Double): String {
    if (cost <= 0.0) return "$0.00"
    return if (cost < 0.01) {
        String.format(Locale.US, "$%.4f", cost)
    } else {
        String.format(Locale.US, "$%.2f", cost)
    }
}

private fun formatCountdown(targetMs: Long?): String {
    if (targetMs == null || targetMs <= 0L) return ""
    val diffMs = targetMs - System.currentTimeMillis()
    if (diffMs <= 0L) return "即将重置"
    val totalMin = diffMs / 60_000L
    val days = totalMin / (24 * 60)
    val hours = (totalMin % (24 * 60)) / 60
    val mins = totalMin % 60
    return when {
        days > 0 -> "${days}d ${hours}h"
        hours > 0 -> "${hours}h ${mins}m"
        else -> "${mins}m"
    }
}

private fun tailDate(d: String?): String {
    if (d.isNullOrBlank()) return ""
    return if (d.length > 5) d.takeLast(5) else d
}

private fun tailDay(d: String?): String {
    if (d.isNullOrBlank()) return ""
    val parts = d.replace('/', '-').split('-')
    return parts.lastOrNull().orEmpty()
}
