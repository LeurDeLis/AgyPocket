package com.example.agypocket.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.agypocket.data.model.MonitorModule
import com.example.agypocket.data.model.UsageContextSegment
import com.example.agypocket.data.model.UsageDailyPoint
import com.example.agypocket.data.model.UsageHealthSummary
import com.example.agypocket.data.model.UsageModelRank
import com.example.agypocket.data.model.UsageOverviewResponse
import com.example.agypocket.data.model.UsageQuotaPool
import com.example.agypocket.data.model.UsageSessionStats
import com.example.agypocket.data.model.UsageWindowBucket
import com.example.agypocket.data.model.UsageWorkspaceRank
import com.example.agypocket.ui.components.StatusDot
import com.example.agypocket.ui.components.StatusTone
import com.example.agypocket.ui.components.TopBarActionButton
import com.example.agypocket.ui.state.AgyPocketUiState
import com.example.agypocket.ui.theme.AgyPocketThemeTokens
import com.example.agypocket.ui.theme.MonoSmallStyle
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt

private val SegmentColors = listOf(
    Color(0xFF0D9488),
    Color(0xFF3B82F6),
    Color(0xFF8B5CF6),
    Color(0xFFF59E0B),
    Color(0xFFEC4899),
)

private val SessionRingColors = listOf(
    Color(0xFF0D9488),
    Color(0xFF3B82F6),
    Color(0xFF8B5CF6),
    Color(0xFFF59E0B),
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun UsageMonitorScreen(
    state: AgyPocketUiState,
    onRefresh: () -> Unit,
    onSelectRange: (String) -> Unit,
    onToggleModule: (MonitorModule) -> Unit,
    onOpenWorkspaceProject: (String, String) -> Unit,
    onOpenConversation: (String) -> Unit = {},
) {
    val c = AgyPocketThemeTokens.colors
    val overview = state.usageOverview
    val visibleModules = state.preferences.visibleMonitorModules
    var showCustomizer by rememberSaveable { mutableStateOf(false) }

    val activeSessions = remember(overview?.activeSessions, overview?.session, overview?.contextComposition) {
        val list = overview?.activeSessions.orEmpty()
        if (list.isNotEmpty()) {
            list.mapIndexed { idx, s ->
                if (s.contextComposition.isEmpty() && idx == 0 && !overview?.contextComposition.isNullOrEmpty()) {
                    s.copy(contextComposition = overview!!.contextComposition)
                } else {
                    s
                }
            }
        } else {
            val single = overview?.session
            if (single != null) {
                listOf(
                    if (single.contextComposition.isEmpty()) {
                        single.copy(contextComposition = overview.contextComposition)
                    } else {
                        single
                    },
                )
            } else {
                emptyList()
            }
        }
    }

    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    val cardBoundsMap = remember { mutableStateMapOf<String, Rect>() }
    var showDetailPopup by remember { mutableStateOf(false) }
    var activePopupSessionId by remember { mutableStateOf("") }
    var retainedPopupSession by remember { mutableStateOf<UsageSessionStats?>(null) }
    var retainedPopupColor by remember { mutableStateOf(SessionRingColors.first()) }
    var retainedOriginBounds by remember { mutableStateOf<Rect?>(null) }

    val livePopupSession = remember(activeSessions, activePopupSessionId, retainedPopupSession) {
        activeSessions.find { it.cascadeId.equals(activePopupSessionId, ignoreCase = true) }
            ?: retainedPopupSession
    }
    val popupExpandProgress by animateFloatAsState(
        targetValue = if (showDetailPopup && livePopupSession != null) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.80f,
            stiffness = 125f,
        ),
        label = "session-liquid-popup-expand",
    )

    BackHandler(enabled = showDetailPopup) {
        showDetailPopup = false
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                rootOrigin = coords.positionInRoot()
            },
    ) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg),
    ) {
        // Header with Module Customizer + Refresh
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "监控态势",
                    color = c.textPrimary,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.3).sp,
                )
                val sourceHint = when {
                    overview == null && state.isLoadingUsage -> "正在读取电脑端用量账本…"
                    overview?.installed == true -> "数据源 · usage-monitor 本地账本"
                    else -> "基础桥接视图"
                }
                Text(
                    text = sourceHint,
                    color = c.textMuted,
                    fontSize = 12.sp,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (showCustomizer) c.accentSoft else c.surfaceRaised)
                        .clickable { showCustomizer = !showCustomizer }
                        .padding(horizontal = 11.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Tune,
                        contentDescription = "自定义模块",
                        tint = if (showCustomizer) c.accent else c.textSecondary,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = if (showCustomizer) "完成" else "模块",
                        color = if (showCustomizer) c.accent else c.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }

                TopBarActionButton(
                    icon = Icons.Outlined.Refresh,
                    contentDescription = "刷新监控数据",
                    onClick = onRefresh,
                )
            }
        }

        PullToRefreshBox(
            isRefreshing = state.isLoadingUsage,
            onRefresh = onRefresh,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 108.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Scheme 3: Module Visibility Customizer Strip
                if (showCustomizer) {
                    item(key = "module-customizer") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = c.surface,
                            border = BorderStroke(1.dp, c.accentBorder),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = "自定义显示模块（勾选立即生效并保存）",
                                    color = c.textSecondary,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    MonitorModule.entries.forEach { mod ->
                                        val selected = visibleModules.contains(mod)
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(if (selected) c.accentSoft else c.surfaceRaised)
                                                .clickable { onToggleModule(mod) }
                                                .padding(horizontal = 12.dp, vertical = 6.dp),
                                        ) {
                                            Text(
                                                text = if (selected) "✓ ${mod.label}" else "+ ${mod.label}",
                                                color = if (selected) c.accent else c.textMuted,
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Medium,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Error notice if network call failed
                if (!state.usageError.isNullOrBlank()) {
                    item(key = "usage-error") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = c.statusErr.copy(alpha = if (c.isDark) 0.14f else 0.08f),
                            border = BorderStroke(1.dp, c.statusErr.copy(alpha = 0.30f)),
                        ) {
                            Text(
                                text = "同步用量失败：${state.usageError}",
                                color = c.statusErr,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(14.dp),
                            )
                        }
                    }
                }

                // Graceful Fallback when usage-monitor is not installed on desktop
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
                } else {
                    val effectiveHealth = overview?.health
                        ?: state.usageSnapshot?.health
                        ?: UsageHealthSummary()
                    val pools = overview?.quotas?.pools
                        ?: state.usageSnapshot?.quotas?.pools.orEmpty()
                    val isQuotaStale = overview?.quotas?.isStale
                        ?: state.usageSnapshot?.quotas?.isStale
                        ?: false

                    // Scheme 3 Hero: Unified Multi-Ring Health & Concentric Quota Dashboard
                    item(key = "hero-multi-ring") {
                        MultiRingHealthHeroCard(
                            health = effectiveHealth,
                            session = overview?.session,
                            activeSessions = activeSessions,
                            pools = if (visibleModules.contains(MonitorModule.QUOTA)) pools else emptyList(),
                            showQuotas = visibleModules.contains(MonitorModule.QUOTA),
                            isQuotaStale = isQuotaStale,
                        )
                    }

                    // Time-window pill selector
                    item(key = "range-pills") {
                        RangePillBar(
                            selectedRange = state.usageRange,
                            onSelect = onSelectRange,
                        )
                    }

                    // Module 2: Live Active Sessions Multi-Card List (Tap any card -> Liquid-Detachment Floating Popup)
                    if (visibleModules.contains(MonitorModule.CONTEXT) && activeSessions.isNotEmpty()) {
                        item(key = "mod-context") {
                            ActiveSessionsMultiCardList(
                                sessions = activeSessions,
                                onCardBoundsChanged = { id, rect ->
                                    cardBoundsMap[id] = rect
                                },
                                onOpenSessionPopup = { session, accentColor ->
                                    activePopupSessionId = session.cascadeId
                                    retainedPopupSession = session
                                    retainedPopupColor = accentColor
                                    retainedOriginBounds = cardBoundsMap[session.cascadeId]
                                    showDetailPopup = true
                                },
                            )
                        }
                    }

                    // Module 3: 2x2 KPI Bento
                    if (visibleModules.contains(MonitorModule.KPI)) {
                        val bucket = overview?.windows?.get(state.usageRange)
                            ?: overview?.windows?.get("selected")
                            ?: overview?.windows?.get("7d")
                        if (bucket != null) {
                            item(key = "mod-kpi") {
                                KpiBentoGrid(bucket = bucket, range = state.usageRange)
                            }
                        }
                    }

                    // Module 4: Trend Chart & 42-Day Calendar Heatmap
                    if (visibleModules.contains(MonitorModule.CHART) && overview != null &&
                        (overview.daily14.isNotEmpty() || overview.heatmapDays.isNotEmpty())
                    ) {
                        item(key = "mod-chart") {
                            TrendAndHeatmapCard(
                                daily14 = overview.daily14,
                                heatmapDays = overview.heatmapDays,
                            )
                        }
                    }

                    // Module 5: Model & Workspace Ranking
                    if (visibleModules.contains(MonitorModule.RANK) && overview != null &&
                        (overview.models.isNotEmpty() || overview.workspaces.isNotEmpty())
                    ) {
                        item(key = "mod-rank") {
                            RankingCard(
                                models = overview.models,
                                workspaces = overview.workspaces,
                                onOpenWorkspaceProject = onOpenWorkspaceProject,
                            )
                        }
                    }
                }
            }
        }
    }

    // Liquid Water-Drop Separation Floating Session Detail Overlay
    if ((showDetailPopup || popupExpandProgress > 0.005f) && livePopupSession != null) {
        val localOrigin = (cardBoundsMap[livePopupSession.cascadeId] ?: retainedOriginBounds)
            ?.translate(-rootOrigin.x, -rootOrigin.y)
        LiquidSessionDetailOverlay(
            session = livePopupSession,
            accentColor = retainedPopupColor,
            expandProgress = popupExpandProgress,
            originBounds = localOrigin,
            onOpenConversation = { cid ->
                showDetailPopup = false
                if (cid.isNotBlank()) onOpenConversation(cid)
            },
            onDismiss = { showDetailPopup = false },
        )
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
    val c = AgyPocketThemeTokens.colors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = c.surface,
        border = BorderStroke(1.dp, c.border),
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
                    tint = c.accent,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = "未检测到电脑端 usage-monitor 插件",
                    color = c.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Text(
                text = reason.ifBlank {
                    "安装并启用 Antigravity 用量监控插件 (usage-monitor) 后，手机端即可自动零配额同步配额池、Token 费用、趋势热力图与上下文构成。"
                },
                color = c.textSecondary,
                fontSize = 13.sp,
                lineHeight = 19.sp,
            )
            HorizontalDivider(color = c.border, thickness = 0.6.dp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                MiniStatCol("已同步项目", "$projectsCount")
                MiniStatCol("已同步对话", "$conversationsCount")
                MiniStatCol("局域网桥接", if (wsConnected) "在线" else "离线")
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(c.btnPrimaryBg)
                    .clickable(onClick = onRetry)
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "重新检测电脑端监控数据",
                    color = c.btnPrimaryFg,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
private fun MiniStatCol(label: String, value: String) {
    val c = AgyPocketThemeTokens.colors
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = c.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Text(label, color = c.textMuted, fontSize = 11.5.sp)
    }
}

@Composable
private fun MultiRingHealthHeroCard(
    health: UsageHealthSummary,
    session: UsageSessionStats?,
    activeSessions: List<UsageSessionStats> = emptyList(),
    pools: List<UsageQuotaPool>,
    showQuotas: Boolean,
    isQuotaStale: Boolean,
) {
    val c = AgyPocketThemeTokens.colors
    val ctxPct = (health.contextUsedPct ?: session?.usedPct)?.coerceIn(0.0, 100.0)
    val weeklyHealthyColor = if (c.isDark) Color(0xFF60A5FA) else Color(0xFF3B82F6)
    var selectedPoolKey by rememberSaveable { mutableStateOf("") }
    val selectedPool = remember(pools, selectedPoolKey) {
        pools.find { it.poolKey == selectedPoolKey }
    }

    val ctxColor = when {
        ctxPct == null -> c.textMuted
        ctxPct >= 82.0 -> c.statusErr
        ctxPct >= 65.0 -> c.statusWarn
        else -> c.accent
    }
    val toneBg = when (health.tone) {
        "err" -> c.statusErr.copy(alpha = if (c.isDark) 0.16f else 0.10f)
        "warn" -> c.statusWarn.copy(alpha = if (c.isDark) 0.16f else 0.10f)
        else -> c.surfaceSubtle
    }
    val toneFg = when (health.tone) {
        "err" -> c.statusErr
        "warn" -> c.statusWarn
        else -> c.textSecondary
    }

    val ctxSub = remember(session) {
        if (session?.contextTokens != null && session.limitTokens != null && session.limitTokens > 0) {
            "${session.contextTokens / 1000}k/${session.limitTokens / 1000}k"
        } else {
            "会话窗口"
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = c.surface,
        shadowElevation = if (c.isDark) 0.dp else 2.5.dp,
        border = BorderStroke(1.dp, c.accentBorder),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Concentric Multi-Ring Gauges Row (Gemini 5h+Weekly, Claude&GPT 5h+Weekly, Context)
            if (showQuotas && pools.isNotEmpty()) {
                val totalCount = pools.size + 1
                if (totalCount <= 3) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.Top,
                    ) {
                        pools.forEach { pool ->
                            ConcentricQuotaRingGauge(
                                pool = pool,
                                weeklyHealthyColor = weeklyHealthyColor,
                                selected = selectedPoolKey == pool.poolKey,
                                onClick = {
                                    selectedPoolKey = if (selectedPoolKey == pool.poolKey) "" else pool.poolKey
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (activeSessions.size >= 2) {
                            MultiSessionContextRingGauge(
                                sessions = activeSessions,
                                trackColor = c.surfaceRaised,
                                modifier = Modifier.weight(1f),
                            )
                        } else {
                            HealthRingGauge(
                                fraction = ((ctxPct ?: 0.0) / 100.0).toFloat(),
                                valueText = ctxPct?.let { String.format("%.0f%%", it) } ?: "--",
                                label = "当前上下文",
                                subLabel = ctxSub,
                                color = ctxColor,
                                trackColor = c.surfaceRaised,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                } else {
                    // Responsive wrap when 3+ quota pools exist
                    val rows = pools.chunked(2)
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        rows.forEachIndexed { rowIdx, rowPools ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.Top,
                            ) {
                                rowPools.forEach { pool ->
                                    ConcentricQuotaRingGauge(
                                        pool = pool,
                                        weeklyHealthyColor = weeklyHealthyColor,
                                        selected = selectedPoolKey == pool.poolKey,
                                        onClick = {
                                            selectedPoolKey = if (selectedPoolKey == pool.poolKey) "" else pool.poolKey
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (rowIdx == rows.lastIndex && rowPools.size == 1) {
                                    if (activeSessions.size >= 2) {
                                        MultiSessionContextRingGauge(
                                            sessions = activeSessions,
                                            trackColor = c.surfaceRaised,
                                            modifier = Modifier.weight(1f),
                                        )
                                    } else {
                                        HealthRingGauge(
                                            fraction = ((ctxPct ?: 0.0) / 100.0).toFloat(),
                                            valueText = ctxPct?.let { String.format("%.0f%%", it) } ?: "--",
                                            label = "当前上下文",
                                            subLabel = ctxSub,
                                            color = ctxColor,
                                            trackColor = c.surfaceRaised,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        }
                        if (pools.size % 2 == 0) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                if (activeSessions.size >= 2) {
                                    MultiSessionContextRingGauge(
                                        sessions = activeSessions,
                                        trackColor = c.surfaceRaised,
                                    )
                                } else {
                                    HealthRingGauge(
                                        fraction = ((ctxPct ?: 0.0) / 100.0).toFloat(),
                                        valueText = ctxPct?.let { String.format("%.0f%%", it) } ?: "--",
                                        label = "当前上下文",
                                        subLabel = ctxSub,
                                        color = ctxColor,
                                        trackColor = c.surfaceRaised,
                                    )
                                }
                            }
                        }
                    }
                }

                // Compact Concentric Ring Legend
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RingLegendChip(color = c.statusOk, label = "外环 5h额度")
                    Spacer(modifier = Modifier.size(12.dp))
                    RingLegendChip(color = weeklyHealthyColor, label = "内环 周额度")
                    if (isQuotaStale) {
                        Spacer(modifier = Modifier.size(10.dp))
                        Text("· 缓存快照", color = c.statusWarn, fontSize = 11.sp)
                    }
                }

                // Optional Tap-to-Inspect Pool Detail Strip (resets & cycle cost)
                AnimatedVisibility(visible = selectedPool != null) {
                    selectedPool?.let { sp ->
                        val reset5h = formatCountdown(sp.reset5hMs)
                        val resetWk = formatCountdown(sp.resetWeeklyMs)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(c.surfaceSubtle)
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = sp.poolName,
                                    color = c.textPrimary,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "点击圆环收起",
                                    color = c.textMuted,
                                    fontSize = 11.sp,
                                )
                            }
                            sp.remaining5hPct?.let { pct ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "5h 池剩余 $pct%${if (reset5h.isNotBlank()) " · 重置 $reset5h" else ""}",
                                        color = c.textSecondary,
                                        fontSize = 11.5.sp,
                                    )
                                    if (sp.cycle5hCostUsd > 0) {
                                        Text(
                                            text = formatUsd(sp.cycle5hCostUsd),
                                            style = MonoSmallStyle,
                                            color = c.textPrimary,
                                        )
                                    }
                                }
                            }
                            sp.remainingWeeklyPct?.let { pct ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "每周剩余 $pct%${if (resetWk.isNotBlank()) " · 重置 $resetWk" else ""}",
                                        color = c.textSecondary,
                                        fontSize = 11.5.sp,
                                    )
                                    if (sp.cycleWeeklyCostUsd > 0) {
                                        Text(
                                            text = formatUsd(sp.cycleWeeklyCostUsd),
                                            style = MonoSmallStyle,
                                            color = c.textPrimary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Fallback when quota module hidden or no pools loaded yet
                val poolPct = health.tightestPoolPct?.coerceIn(0, 100)
                val poolColor = when {
                    poolPct == null -> c.textMuted
                    poolPct <= 15 -> c.statusErr
                    poolPct <= 35 -> c.statusWarn
                    else -> c.statusOk
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.Top,
                ) {
                    if (showQuotas) {
                        HealthRingGauge(
                            fraction = (poolPct ?: 0) / 100f,
                            valueText = poolPct?.let { "$it%" } ?: "--",
                            label = "${health.tightestPoolName.take(10)}余量",
                            subLabel = "配额池",
                            color = poolColor,
                            trackColor = c.surfaceRaised,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (activeSessions.size >= 2) {
                        MultiSessionContextRingGauge(
                            sessions = activeSessions,
                            trackColor = c.surfaceRaised,
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        HealthRingGauge(
                            fraction = ((ctxPct ?: 0.0) / 100.0).toFloat(),
                            valueText = ctxPct?.let { String.format("%.0f%%", it) } ?: "--",
                            label = "当前上下文",
                            subLabel = ctxSub,
                            color = ctxColor,
                            trackColor = c.surfaceRaised,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            if (health.latestTps != null || health.latestTtftSec != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (health.latestTps != null) {
                        MetricPillBadge(
                            label = "输出速率",
                            value = String.format("%.1f tok/s", health.latestTps),
                        )
                    }
                    if (health.latestTps != null && health.latestTtftSec != null) {
                        Spacer(modifier = Modifier.size(8.dp))
                    }
                    if (health.latestTtftSec != null) {
                        MetricPillBadge(
                            label = "首字延迟",
                            value = String.format("%.2fs", health.latestTtftSec),
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(toneBg)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = health.statusText,
                    color = toneFg,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun RingLegendChip(color: Color, label: String) {
    val c = AgyPocketThemeTokens.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            color = c.textMuted,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun ConcentricQuotaRingGauge(
    pool: UsageQuotaPool,
    weeklyHealthyColor: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = AgyPocketThemeTokens.colors
    val pct5h = pool.remaining5hPct?.coerceIn(0, 100)
    val pctWk = pool.remainingWeeklyPct?.coerceIn(0, 100)

    val outerColor = when {
        pct5h == null -> c.textMuted
        pct5h <= 15 -> c.statusErr
        pct5h <= 35 -> c.statusWarn
        else -> c.statusOk
    }
    val innerColor = when {
        pctWk == null -> c.textMuted
        pctWk <= 15 -> c.statusErr
        pctWk <= 35 -> c.statusWarn
        else -> weeklyHealthyColor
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

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) c.accentSoft else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier.size(90.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val outerStroke = 7.dp.toPx()
                val ringGap = 3.5.dp.toPx()
                val innerStroke = 6.dp.toPx()

                // Outer ring (5h quota)
                val outerPad = outerStroke / 2f
                val outerSize = Size(size.width - outerStroke, size.height - outerStroke)
                drawArc(
                    color = c.surfaceRaised,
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
                    color = c.surfaceRaised,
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

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                Text(
                    text = pct5h?.let { "$it%" } ?: "--",
                    color = c.textPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 15.sp,
                )
                Text(
                    text = pctWk?.let { "周$it%" } ?: "--",
                    color = innerColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 12.sp,
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = shortTitle,
                color = c.textPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = resetHint,
                color = c.textMuted,
                fontSize = 10.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun HealthRingGauge(
    fraction: Float,
    valueText: String,
    label: String,
    subLabel: String = "",
    color: Color,
    trackColor: Color,
    modifier: Modifier = Modifier,
) {
    val c = AgyPocketThemeTokens.colors
    Column(
        modifier = modifier.padding(vertical = 4.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier.size(90.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 7.5.dp.toPx()
                val pad = strokeWidth / 2f
                val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                drawArc(
                    color = trackColor,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(pad, pad),
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )
                if (fraction > 0f) {
                    drawArc(
                        color = color,
                        startAngle = -90f,
                        sweepAngle = 360f * fraction.coerceIn(0f, 1f),
                        useCenter = false,
                        topLeft = Offset(pad, pad),
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                    )
                }
            }
            Text(
                text = valueText,
                color = c.textPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = label,
                color = c.textPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subLabel.isNotBlank()) {
                Text(
                    text = subLabel,
                    color = c.textMuted,
                    fontSize = 10.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun MetricPillBadge(label: String, value: String) {
    val c = AgyPocketThemeTokens.colors
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(c.surfaceRaised)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = c.textMuted, fontSize = 11.5.sp)
        Text(value, style = MonoSmallStyle, color = c.textPrimary, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun RangePillBar(
    selectedRange: String,
    onSelect: (String) -> Unit,
) {
    val c = AgyPocketThemeTokens.colors
    val ranges = listOf("today" to "今天", "7d" to "7天", "30d" to "30天", "all" to "全部")
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ranges.forEach { (key, label) ->
            val selected = selectedRange == key
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (selected) c.btnPrimaryBg else c.surfaceRaised)
                    .clickable { onSelect(key) }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    color = if (selected) c.btnPrimaryFg else c.textSecondary,
                    fontSize = 12.5.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
private fun MultiSessionContextRingGauge(
    sessions: List<UsageSessionStats>,
    trackColor: Color,
    modifier: Modifier = Modifier,
) {
    val c = AgyPocketThemeTokens.colors
    val displayRings = remember(sessions) { sessions.take(3) }
    val primaryPct = remember(displayRings) {
        displayRings.mapNotNull { it.usedPct }.maxOrNull() ?: displayRings.firstOrNull()?.usedPct
    }
    val subSummary = remember(displayRings) {
        displayRings.map { s -> s.usedPct?.let { "${it.roundToInt()}%" } ?: "--" }.joinToString(" · ")
    }

    Column(
        modifier = modifier.padding(vertical = 4.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier.size(90.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val ringCount = displayRings.size.coerceIn(2, 3)
                val strokes = if (ringCount == 2) listOf(7.dp.toPx(), 6.dp.toPx()) else listOf(5.5.dp.toPx(), 4.8.dp.toPx(), 4.2.dp.toPx())
                val gap = if (ringCount == 2) 3.5.dp.toPx() else 2.6.dp.toPx()
                var inset = 0f

                displayRings.forEachIndexed { idx, sess ->
                    val sw = strokes[idx]
                    val centerInset = inset + sw / 2f
                    val diameter = (size.width - centerInset * 2f).coerceAtLeast(10f)
                    val arcSize = Size(diameter, diameter)
                    val topLeft = Offset(centerInset, centerInset)
                    val ringCol = SessionRingColors[idx % SessionRingColors.size]
                    val frac = ((sess.usedPct ?: 0.0) / 100.0).toFloat().coerceIn(0f, 1f)

                    drawArc(
                        color = trackColor,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = sw, cap = StrokeCap.Round),
                    )
                    if (frac > 0f) {
                        drawArc(
                            color = ringCol,
                            startAngle = -90f,
                            sweepAngle = (360f * frac).coerceAtLeast(8f),
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = sw, cap = StrokeCap.Round),
                        )
                    }
                    inset += sw + gap
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                Text(
                    text = primaryPct?.let { "${it.roundToInt()}%" } ?: "--",
                    color = c.textPrimary,
                    fontSize = if (displayRings.size >= 3) 12.sp else 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 14.sp,
                )
                Text(
                    text = "${sessions.size}会话",
                    color = c.accent,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 11.sp,
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "当前上下文",
                color = c.textPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subSummary,
                color = c.textMuted,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ActiveSessionsMultiCardList(
    sessions: List<UsageSessionStats>,
    onCardBoundsChanged: (String, Rect) -> Unit,
    onOpenSessionPopup: (UsageSessionStats, Color) -> Unit,
) {
    val c = AgyPocketThemeTokens.colors
    val isMulti = sessions.size >= 2

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (isMulti) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "活跃会话与上下文构成",
                    color = c.textPrimary,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(c.accentSoft)
                        .padding(horizontal = 9.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = "${sessions.size} 个并行 · 点击浮窗展开",
                        color = c.accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }

        sessions.forEachIndexed { idx, session ->
            val ringCol = SessionRingColors[idx % SessionRingColors.size]
            val composition = session.contextComposition
            val totalPctFill = ((session.usedPct ?: 0.0) / 100.0).toFloat().coerceIn(0.04f, 1f)
            val pctColor = when {
                session.usedPct == null -> c.accent
                session.usedPct >= 82.0 -> c.statusErr
                session.usedPct >= 65.0 -> c.statusWarn
                else -> if (isMulti) ringCol else c.accent
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { coords ->
                        val r = coords.boundsInRoot()
                        if (r.width > 0f && r.height > 0f) {
                            onCardBoundsChanged(session.cascadeId, r)
                        }
                    }
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { onOpenSessionPopup(session, ringCol) },
                shape = RoundedCornerShape(18.dp),
                color = c.surface,
                shadowElevation = if (c.isDark) 0.dp else 1.5.dp,
                border = if (isMulti || c.isDark) {
                    BorderStroke(1.dp, if (session.isRunning) ringCol.copy(alpha = if (c.isDark) 0.36f else 0.28f) else c.border)
                } else {
                    null
                },
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            if (isMulti) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(ringCol),
                                )
                                Text(
                                    text = session.projectName.ifBlank { session.workspaceName.ifBlank { "活跃会话 ${idx + 1}" } },
                                    color = c.textPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (session.isRunning) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(c.statusOk.copy(alpha = if (c.isDark) 0.18f else 0.12f))
                                            .padding(horizontal = 6.dp, vertical = 1.5.dp),
                                    ) {
                                        Text(
                                            text = "运行中",
                                            color = c.statusOk,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            } else {
                                Text(
                                    text = "活跃会话与上下文构成",
                                    color = c.textPrimary,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                        Text(
                            text = session.model,
                            style = MonoSmallStyle,
                            color = if (isMulti) ringCol else c.accent,
                            maxLines = 1,
                        )
                    }

                    Text(
                        text = session.title.ifBlank { "最近会话 (${session.cascadeId.take(8)})" },
                        color = if (isMulti) c.textPrimary else c.textSecondary,
                        fontSize = if (isMulti) 13.5.sp else 13.sp,
                        fontWeight = if (isMulti) FontWeight.Medium else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val ctxText = if (session.contextTokens != null && session.limitTokens != null) {
                                "${formatCompactTokens(session.contextTokens)} / ${formatCompactTokens(session.limitTokens)}"
                            } else if (session.totalTokens > 0L) {
                                "累计 ${formatCompactTokens(session.totalTokens)}"
                            } else {
                                "等待首步统计"
                            }
                            Text(ctxText, color = c.textMuted, fontSize = 12.sp)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = session.usedPct?.let { String.format("%.1f%%", it) } ?: "明细",
                                    style = MonoSmallStyle,
                                    color = pctColor,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Icon(
                                    imageVector = Icons.Outlined.ExpandMore,
                                    contentDescription = "展开详情浮窗",
                                    tint = c.textMuted,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }

                        // Multi-segment progress bar
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(c.surfaceRaised),
                        ) {
                            if (composition.isNotEmpty() && session.usedPct != null) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth(totalPctFill)
                                        .fillMaxHeight(),
                                ) {
                                    composition.forEachIndexed { segIdx, seg ->
                                        val w = (seg.pct / 100.0).toFloat().coerceAtLeast(0.02f)
                                        Box(
                                            modifier = Modifier
                                                .weight(w)
                                                .fillMaxHeight()
                                                .background(SegmentColors[segIdx % SegmentColors.size]),
                                        )
                                    }
                                }
                            } else if (session.usedPct != null) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(totalPctFill)
                                        .fillMaxHeight()
                                        .background(ringCol),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Liquid water-drop separation floating detail popup for any active session card.
 * Dynamically opens below or above the clicked card based on its viewport position,
 * stretching a concave liquid meniscus bridge that pinches and snaps cleanly.
 */
@Composable
private fun LiquidSessionDetailOverlay(
    session: UsageSessionStats,
    accentColor: Color,
    expandProgress: Float,
    originBounds: Rect?,
    onOpenConversation: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = AgyPocketThemeTokens.colors
    val isDark = c.isDark
    val density = LocalDensity.current
    val statusBarTopPx = WindowInsets.statusBars.getTop(density).toFloat()
    val navBarBotPx = WindowInsets.navigationBars.getBottom(density).toFloat()
    val pClamped = expandProgress.coerceIn(0f, 1f)

    val sheetBg = if (isDark) Color(0xFF0E1117) else Color(0xFFFFFFFF)
    val cardBg = if (isDark) Color(0xFF171C26) else Color(0xFFF4F6F9)
    val sheetBorderCol = if (isDark) Color(0x2BFFFFFF) else Color(0x24111317)
    val scrimMaxAlpha = if (isDark) 0.46f else 0.24f

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val screenW = constraints.maxWidth.toFloat()
        val screenH = constraints.maxHeight.toFloat()

        val sideInsetPx = with(density) { 14.dp.toPx() }
        val panelW = (screenW - sideInsetPx * 2f).coerceAtLeast(240f)
        val panelH = (screenH * 0.58f)
            .coerceAtMost(with(density) { 530.dp.toPx() })
            .coerceAtLeast(with(density) { 310.dp.toPx() })

        val minTopPx = statusBarTopPx + with(density) { 54.dp.toPx() }
        val maxBottomPx = screenH - navBarBotPx - with(density) { 86.dp.toPx() }
        val safeMaxTop = (maxBottomPx - panelH).coerceAtLeast(minTopPx)

        val defaultOrigin = Rect(
            left = sideInsetPx,
            top = screenH * 0.40f,
            right = screenW - sideInsetPx,
            bottom = screenH * 0.40f + with(density) { 112.dp.toPx() },
        )
        val origin = originBounds ?: defaultOrigin
        val originCenterY = (origin.top + origin.bottom) / 2f
        val spaceBelow = maxBottomPx - origin.bottom
        val spaceAbove = origin.top - minTopPx
        val openBelow = when {
            spaceBelow >= panelH * 0.62f -> true
            spaceAbove >= panelH * 0.62f -> false
            else -> originCenterY < screenH * 0.48f
        }
        val gapPx = with(density) { 16.dp.toPx() }
        val panelLeft = sideInsetPx
        val panelRight = panelLeft + panelW
        val panelTop = if (openBelow) {
            (origin.bottom + gapPx).coerceIn(minTopPx, safeMaxTop)
        } else {
            (origin.top - gapPx - panelH).coerceIn(minTopPx, safeMaxTop)
        }
        val panelBottom = panelTop + panelH
        val anchorX = ((origin.left + origin.right) / 2f).coerceIn(panelLeft + 60f, panelRight - 60f)

        // 1. Translucent Scrim
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = scrimMaxAlpha * pClamped))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
        )

        // 2. GPU Liquid Droplet Morph + Vertical Concave Meniscus Neck Bridge Canvas
        Canvas(modifier = Modifier.fillMaxSize()) {
            val t = expandProgress.coerceAtLeast(0f)
            val curL = origin.left + (panelLeft - origin.left) * t
            val curR = origin.right + (panelRight - origin.right) * t
            val curT = origin.top + (panelTop - origin.top) * t
            val curB = origin.bottom + (panelBottom - origin.bottom) * t
            val curW = (curR - curL).coerceAtLeast(12f)
            val curH = (curB - curT).coerceAtLeast(12f)

            val cornerR = with(density) { (18f + 8f * pClamped).dp.toPx() }
                .coerceAtMost(curW * 0.45f)
                .coerceAtMost(curH * 0.45f)

            // Liquid water-drop separation neck between clicked card edge and detaching floating card
            val detachT = ((pClamped - 0.04f) / 0.60f).coerceIn(0f, 1f)
            if (detachT < 0.99f) {
                val inv = 1f - detachT
                val baseHalfW = (origin.width * 0.30f * inv.pow(1.05f)).coerceAtLeast(0f)
                val waistHalfW = baseHalfW * inv.pow(1.85f)
                val attachHalfW = (curW * 0.24f * inv.pow(1.25f)).coerceAtLeast(0f)
                val overlap = with(density) { 14.dp.toPx() }.coerceAtMost(curH * 0.35f)

                val neckPath = Path().apply {
                    if (openBelow) {
                        val cardEdgeY = origin.bottom.coerceAtMost(curT + overlap)
                        val dropInY = (curT + overlap).coerceAtMost(curB)
                        val midY = (cardEdgeY + dropInY) / 2f
                        moveTo(anchorX - baseHalfW, cardEdgeY)
                        cubicTo(
                            anchorX - waistHalfW,
                            midY,
                            anchorX - waistHalfW,
                            midY,
                            anchorX - attachHalfW,
                            dropInY,
                        )
                        lineTo(anchorX + attachHalfW, dropInY)
                        cubicTo(
                            anchorX + waistHalfW,
                            midY,
                            anchorX + waistHalfW,
                            midY,
                            anchorX + baseHalfW,
                            cardEdgeY,
                        )
                        close()
                    } else {
                        val cardEdgeY = origin.top.coerceAtLeast(curB - overlap)
                        val dropInY = (curB - overlap).coerceAtLeast(curT)
                        val midY = (cardEdgeY + dropInY) / 2f
                        moveTo(anchorX - baseHalfW, cardEdgeY)
                        cubicTo(
                            anchorX - waistHalfW,
                            midY,
                            anchorX - waistHalfW,
                            midY,
                            anchorX - attachHalfW,
                            dropInY,
                        )
                        lineTo(anchorX + attachHalfW, dropInY)
                        cubicTo(
                            anchorX + waistHalfW,
                            midY,
                            anchorX + waistHalfW,
                            midY,
                            anchorX + baseHalfW,
                            cardEdgeY,
                        )
                        close()
                    }
                }
                drawPath(path = neckPath, color = sheetBg)
            }

            // Main morphing floating detail card body
            drawRoundRect(
                color = sheetBg,
                topLeft = Offset(curL, curT),
                size = Size(curW, curH),
                cornerRadius = CornerRadius(cornerR, cornerR),
            )

            // Theme-adaptive hairline contour
            drawRoundRect(
                color = sheetBorderCol.copy(alpha = sheetBorderCol.alpha * (0.55f + 0.45f * pClamped)),
                topLeft = Offset(curL, curT),
                size = Size(curW, curH),
                cornerRadius = CornerRadius(cornerR, cornerR),
                style = Stroke(width = 1.dp.toPx()),
            )
        }

        // 3. Detached Floating Detail Card Content
        val panelWdp = with(density) { panelW.toDp() }
        val panelHdp = with(density) { panelH.toDp() }
        val contentAlpha = ((pClamped - 0.24f) / 0.46f).coerceIn(0f, 1f)
        val contentScaleX = (0.72f + 0.28f * expandProgress).coerceAtLeast(0.45f)
        val contentScaleY = (0.28f + 0.72f * expandProgress).coerceAtLeast(0.20f)
        val slideOffsetY = (if (openBelow) -1f else 1f) * (1f - pClamped) * gapPx

        val composition = session.contextComposition
        val totalPctFill = ((session.usedPct ?: 100.0) / 100.0).toFloat().coerceIn(0.04f, 1f)

        Box(
            modifier = Modifier
                .offset { IntOffset(panelLeft.roundToInt(), panelTop.roundToInt()) }
                .width(panelWdp)
                .height(panelHdp)
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0.5f, if (openBelow) 0f else 1f)
                    scaleX = contentScaleX
                    scaleY = contentScaleY
                    translationY = slideOffsetY
                    alpha = contentAlpha
                    clip = true
                    shape = RoundedCornerShape(26.dp)
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Header: Session Ring Dot + Title + Direct Jump + Close
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(accentColor),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = session.title.ifBlank { "活跃会话 (${session.cascadeId.take(8)})" },
                            color = c.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            val projLabel = session.projectName.ifBlank { session.workspaceName }
                            if (projLabel.isNotBlank()) {
                                Text(
                                    text = projLabel,
                                    color = c.textMuted,
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text("·", color = c.textMuted, fontSize = 11.5.sp)
                            }
                            Text(
                                text = session.model,
                                style = MonoSmallStyle,
                                color = accentColor,
                            )
                        }
                    }

                    if (session.cascadeId.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(c.accentSoft)
                                .clickable { onOpenConversation(session.cascadeId) }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            Text(
                                text = "直达",
                                color = c.accent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(cardBg)
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "关闭浮窗",
                            tint = c.textSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }

                // Context window summary bar
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val ctxText = if (session.contextTokens != null && session.limitTokens != null) {
                            "${formatCompactTokens(session.contextTokens)} / ${formatCompactTokens(session.limitTokens)}"
                        } else {
                            "累计 ${formatCompactTokens(session.totalTokens)}"
                        }
                        Text(ctxText, color = c.textMuted, fontSize = 12.sp)
                        Text(
                            text = session.usedPct?.let { String.format("%.1f%%", it) } ?: "--",
                            style = MonoSmallStyle,
                            color = accentColor,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(c.surfaceRaised),
                    ) {
                        if (composition.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth(totalPctFill)
                                    .fillMaxHeight(),
                            ) {
                                composition.forEachIndexed { segIdx, seg ->
                                    val w = (seg.pct / 100.0).toFloat().coerceAtLeast(0.02f)
                                    Box(
                                        modifier = Modifier
                                            .weight(w)
                                            .fillMaxHeight()
                                            .background(SegmentColors[segIdx % SegmentColors.size]),
                                    )
                                }
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(totalPctFill)
                                    .fillMaxHeight()
                                    .background(accentColor),
                            )
                        }
                    }
                }

                HorizontalDivider(color = c.border, thickness = 0.6.dp)

                // Scrollable Token Composition Bars + Recent Steps (Image 2 style)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (composition.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("本会话 Token 构成", color = c.textMuted, fontSize = 12.sp)
                            composition.forEachIndexed { segIdx, seg ->
                                val segColor = SegmentColors[segIdx % SegmentColors.size]
                                val frac = (seg.pct / 100.0).toFloat().coerceIn(0.015f, 1f)
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(cardBg)
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(segColor),
                                            )
                                            Text(
                                                text = seg.label,
                                                color = c.textPrimary,
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Medium,
                                            )
                                        }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                text = formatCompactTokens(seg.tokens),
                                                style = MonoSmallStyle,
                                                color = c.textMuted,
                                            )
                                            Text(
                                                text = String.format("%.1f%%", seg.pct),
                                                style = MonoSmallStyle,
                                                color = segColor,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(7.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(c.surfaceRaised),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(frac)
                                                .fillMaxHeight()
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(segColor),
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(cardBg)
                                .padding(14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "当前会话正在初始化或尚无 Token 构成明细",
                                color = c.textMuted,
                                fontSize = 12.5.sp,
                            )
                        }
                    }

                    if (session.recentSteps.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("最近调用步骤", color = c.textMuted, fontSize = 12.sp)
                            session.recentSteps.takeLast(8).reversed().forEach { step ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(cardBg)
                                        .padding(horizontal = 11.dp, vertical = 7.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "#${step.index}${if (step.isCompaction) " 压缩" else ""}",
                                        style = MonoSmallStyle,
                                        color = c.textPrimary,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Text(
                                        text = buildString {
                                            step.tps?.let { append(String.format("%.1f t/s", it)) }
                                            step.ttftSec?.let {
                                                if (isNotEmpty()) append(" · ")
                                                append(String.format("%.1fs", it))
                                            }
                                        }.ifBlank { "--" },
                                        style = MonoSmallStyle,
                                        color = c.textSecondary,
                                    )
                                    Text(
                                        text = step.cacheHitPct?.let { String.format("缓存 %.0f%%", it) } ?: "--",
                                        style = MonoSmallStyle,
                                        color = c.accent,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiBentoGrid(bucket: UsageWindowBucket, range: String) {
    val c = AgyPocketThemeTokens.colors
    val rangeTitle = when (range) {
        "today" -> "今日"
        "7d" -> "近 7 天"
        "30d" -> "近 30 天"
        else -> "累计"
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            KpiTile(
                label = "${rangeTitle}总 Token",
                value = formatCompactTokens(bucket.totalTokens),
                subtitle = "${bucket.calls} 次调用 · ${bucket.sessions} 会话",
                valueColor = c.textPrimary,
                modifier = Modifier.weight(1f),
            )
            KpiTile(
                label = "${rangeTitle}估算费用",
                value = formatUsd(bucket.costUsd),
                subtitle = "输入 ${formatCompactTokens(bucket.inputTokens)}",
                valueColor = c.textPrimary,
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            KpiTile(
                label = "缓存命中率",
                value = bucket.cacheHitPct?.let { String.format("%.1f%%", it) } ?: "--",
                subtitle = "读取 ${formatCompactTokens(bucket.cacheReadTokens)}",
                valueColor = c.accent,
                modifier = Modifier.weight(1f),
            )
            KpiTile(
                label = "缓存节省金额",
                value = formatUsd(bucket.savedCostUsd),
                subtitle = "相对无缓存费用",
                valueColor = c.statusOk,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun KpiTile(
    label: String,
    value: String,
    subtitle: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    val c = AgyPocketThemeTokens.colors
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = c.surface,
        shadowElevation = if (c.isDark) 0.dp else 1.5.dp,
        border = if (c.isDark) BorderStroke(1.dp, c.border) else null,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(label, color = c.textMuted, fontSize = 12.sp)
            Text(
                text = value,
                color = valueColor,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            Text(
                text = subtitle,
                color = c.textSecondary,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TrendAndHeatmapCard(
    daily14: List<UsageDailyPoint>,
    heatmapDays: List<UsageDailyPoint>,
) {
    val c = AgyPocketThemeTokens.colors
    var mode by rememberSaveable { mutableStateOf("trend") }
    var selectedDate by rememberSaveable { mutableStateOf("") }

    val activeList = if (mode == "heatmap" && heatmapDays.isNotEmpty()) heatmapDays else daily14
    val selectedPoint = remember(activeList, selectedDate) {
        activeList.find { it.date == selectedDate } ?: activeList.lastOrNull { it.totalTokens > 0 } ?: activeList.lastOrNull()
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = c.surface,
        shadowElevation = if (c.isDark) 0.dp else 1.5.dp,
        border = if (c.isDark) BorderStroke(1.dp, c.border) else null,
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
                    color = c.textPrimary,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                SegmentedTwoTabs(
                    leftLabel = "趋势图",
                    rightLabel = "热力图",
                    isLeftSelected = mode == "trend",
                    onSelectLeft = { mode = "trend" },
                    onSelectRight = { mode = "heatmap" },
                )
            }

            if (selectedPoint != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(c.surfaceSubtle)
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = selectedPoint.date,
                        style = MonoSmallStyle,
                        color = c.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "${formatCompactTokens(selectedPoint.totalTokens)} · ${formatUsd(selectedPoint.costUsd)} · ${selectedPoint.calls}次",
                        style = MonoSmallStyle,
                        color = c.textSecondary,
                    )
                }
            }

            if (mode == "trend") {
                val maxTok = max(1L, daily14.maxOfOrNull { it.totalTokens } ?: 1L)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    daily14.forEach { pt ->
                        val frac = (pt.totalTokens.toDouble() / maxTok.toDouble()).toFloat().coerceIn(0.06f, 1f)
                        val isSel = pt.date == selectedPoint?.date
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clickable { selectedDate = pt.date },
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight(if (pt.totalTokens > 0) frac else 0.06f)
                                    .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                                    .background(
                                        when {
                                            isSel -> c.accent
                                            pt.totalTokens > 0 -> c.accent.copy(alpha = 0.35f)
                                            else -> c.surfaceRaised
                                        },
                                    ),
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(daily14.firstOrNull()?.date?.takeLast(5).orEmpty(), color = c.textMuted, fontSize = 11.sp)
                    Text("点击柱条查看单日明细", color = c.textMuted, fontSize = 11.sp)
                    Text(daily14.lastOrNull()?.date?.takeLast(5).orEmpty(), color = c.textMuted, fontSize = 11.sp)
                }
            } else {
                // 6 rows x 7 cols = 42 days heatmap
                val rows = heatmapDays.chunked(7)
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    rows.forEach { week ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            week.forEach { day ->
                                val alpha = when (day.level) {
                                    4 -> 0.95f
                                    3 -> 0.68f
                                    2 -> 0.42f
                                    1 -> 0.22f
                                    else -> 0.08f
                                }
                                val isSel = day.date == selectedPoint?.date
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (day.level > 0) c.accent.copy(alpha = alpha) else c.surfaceRaised)
                                        .then(
                                            if (isSel) {
                                                Modifier.padding(1.dp)
                                            } else {
                                                Modifier
                                            },
                                        )
                                        .clickable { selectedDate = day.date },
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
                    Text("近 6 周每日消耗热度", color = c.textMuted, fontSize = 11.sp)
                    Text("点击色块查明细", color = c.textMuted, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun RankingCard(
    models: List<UsageModelRank>,
    workspaces: List<UsageWorkspaceRank>,
    onOpenWorkspaceProject: (String, String) -> Unit,
) {
    val c = AgyPocketThemeTokens.colors
    var mode by rememberSaveable { mutableStateOf("models") }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = c.surface,
        shadowElevation = if (c.isDark) 0.dp else 1.5.dp,
        border = if (c.isDark) BorderStroke(1.dp, c.border) else null,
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
                    color = c.textPrimary,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                SegmentedTwoTabs(
                    leftLabel = "按模型",
                    rightLabel = "按项目",
                    isLeftSelected = mode == "models",
                    onSelectLeft = { mode = "models" },
                    onSelectRight = { mode = "projects" },
                )
            }

            if (mode == "models") {
                val maxTok = max(1L, models.maxOfOrNull { it.totalTokens } ?: 1L)
                models.take(6).forEachIndexed { idx, m ->
                    val frac = (m.totalTokens.toDouble() / maxTok.toDouble()).toFloat().coerceIn(0.04f, 1f)
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = m.label,
                                color = c.textPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "${formatCompactTokens(m.totalTokens)} · ${formatUsd(m.costUsd)}",
                                style = MonoSmallStyle,
                                color = c.textSecondary,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(c.surfaceRaised),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(frac)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(SegmentColors[idx % SegmentColors.size]),
                            )
                        }
                    }
                }
            } else {
                val maxTok = max(1L, workspaces.maxOfOrNull { it.totalTokens } ?: 1L)
                workspaces.take(6).forEachIndexed { idx, ws ->
                    val frac = (ws.totalTokens.toDouble() / maxTok.toDouble()).toFloat().coerceIn(0.04f, 1f)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onOpenWorkspaceProject(ws.workspaceName, ws.workspacePath) }
                            .padding(vertical = 3.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = ws.workspaceName,
                                    color = c.textPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Icon(
                                    imageVector = Icons.Outlined.ChevronRight,
                                    contentDescription = null,
                                    tint = c.textMuted,
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                            Text(
                                text = "${formatCompactTokens(ws.totalTokens)} · ${formatUsd(ws.costUsd)}",
                                style = MonoSmallStyle,
                                color = c.textSecondary,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(c.surfaceRaised),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(frac)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(SegmentColors[idx % SegmentColors.size]),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SegmentedTwoTabs(
    leftLabel: String,
    rightLabel: String,
    isLeftSelected: Boolean,
    onSelectLeft: () -> Unit,
    onSelectRight: () -> Unit,
) {
    val c = AgyPocketThemeTokens.colors
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(c.surfaceRaised)
            .padding(2.dp),
    ) {
        listOf(true to leftLabel, false to rightLabel).forEach { (isLeft, label) ->
            val selected = isLeft == isLeftSelected
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (selected) c.surface else Color.Transparent)
                    .clickable { if (isLeft) onSelectLeft() else onSelectRight() }
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = label,
                    color = if (selected) c.textPrimary else c.textMuted,
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                )
            }
        }
    }
}

private fun formatCompactTokens(tokens: Long): String {
    if (tokens < 1_000L) return "$tokens"
    if (tokens < 1_000_000L) return String.format("%.1fk", tokens / 1_000.0)
    if (tokens < 1_000_000_000L) return String.format("%.2fM", tokens / 1_000_000.0)
    return String.format("%.2fB", tokens / 1_000_000_000.0)
}

private fun formatUsd(cost: Double): String {
    if (cost <= 0.0) return "$0.00"
    return if (cost < 0.01) String.format("$%.4f", cost) else String.format("$%.2f", cost)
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
