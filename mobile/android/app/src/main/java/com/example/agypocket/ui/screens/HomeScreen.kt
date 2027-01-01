package com.example.agypocket.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.agypocket.data.model.ConversationItem
import com.example.agypocket.data.model.ProjectItem
import com.example.agypocket.ui.components.LocalWorkBuddyShell
import com.example.agypocket.ui.components.WorkBuddyDoublePillButton
import com.example.agypocket.ui.components.WorkBuddyEmeraldDot
import com.example.agypocket.ui.components.WorkBuddyProjectAvatar
import com.example.agypocket.ui.components.WorkBuddySegmentItem
import com.example.agypocket.ui.components.WorkBuddySegmentedControl
import com.example.agypocket.ui.components.WorkBuddyTopFadeHeader
import com.example.agypocket.ui.components.formatRelativeTime
import com.example.agypocket.ui.components.formatShortPath
import com.example.agypocket.ui.state.AgyPocketUiState
import com.example.agypocket.ui.theme.LocalWorkBuddyPalette
import com.example.agypocket.ui.theme.MonoSmallStyle
import com.example.agypocket.ui.theme.TabularNumStyle
import com.example.agypocket.ui.theme.WorkBuddyMotion
import com.example.agypocket.ui.theme.WorkBuddyRadii
import java.util.Locale
import kotlin.math.abs
import kotlin.math.min

/**
 * Deterministic monochrome outline icon for a project workspace (de-rainbowed WorkBuddy style).
 */
internal fun workBuddyProjectIconFor(project: ProjectItem?): ImageVector {
    if (project == null) return Icons.Outlined.Folder
    val raw = "${project.name} ${project.workspacePaths.joinToString(" ")}".lowercase(Locale.US)
    return when {
        raw.contains("plugin") || raw.contains("extension") || raw.contains("mcp") || raw.contains("bridge") ->
            Icons.Outlined.Extension
        raw.contains("android") ||
            raw.contains("flutter") ||
            raw.contains("ios") ||
            raw.contains("mobile") ||
            raw.contains("pocket") ||
            raw.contains("app") ->
            Icons.Outlined.Smartphone
        raw.contains("dotfile") || raw.contains("shell") || raw.contains("cli") || raw.contains("script") ->
            Icons.Outlined.Terminal
        raw.contains("web") || raw.contains("site") || raw.contains("front") || raw.contains("html") ->
            Icons.Outlined.Language
        raw.contains("server") || raw.contains("api") || raw.contains("backend") || raw.contains("service") ->
            Icons.Outlined.Dns
        else -> Icons.Outlined.Folder
    }
}

private enum class WorkspaceFilter {
    ALL,
    RUNNING,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: AgyPocketUiState,
    onRefresh: () -> Unit,
    onOpenLiveConversation: (String) -> Unit,
    onOpenProject: (String) -> Unit,
    onSearchQueryChange: (String) -> Unit,
) {
    val p = LocalWorkBuddyPalette.current
    val shell = LocalWorkBuddyShell.current
    val density = LocalDensity.current

    var heroCollapsed by rememberSaveable { mutableStateOf(false) }
    var filter by rememberSaveable { mutableStateOf(WorkspaceFilter.ALL) }

    val statusBarTop = with(density) { WindowInsets.statusBars.getTop(density).toDp() }
    val navBarBottom = with(density) { WindowInsets.navigationBars.getBottom(density).toDp() }
    val bottomClearance = maxOf(shell.navBarClearance, navBarBottom) + 24.dp

    val runningConvs = remember(state.conversations, state.activeDesktopConvId) {
        state.conversations
            .filter { it.runState == "RUN_STATE_RUNNING" }
            .sortedWith(
                compareByDescending<ConversationItem> { it.id == state.activeDesktopConvId }
                    .thenByDescending { it.updateTime },
            )
    }

    val activeBannerConvs = remember(runningConvs, state.conversations, state.activeDesktopConvId) {
        if (runningConvs.isNotEmpty()) {
            runningConvs.take(6)
        } else {
            listOfNotNull(
                state.conversations.find { it.id == state.activeDesktopConvId },
            )
        }
    }

    // Strictly bind per-conversation telemetry by cascadeId so desktop-clicked windows never leak.
    val telemetryByConvId = remember(state.usageSnapshot, state.usageOverview) {
        val map = LinkedHashMap<String, LiveBannerTelemetry>()
        fun mergeEntry(
            cascadeId: String,
            isRunning: Boolean,
            latestTps: Double?,
            usedPct: Double?,
            contextTokens: Long?,
            limitTokens: Long?,
        ) {
            val key = cascadeId.trim().lowercase(Locale.US)
            if (key.isBlank()) return
            val prev = map[key]
            val nextPct = usedPct ?: prev?.usedPct
            var nextCtx = contextTokens ?: prev?.contextTokens
            var nextLim = limitTokens ?: prev?.limitTokens
            if (nextPct != null && nextCtx != null && nextLim != null && nextLim > 0L) {
                val impliedPct = (nextCtx.toDouble() / nextLim.toDouble()) * 100.0
                if (abs(impliedPct - nextPct) > 18.0) {
                    nextCtx = null
                    nextLim = null
                }
            }
            map[key] = LiveBannerTelemetry(
                isRunning = isRunning || (prev?.isRunning == true),
                latestTps = latestTps ?: prev?.latestTps,
                usedPct = nextPct,
                contextTokens = nextCtx,
                limitTokens = nextLim,
            )
        }

        state.usageOverview?.activeSessions.orEmpty().forEach { s ->
            mergeEntry(
                cascadeId = s.cascadeId,
                isRunning = s.isRunning,
                latestTps = s.latestTps ?: s.avgTps,
                usedPct = s.usedPct,
                contextTokens = s.contextTokens,
                limitTokens = s.limitTokens,
            )
        }
        state.usageOverview?.session?.let { s ->
            val key = s.cascadeId.trim().lowercase(Locale.US)
            if (key.isNotBlank() && !map.containsKey(key)) {
                mergeEntry(
                    cascadeId = s.cascadeId,
                    isRunning = s.isRunning,
                    latestTps = s.latestTps ?: s.avgTps,
                    usedPct = s.usedPct,
                    contextTokens = s.contextTokens,
                    limitTokens = s.limitTokens,
                )
            }
        }
        state.usageSnapshot?.activeSessions.orEmpty().forEach { a ->
            mergeEntry(
                cascadeId = a.cascadeId,
                isRunning = a.isRunning,
                latestTps = a.latestTps ?: a.avgTps,
                usedPct = a.usedPct,
                contextTokens = a.contextTokens,
                limitTokens = a.limitTokens,
            )
        }
        state.usageSnapshot?.activeConversation?.let { a ->
            mergeEntry(
                cascadeId = a.cascadeId,
                isRunning = a.isRunning,
                latestTps = a.latestTps ?: a.avgTps,
                usedPct = a.usedPct,
                contextTokens = a.contextTokens,
                limitTokens = a.limitTokens,
            )
        }
        map
    }

    val runningProjectIds = remember(state.conversations) {
        state.conversations
            .filter { it.runState == "RUN_STATE_RUNNING" }
            .map { it.projectId }
            .toSet()
    }

    val latestConvByProject = remember(state.conversations) {
        val map = LinkedHashMap<String, ConversationItem>()
        state.conversations.forEach { conv ->
            if (!map.containsKey(conv.projectId)) {
                map[conv.projectId] = conv
            }
        }
        map
    }

    val searchedProjects = remember(state.projects, state.conversations, state.projectSearchQuery) {
        val q = state.projectSearchQuery.trim().lowercase(Locale.US)
        if (q.isEmpty()) {
            state.projects
        } else {
            state.projects.filter { proj ->
                proj.name.lowercase(Locale.US).contains(q) ||
                    proj.workspacePaths.any { it.lowercase(Locale.US).contains(q) } ||
                    state.conversations.any { conv ->
                        conv.projectId == proj.id &&
                            (conv.title.lowercase(Locale.US).contains(q) || conv.summary.lowercase(Locale.US).contains(q))
                    }
            }
        }
    }

    val totalRunningProjectCount = remember(state.projects, runningProjectIds) {
        state.projects.count { runningProjectIds.contains(it.id) }
    }

    val filteredProjects = remember(searchedProjects, runningProjectIds, filter) {
        if (filter == WorkspaceFilter.RUNNING) {
            searchedProjects.filter { runningProjectIds.contains(it.id) }
        } else {
            val running = searchedProjects.filter { runningProjectIds.contains(it.id) }
            val idle = searchedProjects.filterNot { runningProjectIds.contains(it.id) }
            running + idle
        }
    }

    val hostTitle = state.displayServerHost
    val statusBadgeText = if (state.wsConnected) {
        val ver = state.bridgeStatus?.version.orEmpty()
        if (ver.isNotBlank()) "v$ver" else state.statusLabel
    } else {
        state.statusLabel
    }

    val pullToRefreshState = rememberPullToRefreshState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(p.canvas),
    ) {
        PullToRefreshBox(
            isRefreshing = state.isRefreshingHome,
            onRefresh = onRefresh,
            state = pullToRefreshState,
            indicator = {
                PullToRefreshDefaults.Indicator(
                    state = pullToRefreshState,
                    isRefreshing = state.isRefreshingHome,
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
                    top = statusBarTop + 68.dp,
                    bottom = bottomClearance,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // 1. Collapsible minimalist monochrome line-art + emerald eyes companion banner
                item(key = "workspace-companion-banner") {
                    WorkspaceCompanionBanner(
                        collapsed = heroCollapsed,
                        wsConnected = state.wsConnected,
                        runningCount = runningConvs.size,
                        connectedClientsCount = state.connectedClientsCount,
                        pendingQueueCount = state.pendingQueueCount,
                        waitUntilDesktopIdle = state.waitUntilDesktopIdle,
                        onToggleCollapse = { heroCollapsed = !heroCollapsed },
                        onOpenQueue = shell.onOpenQueueSheet,
                    )
                }

                // 2. Horizontal live desktop telemetry strip (or idle active conversation direct card)
                if (activeBannerConvs.isNotEmpty()) {
                    item(key = "live-telemetry-strip") {
                        Column(
                            modifier = Modifier.padding(top = 2.dp),
                            verticalArrangement = Arrangement.spacedBy(9.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                                ) {
                                    WorkBuddyEmeraldDot(
                                        active = runningConvs.isNotEmpty(),
                                        pulse = runningConvs.isNotEmpty(),
                                        size = 7.dp,
                                    )
                                    Text(
                                        text = if (runningConvs.isNotEmpty()) "桌面实时运行态势" else "桌面当前活跃会话",
                                        color = p.inkSecondary,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                Text(
                                    text = if (runningConvs.isNotEmpty()) "${activeBannerConvs.size} 个活跃" else "待机直达",
                                    color = p.inkTertiary,
                                    fontSize = 11.5.sp,
                                    style = TabularNumStyle,
                                )
                            }

                            if (activeBannerConvs.size == 1) {
                                val conv = activeBannerConvs.first()
                                LiveDesktopTelemetryCard(
                                    conv = conv,
                                    telemetry = telemetryByConvId[conv.id.trim().lowercase(Locale.US)],
                                    onClick = { onOpenLiveConversation(conv.id) },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            } else {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    activeBannerConvs.forEach { conv ->
                                        LiveDesktopTelemetryCard(
                                            conv = conv,
                                            telemetry = telemetryByConvId[conv.id.trim().lowercase(Locale.US)],
                                            onClick = { onOpenLiveConversation(conv.id) },
                                            modifier = Modifier.width(276.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. Ceramic white search field
                item(key = "project-search") {
                    ProjectSearchField(
                        value = state.projectSearchQuery,
                        placeholder = "搜索项目、工作区路径或会话标题",
                        onValueChange = onSearchQueryChange,
                    )
                }

                // 4. WorkBuddy segmented filter: All Projects / Running
                item(key = "project-filter") {
                    WorkBuddySegmentedControl(
                        items = listOf(
                            WorkBuddySegmentItem(
                                value = WorkspaceFilter.ALL,
                                label = "全部项目 (${state.projects.size})",
                            ),
                            WorkBuddySegmentItem(
                                value = WorkspaceFilter.RUNNING,
                                label = "运行中 ($totalRunningProjectCount)",
                            ),
                        ),
                        value = filter,
                        onValueChange = { filter = it },
                    )
                }

                // 5. De-rainbowed ceramic white project cards (or empty state)
                if (filteredProjects.isEmpty()) {
                    item(key = "projects-empty") {
                        WorkspaceEmptyCard(
                            hasAnyProjects = state.projects.isNotEmpty(),
                            isRunningFilter = filter == WorkspaceFilter.RUNNING && state.projectSearchQuery.isBlank(),
                            onShowAll = { filter = WorkspaceFilter.ALL },
                        )
                    }
                } else {
                    items(filteredProjects, key = { it.id }) { project ->
                        WorkBuddyProjectCard(
                            project = project,
                            latestConv = latestConvByProject[project.id],
                            hasRunningTask = runningProjectIds.contains(project.id),
                            onClick = { onOpenProject(project.id) },
                        )
                    }
                }
            }
        }

        // Borderless soft-fade top header: Host online capsule + Refresh / Queue dual pill
        WorkBuddyTopFadeHeader(
            modifier = Modifier.align(Alignment.TopCenter),
            bottomFadePadding = 20.dp,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                HostStatusCapsule(
                    hostLabel = hostTitle,
                    metaLabel = statusBadgeText,
                    online = state.wsConnected,
                    onClick = shell.onOpenCompanionTab,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.width(10.dp))
                WorkBuddyDoublePillButton(
                    leftIcon = Icons.Outlined.Refresh,
                    leftContentDescription = "刷新项目与运行态",
                    onLeftClick = onRefresh,
                    rightContent = {
                        QueueHeaderIcon(pendingCount = state.pendingQueueCount)
                    },
                    rightContentDescription = "查看送达队列（只读）",
                    onRightClick = shell.onOpenQueueSheet,
                )
            }
        }
    }
}

@Composable
private fun QueueHeaderIcon(pendingCount: Int) {
    val p = LocalWorkBuddyPalette.current
    Box(contentAlignment = Alignment.Center) {
        Icon(
            imageVector = Icons.Outlined.Inbox,
            contentDescription = "查看送达队列（只读）",
            tint = p.inkPrimary,
            modifier = Modifier.size(18.dp),
        )
        if (pendingCount > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 4.dp, y = (-3).dp)
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(p.warnAmber)
                    .border(1.4.dp, p.surface, CircleShape),
            )
        }
    }
}

@Composable
private fun HostStatusCapsule(
    hostLabel: String,
    metaLabel: String,
    online: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = LocalWorkBuddyPalette.current
    val pillShape = RoundedCornerShape(WorkBuddyRadii.Pill)

    Row(
        modifier = modifier
            .height(44.dp)
            .shadow(
                elevation = if (p.isDark) 8.dp else 7.dp,
                shape = pillShape,
                ambientColor = p.ambientShadowColor,
                spotColor = p.spotShadowColor,
            )
            .clip(pillShape)
            .background(p.surface)
            .then(
                if (p.isDark) {
                    Modifier.border(1.dp, p.floatingControlBorderColor, pillShape)
                } else {
                    Modifier
                },
            )
            .clickable(onClick = onClick)
            .padding(start = 12.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WorkBuddyEmeraldDot(active = online, pulse = online, size = 7.5.dp)
        Spacer(Modifier.width(8.dp))
        Text(
            text = hostLabel,
            color = p.inkPrimary,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.1).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        Spacer(Modifier.width(7.dp))
        Box(
            modifier = Modifier
                .clip(pillShape)
                .background(if (online) p.muted else p.dangerRedSoft)
                .padding(horizontal = 7.dp, vertical = 2.5.dp),
        ) {
            Text(
                text = metaLabel,
                color = if (online) p.inkSecondary else p.dangerRed,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                style = TabularNumStyle,
            )
        }
    }
}

@Composable
private fun WorkspaceCompanionBanner(
    collapsed: Boolean,
    wsConnected: Boolean,
    runningCount: Int,
    connectedClientsCount: Int,
    pendingQueueCount: Int,
    waitUntilDesktopIdle: Boolean,
    onToggleCollapse: () -> Unit,
    onOpenQueue: () -> Unit,
) {
    val p = LocalWorkBuddyPalette.current
    val cardShape = RoundedCornerShape(WorkBuddyRadii.Card)

    val verticalPad by animateDpAsState(
        targetValue = if (collapsed) 10.dp else 14.dp,
        animationSpec = tween(240, easing = WorkBuddyMotion.SpringEasing),
        label = "companion-vpad",
    )
    val mascotBoxSize by animateDpAsState(
        targetValue = if (collapsed) 32.dp else 44.dp,
        animationSpec = tween(240, easing = WorkBuddyMotion.SpringEasing),
        label = "companion-box-size",
    )
    val mascotCorner by animateDpAsState(
        targetValue = if (collapsed) 10.dp else 14.dp,
        animationSpec = tween(240, easing = WorkBuddyMotion.SpringEasing),
        label = "companion-box-corner",
    )
    val mascotCanvasSize by animateDpAsState(
        targetValue = if (collapsed) 22.dp else 30.dp,
        animationSpec = tween(240, easing = WorkBuddyMotion.SpringEasing),
        label = "companion-canvas-size",
    )
    val chevronRotation by animateFloatAsState(
        targetValue = if (collapsed) 180f else 0f,
        animationSpec = tween(220, easing = WorkBuddyMotion.SpringEasing),
        label = "companion-chevron-rot",
    )

    val title = when {
        !wsConnected -> "桌面桥接等待重连"
        runningCount > 0 -> "桌面 $runningCount 线程运行中"
        else -> "桌面在线待命中"
    }
    val subtitle =
        "$connectedClientsCount 台客户端在线 · 队列 $pendingQueueCount · ${if (waitUntilDesktopIdle) "防误注已开启" else "即时注入"}"

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = cardShape,
        color = p.surface,
        shadowElevation = if (p.isDark) 0.dp else 1.5.dp,
        border = if (p.isDark) BorderStroke(1.dp, p.cardBorderColor) else null,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = verticalPad),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onOpenQueue),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(mascotBoxSize)
                        .clip(RoundedCornerShape(mascotCorner))
                        .background(p.muted),
                    contentAlignment = Alignment.Center,
                ) {
                    WorkBuddyMascotCanvas(
                        strokeColor = p.inkPrimary,
                        eyeColor = if (wsConnected) p.emerald else p.inkTertiary,
                        awake = wsConnected,
                        happy = runningCount > 0,
                        modifier = Modifier.size(mascotCanvasSize),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        color = p.inkPrimary,
                        fontSize = if (collapsed) 13.5.sp else 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.1).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    AnimatedVisibility(
                        visible = !collapsed,
                        enter = expandVertically(tween(220, easing = WorkBuddyMotion.SpringEasing)) + fadeIn(tween(180)),
                        exit = shrinkVertically(tween(200, easing = WorkBuddyMotion.SpringEasing)) + fadeOut(tween(140)),
                    ) {
                        Text(
                            text = subtitle,
                            color = p.inkSecondary,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = TabularNumStyle,
                            modifier = Modifier.padding(top = 3.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(p.muted)
                    .clickable(onClick = onToggleCollapse),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.KeyboardArrowUp,
                    contentDescription = if (collapsed) "展开态势头" else "收起态势头",
                    tint = p.inkSecondary,
                    modifier = Modifier
                        .size(17.dp)
                        .graphicsLayer { rotationZ = chevronRotation },
                )
            }
        }
    }
}

/**
 * Pure Compose Canvas minimalist monochrome line-art desktop companion illustration with emerald eyes.
 */
@Composable
private fun WorkBuddyMascotCanvas(
    strokeColor: Color,
    eyeColor: Color,
    awake: Boolean,
    happy: Boolean,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val sx = size.width / 36f
        val sy = size.height / 36f
        val s = min(sx, sy)

        val lineStroke = Stroke(
            width = 1.75f * s,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )

        // Monitor shell
        drawRoundRect(
            color = strokeColor,
            topLeft = Offset(4f * s, 6f * s),
            size = Size(28f * s, 19f * s),
            cornerRadius = CornerRadius(5.5f * s, 5.5f * s),
            style = lineStroke,
        )

        // Stand neck and base
        drawLine(
            color = strokeColor,
            start = Offset(18f * s, 25f * s),
            end = Offset(18f * s, 29.5f * s),
            strokeWidth = 1.75f * s,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = strokeColor,
            start = Offset(13f * s, 29.5f * s),
            end = Offset(23f * s, 29.5f * s),
            strokeWidth = 1.75f * s,
            cap = StrokeCap.Round,
        )

        // Emerald companion eyes (or muted sleeping dashes when disconnected)
        if (awake) {
            drawCircle(
                color = eyeColor,
                radius = 2.15f * s,
                center = Offset(13.5f * s, 14.8f * s),
            )
            drawCircle(
                color = eyeColor,
                radius = 2.15f * s,
                center = Offset(22.5f * s, 14.8f * s),
            )
            // Tiny ceramic specular catch-lights
            val glint = Color.White.copy(alpha = 0.72f)
            drawCircle(
                color = glint,
                radius = 0.65f * s,
                center = Offset(14.1f * s, 14.1f * s),
            )
            drawCircle(
                color = glint,
                radius = 0.65f * s,
                center = Offset(23.1f * s, 14.1f * s),
            )
        } else {
            drawLine(
                color = eyeColor,
                start = Offset(11.6f * s, 15f * s),
                end = Offset(15.2f * s, 15f * s),
                strokeWidth = 1.6f * s,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = eyeColor,
                start = Offset(20.8f * s, 15f * s),
                end = Offset(24.4f * s, 15f * s),
                strokeWidth = 1.6f * s,
                cap = StrokeCap.Round,
            )
        }

        // Subtle mouth curve
        val smilePath = Path().apply {
            if (happy) {
                moveTo(15.2f * s, 19.3f * s)
                quadraticTo(18f * s, 21.4f * s, 20.8f * s, 19.3f * s)
            } else {
                moveTo(15.6f * s, 19.6f * s)
                quadraticTo(18f * s, 20.5f * s, 20.4f * s, 19.6f * s)
            }
        }
        drawPath(
            path = smilePath,
            color = strokeColor,
            style = Stroke(width = 1.45f * s, cap = StrokeCap.Round),
        )
    }
}

private data class LiveBannerTelemetry(
    val isRunning: Boolean = false,
    val latestTps: Double? = null,
    val usedPct: Double? = null,
    val contextTokens: Long? = null,
    val limitTokens: Long? = null,
)

@Composable
private fun LiveDesktopTelemetryCard(
    conv: ConversationItem,
    telemetry: LiveBannerTelemetry?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = LocalWorkBuddyPalette.current
    val isRunning = conv.runState == "RUN_STATE_RUNNING" || telemetry?.isRunning == true
    val projectLabel = conv.projectName.ifBlank { "本地项目" }
    val liveTps = telemetry?.latestTps
    val ctxTokens = telemetry?.contextTokens
    val limitTokens = telemetry?.limitTokens
    val ctxPct = telemetry?.usedPct
        ?: if (ctxTokens != null && limitTokens != null && limitTokens > 0L) {
            (ctxTokens.toDouble() / limitTokens.toDouble()) * 100.0
        } else {
            null
        }
    val cardShape = RoundedCornerShape(18.dp)

    Surface(
        modifier = modifier
            .clip(cardShape)
            .clickable(onClick = onClick),
        shape = cardShape,
        color = p.surface,
        shadowElevation = if (p.isDark) 0.dp else 1.5.dp,
        border = when {
            isRunning -> BorderStroke(1.dp, p.emerald.copy(alpha = if (p.isDark) 0.36f else 0.28f))
            p.isDark -> BorderStroke(1.dp, p.cardBorderColor)
            else -> BorderStroke(1.dp, p.subtleBorder)
        },
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    WorkBuddyEmeraldDot(active = isRunning, pulse = isRunning, size = 6.5.dp)
                    Text(
                        text = projectLabel,
                        color = p.inkSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(Modifier.width(8.dp))

                if (liveTps != null && liveTps > 0.0) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
                            .background(p.emeraldSoft)
                            .padding(horizontal = 8.dp, vertical = 2.5.dp),
                    ) {
                        Text(
                            text = String.format(Locale.US, "%.1f tok/s", liveTps),
                            style = MonoSmallStyle,
                            color = p.emerald,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
                            .background(if (isRunning) p.emeraldSoft else p.muted)
                            .padding(horizontal = 8.dp, vertical = 2.5.dp),
                    ) {
                        Text(
                            text = if (isRunning) "运行中" else "桌面当前",
                            color = if (isRunning) p.emerald else p.inkSecondary,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = conv.title.ifBlank { "未命名对话" },
                    color = p.inkPrimary,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.1).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = Icons.Outlined.ChevronRight,
                    contentDescription = null,
                    tint = p.inkTertiary,
                    modifier = Modifier.size(17.dp),
                )
            }

            if (ctxPct != null) {
                val clamped = ctxPct.coerceIn(0.0, 100.0)
                val barColor = when {
                    clamped >= 82.0 -> p.dangerRed
                    clamped >= 65.0 -> p.warnAmber
                    else -> p.emerald
                }
                val ctxLabel = if (ctxTokens != null && limitTokens != null && limitTokens > 0L) {
                    "上下文窗口 ${ctxTokens / 1000}k / ${limitTokens / 1000}k"
                } else {
                    "当前会话上下文占用"
                }
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = ctxLabel,
                            color = p.inkSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = TabularNumStyle,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = String.format(Locale.US, "%.0f%%", clamped),
                            style = MonoSmallStyle,
                            color = barColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.5.dp)
                            .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
                            .background(p.muted),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth((clamped / 100.0).toFloat().coerceIn(0.02f, 1f))
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
                                .background(barColor),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkBuddyProjectCard(
    project: ProjectItem,
    latestConv: ConversationItem?,
    hasRunningTask: Boolean,
    onClick: () -> Unit,
) {
    val p = LocalWorkBuddyPalette.current
    val cardShape = RoundedCornerShape(WorkBuddyRadii.Card)
    val shortPath = remember(project.workspacePaths) { formatShortPath(project.workspacePaths) }
    val previewLine = remember(latestConv, shortPath) {
        when {
            latestConv != null && latestConv.title.isNotBlank() -> latestConv.title
            latestConv != null && latestConv.summary.isNotBlank() -> latestConv.summary
            else -> shortPath
        }
    }
    val timeIso = latestConv?.updateTime?.ifBlank { project.lastUpdateTime } ?: project.lastUpdateTime
    val rel = formatRelativeTime(timeIso)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .clickable(onClick = onClick),
        shape = cardShape,
        color = p.surface,
        shadowElevation = if (p.isDark) 0.dp else 1.5.dp,
        border = if (p.isDark) BorderStroke(1.dp, p.cardBorderColor) else null,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                WorkBuddyProjectAvatar(
                    size = 44.dp,
                    icon = workBuddyProjectIconFor(project),
                    isRunning = hasRunningTask,
                    dotAtTopRight = true,
                    dotBorderColor = p.surface,
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = project.name,
                            color = p.inkPrimary,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-0.1).sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (rel.isNotBlank()) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = rel,
                                color = p.inkTertiary,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                softWrap = false,
                                style = TabularNumStyle,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = shortPath,
                            style = MonoSmallStyle,
                            color = p.inkSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
                                .background(p.muted)
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = "${project.count} 会话",
                                color = p.inkSecondary,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                                style = TabularNumStyle,
                            )
                        }
                    }
                }
            }

            if (latestConv != null) {
                HorizontalDivider(color = p.hairline, thickness = 0.8.dp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = previewLine,
                        color = p.inkSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
                            .background(if (hasRunningTask) p.emeraldSoft else p.muted)
                            .padding(horizontal = 7.5.dp, vertical = 2.5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (hasRunningTask) {
                            WorkBuddyEmeraldDot(active = true, pulse = false, size = 5.5.dp)
                        }
                        Text(
                            text = if (hasRunningTask) "运行中" else "待机",
                            color = if (hasRunningTask) p.emerald else p.inkSecondary,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkspaceEmptyCard(
    hasAnyProjects: Boolean,
    isRunningFilter: Boolean,
    onShowAll: () -> Unit,
) {
    val p = LocalWorkBuddyPalette.current
    val label = when {
        !hasAnyProjects -> "正在同步电脑端项目列表…"
        isRunningFilter -> "当前没有运行中的项目"
        else -> "未找到匹配的项目或子聊天"
    }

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
                .padding(vertical = 38.dp, horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(p.muted),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isRunningFilter) Icons.Outlined.CheckCircle else Icons.Outlined.FolderOpen,
                    contentDescription = null,
                    tint = p.inkSecondary,
                    modifier = Modifier.size(20.dp),
                )
            }
            Text(
                text = label,
                color = p.inkSecondary,
                fontSize = 13.5.sp,
                textAlign = TextAlign.Center,
            )
            if (isRunningFilter) {
                Box(
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
                        .background(p.muted)
                        .clickable(onClick = onShowAll)
                        .padding(horizontal = 13.dp, vertical = 7.dp),
                ) {
                    Text(
                        text = "查看全部项目",
                        color = p.inkPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
internal fun ProjectSearchField(
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = LocalWorkBuddyPalette.current
    var isFocused by remember { mutableStateOf(false) }
    val borderColor by animateColorAsState(
        targetValue = if (isFocused) {
            p.inkPrimary.copy(alpha = if (p.isDark) 0.36f else 0.24f)
        } else {
            p.subtleBorder
        },
        animationSpec = tween(180, easing = WorkBuddyMotion.SpringEasing),
        label = "search-border-color",
    )
    val shape = RoundedCornerShape(WorkBuddyRadii.Input)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(42.dp),
        shape = shape,
        color = p.surface,
        shadowElevation = if (p.isDark) 0.dp else 1.5.dp,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = null,
                tint = p.inkSecondary,
                modifier = Modifier.size(17.dp),
            )
            Box(modifier = Modifier.weight(1f)) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        color = p.inkTertiary,
                        fontSize = 13.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        color = p.inkPrimary,
                        fontSize = 13.5.sp,
                    ),
                    cursorBrush = SolidColor(p.emerald),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { isFocused = it.isFocused },
                )
            }
            if (value.isNotEmpty()) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "清除搜索",
                    tint = p.inkSecondary,
                    modifier = Modifier
                        .size(17.dp)
                        .clickable { onValueChange("") },
                )
            }
        }
    }
}
