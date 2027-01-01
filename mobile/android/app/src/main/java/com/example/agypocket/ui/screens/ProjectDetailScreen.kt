package com.example.agypocket.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.StarOutline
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.agypocket.data.model.ConversationItem
import com.example.agypocket.data.model.DeliveryItem
import com.example.agypocket.data.model.ProjectItem
import com.example.agypocket.ui.components.LocalWorkBuddyShell
import com.example.agypocket.ui.components.WorkBuddyCircleButton
import com.example.agypocket.ui.components.WorkBuddyEmeraldDot
import com.example.agypocket.ui.components.WorkBuddyProjectAvatar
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

private enum class ProjectDetailTab {
    SESSIONS,
    QUEUE,
}

private enum class ProjectSessionFilter {
    ALL,
    RUNNING,
}

private enum class QueueScopeFilter {
    PROJECT,
    GLOBAL,
}

private data class ConvTelemetryLite(
    val isRunning: Boolean = false,
    val tps: Double? = null,
    val usedPct: Double? = null,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectDetailScreen(
    state: AgyPocketUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onOpenConversation: (String) -> Unit,
    onNewChatClick: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val p = LocalWorkBuddyPalette.current
    val shell = LocalWorkBuddyShell.current
    val density = LocalDensity.current
    val project = state.activeProject

    var activeTab by rememberSaveable { mutableStateOf(ProjectDetailTab.SESSIONS) }
    var sessionFilter by rememberSaveable { mutableStateOf(ProjectSessionFilter.ALL) }
    var queueScope by rememberSaveable { mutableStateOf(QueueScopeFilter.PROJECT) }

    val statusBarTop = with(density) { WindowInsets.statusBars.getTop(density).toDp() }
    val navBarBottom = with(density) { WindowInsets.navigationBars.getBottom(density).toDp() }
    val bottomInset = maxOf(navBarBottom, shell.navBarClearance) + 28.dp

    val handleRefresh = remember(onRefresh, shell) {
        {
            onRefresh()
            shell.onRefreshQueue()
        }
    }

    val projectAllConvs = remember(state.conversations, state.activeProjectId) {
        state.conversations.filter { it.projectId == state.activeProjectId }
    }
    val runningCount = remember(projectAllConvs) {
        projectAllConvs.count { it.runState == "RUN_STATE_RUNNING" }
    }
    val projectConvIds = remember(projectAllConvs) {
        projectAllConvs.map { it.id }.toSet()
    }

    val filteredConvs = remember(projectAllConvs, state.projectConvSearchQuery, sessionFilter) {
        val q = state.projectConvSearchQuery.trim().lowercase(Locale.US)
        projectAllConvs.filter { conv ->
            if (sessionFilter == ProjectSessionFilter.RUNNING && conv.runState != "RUN_STATE_RUNNING") {
                return@filter false
            }
            if (q.isEmpty()) return@filter true
            conv.title.lowercase(Locale.US).contains(q) || conv.summary.lowercase(Locale.US).contains(q)
        }
    }

    val telemetryMap = remember(state.usageOverview, state.usageSnapshot) {
        val map = LinkedHashMap<String, ConvTelemetryLite>()
        fun put(id: String, tps: Double?, usedPct: Double?, running: Boolean) {
            val k = id.trim().lowercase(Locale.US)
            if (k.isBlank()) return
            val prev = map[k]
            map[k] = ConvTelemetryLite(
                isRunning = running || (prev?.isRunning == true),
                tps = tps ?: prev?.tps,
                usedPct = usedPct ?: prev?.usedPct,
            )
        }
        state.usageOverview?.activeSessions.orEmpty().forEach { s ->
            put(s.cascadeId, s.latestTps ?: s.avgTps, s.usedPct, s.isRunning)
        }
        state.usageOverview?.session?.let { s ->
            put(s.cascadeId, s.latestTps ?: s.avgTps, s.usedPct, s.isRunning)
        }
        state.usageSnapshot?.activeSessions.orEmpty().forEach { a ->
            put(a.cascadeId, a.latestTps ?: a.avgTps, a.usedPct, a.isRunning)
        }
        state.usageSnapshot?.activeConversation?.let { a ->
            put(a.cascadeId, a.latestTps ?: a.avgTps, a.usedPct, a.isRunning)
        }
        map
    }

    // Filter read-only delivery queue items associated with this project (with graceful global fallback)
    val projectQueueItems = remember(state.queueItems, state.activeProjectId, projectConvIds) {
        state.queueItems.filter { item ->
            (item.projectId.isNotBlank() && item.projectId == state.activeProjectId) ||
                (item.conversationId.isNotBlank() && projectConvIds.contains(item.conversationId))
        }
    }
    val hasProjectSpecificQueue = projectQueueItems.isNotEmpty()
    val showScopeToggle = hasProjectSpecificQueue && state.queueItems.size > projectQueueItems.size
    val effectiveQueueItems = if (!hasProjectSpecificQueue) {
        state.queueItems
    } else if (queueScope == QueueScopeFilter.PROJECT) {
        projectQueueItems
    } else {
        state.queueItems
    }
    val pendingQueueCount = remember(effectiveQueueItems) {
        effectiveQueueItems.count { it.status == "queued" || it.status == "dispatching" }
    }

    val pullToRefreshState = rememberPullToRefreshState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(p.canvas),
    ) {
        PullToRefreshBox(
            isRefreshing = state.isRefreshingHome || (activeTab == ProjectDetailTab.QUEUE && state.isLoadingQueue),
            onRefresh = handleRefresh,
            state = pullToRefreshState,
            indicator = {
                PullToRefreshDefaults.Indicator(
                    state = pullToRefreshState,
                    isRefreshing = state.isRefreshingHome || (activeTab == ProjectDetailTab.QUEUE && state.isLoadingQueue),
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
                    bottom = bottomInset,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // 1. Ceramic white project header card
                item(key = "project-header-card") {
                    ProjectHeaderCard(
                        project = project,
                        totalSessions = projectAllConvs.size,
                        runningSessions = runningCount,
                        onNewChatClick = onNewChatClick,
                    )
                }

                // 2. WorkBuddy classic underline segmented tabs: Sessions | Delivery Queue (Read-only)
                item(key = "project-underline-tabs") {
                    UnderlineTabsBar(
                        activeTab = activeTab,
                        pendingQueueCount = pendingQueueCount,
                        onSelectTab = { next ->
                            if (activeTab != next) {
                                activeTab = next
                                if (next == ProjectDetailTab.QUEUE) {
                                    shell.onRefreshQueue()
                                }
                            }
                        },
                    )
                }

                if (activeTab == ProjectDetailTab.SESSIONS) {
                    // Secondary search inside project
                    item(key = "project-search") {
                        ProjectSearchField(
                            value = state.projectConvSearchQuery,
                            placeholder = "在当前项目内搜索会话…",
                            onValueChange = onSearchQueryChange,
                        )
                    }

                    // All / Running capsule filter pills
                    item(key = "project-session-filter") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CapsuleFilterPill(
                                label = "全部 (${projectAllConvs.size})",
                                selected = sessionFilter == ProjectSessionFilter.ALL,
                                onClick = { sessionFilter = ProjectSessionFilter.ALL },
                            )
                            CapsuleFilterPill(
                                label = "运行中 ($runningCount)",
                                selected = sessionFilter == ProjectSessionFilter.RUNNING,
                                showDot = runningCount > 0,
                                onClick = { sessionFilter = ProjectSessionFilter.RUNNING },
                            )
                        }
                    }

                    // Ceramic white conversation list card
                    item(key = "project-conversations-card") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(WorkBuddyRadii.Card),
                            color = p.surface,
                            shadowElevation = if (p.isDark) 0.dp else 1.5.dp,
                            border = if (p.isDark) BorderStroke(1.dp, p.cardBorderColor) else null,
                        ) {
                            if (filteredConvs.isEmpty()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 40.dp, horizontal = 20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ChatBubbleOutline,
                                        contentDescription = null,
                                        tint = p.inkTertiary,
                                        modifier = Modifier.size(26.dp),
                                    )
                                    Text(
                                        text = when {
                                            sessionFilter == ProjectSessionFilter.RUNNING && state.projectConvSearchQuery.isBlank() ->
                                                "该项目当前没有运行中的会话"
                                            state.projectConvSearchQuery.isBlank() ->
                                                "该项目下暂无会话记录，点击上方「新建」即可开始"
                                            else ->
                                                "未找到匹配的会话记录"
                                        },
                                        color = p.inkSecondary,
                                        fontSize = 13.5.sp,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            } else {
                                Column {
                                    filteredConvs.forEachIndexed { idx, conv ->
                                        ProjectConversationRow(
                                            conv = conv,
                                            isDesktopActive = conv.id == state.activeDesktopConvId,
                                            telemetry = telemetryMap[conv.id.trim().lowercase(Locale.US)],
                                            onClick = { onOpenConversation(conv.id) },
                                        )
                                        if (idx < filteredConvs.lastIndex) {
                                            HorizontalDivider(
                                                color = p.hairline,
                                                thickness = 0.8.dp,
                                                modifier = Modifier.padding(horizontal = 16.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // ===== Read-only Delivery Queue Pane (0 write buttons) =====
                    item(key = "queue-safety-badges") {
                        ReadOnlySafetyBadgesRow(
                            allowMobileSend = state.allowMobileSend,
                            autoInjectOnPanel = state.autoInjectOnPanel,
                            waitUntilDesktopIdle = state.waitUntilDesktopIdle,
                        )
                    }

                    item(key = "queue-section-header") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = if (hasProjectSpecificQueue && queueScope == QueueScopeFilter.PROJECT) {
                                        "本项目送达记录 (/api/queue · 只读)"
                                    } else {
                                        "全局近期送达队列 (/api/queue · 只读)"
                                    },
                                    color = p.inkSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(Modifier.width(8.dp))
                                if (state.isLoadingQueue) {
                                    Text(
                                        text = "同步中…",
                                        color = p.emerald,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                } else {
                                    Text(
                                        text = "${effectiveQueueItems.size} 条",
                                        color = p.inkTertiary,
                                        fontSize = 11.5.sp,
                                        maxLines = 1,
                                        softWrap = false,
                                        style = TabularNumStyle,
                                    )
                                }
                            }

                            if (showScopeToggle) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    CapsuleFilterPill(
                                        label = "仅本项目 (${projectQueueItems.size})",
                                        selected = queueScope == QueueScopeFilter.PROJECT,
                                        onClick = { queueScope = QueueScopeFilter.PROJECT },
                                    )
                                    CapsuleFilterPill(
                                        label = "全部队列 (${state.queueItems.size})",
                                        selected = queueScope == QueueScopeFilter.GLOBAL,
                                        onClick = { queueScope = QueueScopeFilter.GLOBAL },
                                    )
                                }
                            } else if (!hasProjectSpecificQueue && state.queueItems.isNotEmpty()) {
                                Text(
                                    text = "当前项目暂无专属排队记录，以下展示电脑端最近全局送达记录（只读）",
                                    color = p.inkTertiary,
                                    fontSize = 11.5.sp,
                                )
                            }
                        }
                    }

                    if (effectiveQueueItems.isEmpty()) {
                        item(key = "queue-empty") {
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
                                        .padding(vertical = 36.dp, horizontal = 20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Inbox,
                                        contentDescription = null,
                                        tint = p.inkTertiary,
                                        modifier = Modifier.size(26.dp),
                                    )
                                    Text(
                                        text = "当前暂无排队或近期送达记录",
                                        color = p.inkPrimary,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = "手机端发往桌面 Antigravity 的排队与防误注状态将在此只读同步",
                                        color = p.inkSecondary,
                                        fontSize = 12.sp,
                                        lineHeight = 17.5.sp,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        }
                    } else {
                        items(effectiveQueueItems, key = { it.id }) { item ->
                            ReadOnlyQueueItemCard(item = item)
                        }
                    }
                }
            }
        }

        // Floating WorkBuddy top-fade header: < back + centered title + refresh circle button
        WorkBuddyTopFadeHeader(
            modifier = Modifier.align(Alignment.TopCenter),
            bottomFadePadding = 20.dp,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                WorkBuddyCircleButton(
                    icon = Icons.Outlined.ChevronLeft,
                    iconSize = 24.dp,
                    contentDescription = "返回工作台",
                    onClick = onBack,
                )
                Text(
                    text = "项目详情",
                    color = p.inkPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.2).sp,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                WorkBuddyCircleButton(
                    icon = Icons.Outlined.Refresh,
                    iconSize = 19.dp,
                    contentDescription = "刷新会话与队列",
                    onClick = handleRefresh,
                )
            }
        }
    }
}

@Composable
private fun ProjectHeaderCard(
    project: ProjectItem?,
    totalSessions: Int,
    runningSessions: Int,
    onNewChatClick: () -> Unit,
) {
    val p = LocalWorkBuddyPalette.current
    val shortPath = remember(project?.workspacePaths) { formatShortPath(project?.workspacePaths.orEmpty()) }
    val statsLabel = if (runningSessions > 0) {
        "$totalSessions 条会话 · $runningSessions 运行中"
    } else {
        "$totalSessions 条会话"
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(WorkBuddyRadii.Card),
        color = p.surface,
        shadowElevation = if (p.isDark) 0.dp else 1.5.dp,
        border = if (p.isDark) BorderStroke(1.dp, p.cardBorderColor) else null,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(15.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            WorkBuddyProjectAvatar(
                size = 46.dp,
                icon = workBuddyProjectIconFor(project),
                isRunning = runningSessions > 0,
                dotAtTopRight = true,
                dotBorderColor = p.surface,
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = project?.name ?: "项目对话",
                    color = p.inkPrimary,
                    fontSize = 16.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.15).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = shortPath,
                    style = MonoSmallStyle,
                    color = p.inkSecondary,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = statsLabel,
                    color = p.inkTertiary,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TabularNumStyle,
                )
            }

            // Pure ink-black (dark: ceramic white) + 新建 pill CTA
            Row(
                modifier = Modifier
                    .height(36.dp)
                    .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
                    .background(p.btnPrimaryBg)
                    .clickable(onClick = onNewChatClick)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = null,
                    tint = p.btnPrimaryInk,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "新建",
                    color = p.btnPrimaryInk,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun UnderlineTabsBar(
    activeTab: ProjectDetailTab,
    pendingQueueCount: Int,
    onSelectTab: (ProjectDetailTab) -> Unit,
) {
    val p = LocalWorkBuddyPalette.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            UnderlineTabItem(
                label = "会话列表",
                selected = activeTab == ProjectDetailTab.SESSIONS,
                onClick = { onSelectTab(ProjectDetailTab.SESSIONS) },
            )
            UnderlineTabItem(
                label = "送达队列",
                badgeLabel = if (pendingQueueCount > 0) "排队 $pendingQueueCount" else "只读",
                badgeHighlight = pendingQueueCount > 0,
                selected = activeTab == ProjectDetailTab.QUEUE,
                onClick = { onSelectTab(ProjectDetailTab.QUEUE) },
            )
        }
        HorizontalDivider(color = p.hairline, thickness = 1.dp)
    }
}

@Composable
private fun UnderlineTabItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    badgeLabel: String? = null,
    badgeHighlight: Boolean = false,
) {
    val p = LocalWorkBuddyPalette.current
    val indicatorColor by animateColorAsState(
        targetValue = if (selected) p.inkPrimary else Color.Transparent,
        animationSpec = tween(220, easing = WorkBuddyMotion.SpringEasing),
        label = "tab-underline-color",
    )

    Column(
        modifier = Modifier
            .width(IntrinsicSize.Max)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier.padding(vertical = 9.dp, horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = label,
                color = if (selected) p.inkPrimary else p.inkSecondary,
                fontSize = 14.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
            )
            if (badgeLabel != null) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
                        .background(if (badgeHighlight) p.warnAmberSoft else p.muted)
                        .padding(horizontal = 6.5.dp, vertical = 1.5.dp),
                ) {
                    Text(
                        text = badgeLabel,
                        color = if (badgeHighlight) p.warnAmber else p.inkSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        style = TabularNumStyle,
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.5.dp)
                .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
                .background(indicatorColor),
        )
    }
}

@Composable
private fun CapsuleFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    showDot: Boolean = false,
) {
    val p = LocalWorkBuddyPalette.current
    val bg by animateColorAsState(
        targetValue = if (selected) p.btnPrimaryBg else p.muted,
        animationSpec = tween(180, easing = WorkBuddyMotion.SpringEasing),
        label = "filter-pill-bg",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) p.btnPrimaryInk else p.inkSecondary,
        animationSpec = tween(180),
        label = "filter-pill-fg",
    )

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 6.5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (showDot) {
            WorkBuddyEmeraldDot(active = true, pulse = false, size = 6.dp)
        }
        Text(
            text = label,
            color = fg,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
            style = TabularNumStyle,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProjectConversationRow(
    conv: ConversationItem,
    isDesktopActive: Boolean,
    telemetry: ConvTelemetryLite?,
    onClick: () -> Unit,
) {
    val p = LocalWorkBuddyPalette.current
    val isRunning = conv.runState == "RUN_STATE_RUNNING" || telemetry?.isRunning == true
    val timeLabel = formatRelativeTime(conv.updateTime)
    val liveTps = telemetry?.tps
    val usedPct = telemetry?.usedPct

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (isRunning) {
                Box(modifier = Modifier.padding(top = 6.dp)) {
                    WorkBuddyEmeraldDot(active = true, pulse = true, size = 7.dp)
                }
            }
            Text(
                text = conv.title.ifBlank { "未命名对话" },
                color = p.inkPrimary,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 20.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (conv.pinned || conv.starred) {
                Row(
                    modifier = Modifier.padding(top = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (conv.pinned) {
                        Icon(
                            imageVector = Icons.Outlined.PushPin,
                            contentDescription = "桌面置顶（只读）",
                            tint = p.inkSecondary,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    if (conv.starred) {
                        Icon(
                            imageVector = Icons.Outlined.StarOutline,
                            contentDescription = "桌面星标（只读）",
                            tint = p.inkSecondary,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (isDesktopActive) {
                MiniBadgeChip(
                    label = "桌面当前",
                    bg = p.emeraldSoft,
                    fg = p.emerald,
                )
            }
            if (isRunning) {
                MiniBadgeChip(
                    label = if (liveTps != null && liveTps > 0.0) {
                        String.format(Locale.US, "运行中 · %.1f tok/s", liveTps)
                    } else {
                        "运行中"
                    },
                    bg = p.emeraldSoft,
                    fg = p.emerald,
                )
            } else {
                MiniBadgeChip(
                    label = "空闲",
                    bg = p.muted,
                    fg = p.inkSecondary,
                )
            }
            if (usedPct != null) {
                MiniBadgeChip(
                    label = String.format(Locale.US, "上下文 %.0f%%", usedPct.coerceIn(0.0, 100.0)),
                    bg = p.muted,
                    fg = p.inkSecondary,
                )
            }
        }

        if (conv.summary.isNotBlank() && conv.summary != conv.title) {
            Text(
                text = conv.summary,
                color = p.inkSecondary,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (timeLabel.isNotBlank()) "最近更新 $timeLabel" else "会话就绪",
                color = p.inkTertiary,
                fontSize = 11.5.sp,
                style = TabularNumStyle,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "进入对话",
                    color = p.inkSecondary,
                    fontSize = 11.5.sp,
                )
                Icon(
                    imageVector = Icons.Outlined.ChevronRight,
                    contentDescription = null,
                    tint = p.inkTertiary,
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }
}

@Composable
private fun MiniBadgeChip(
    label: String,
    bg: Color,
    fg: Color,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
            .background(bg)
            .padding(horizontal = 7.5.dp, vertical = 2.5.dp),
    ) {
        Text(
            text = label,
            color = fg,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            style = TabularNumStyle,
        )
    }
}

@Composable
private fun ReadOnlySafetyBadgesRow(
    allowMobileSend: Boolean,
    autoInjectOnPanel: Boolean,
    waitUntilDesktopIdle: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SafetyBadgeCard(
            title = "允许手机发送",
            value = if (allowMobileSend) "已开启" else "已禁用",
            positive = allowMobileSend,
            dangerWhenFalse = true,
            modifier = Modifier.weight(1f),
        )
        SafetyBadgeCard(
            title = "面板自动注入",
            value = if (autoInjectOnPanel) "已开启" else "手动确认",
            positive = autoInjectOnPanel,
            modifier = Modifier.weight(1f),
        )
        SafetyBadgeCard(
            title = "等待桌面空闲",
            value = if (waitUntilDesktopIdle) "防误注开启" else "直接注入",
            positive = waitUntilDesktopIdle,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun SafetyBadgeCard(
    title: String,
    value: String,
    positive: Boolean,
    modifier: Modifier = Modifier,
    dangerWhenFalse: Boolean = false,
) {
    val p = LocalWorkBuddyPalette.current
    val valueColor = when {
        positive -> p.emerald
        dangerWhenFalse -> p.dangerRed
        else -> p.warnAmber
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = p.surface,
        shadowElevation = if (p.isDark) 0.dp else 1.dp,
        border = BorderStroke(1.dp, p.cardBorderColor),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = title,
                color = p.inkSecondary,
                fontSize = 10.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = value,
                color = valueColor,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ReadOnlyQueueItemCard(item: DeliveryItem) {
    val p = LocalWorkBuddyPalette.current
    val isDelivered = item.status == "delivered"
    val isFailed = item.status == "failed" || item.status == "cancelled"
    val pillBg = when {
        isDelivered -> p.emeraldSoft
        isFailed -> p.dangerRedSoft
        else -> p.warnAmberSoft
    }
    val pillFg = when {
        isDelivered -> p.emerald
        isFailed -> p.dangerRed
        else -> p.warnAmber
    }
    val stateText = when (item.status) {
        "delivered" -> "已送达"
        "queued" -> if (item.queuePosition > 0) "排队 #${item.queuePosition}" else "排队中"
        "dispatching" -> "注入中"
        "failed" -> "失败"
        "cancelled" -> "已取消"
        else -> item.status
    }
    val detailLabel = when (item.status) {
        "delivered" -> if (item.continuationMode == "relay") "已接力续写并注入桌面" else "已自动注入桌面会话"
        "queued" -> when (item.waitReason) {
            "desktop_busy" -> "桌面 AI 执行中，防误注排队中"
            "target_panel_offline" -> "等待电脑端切回目标会话面板"
            "manual_approval" -> "等待桌面端人工确认注入"
            else -> if (item.continuationMode == "relay") "等待接力续写就绪" else "排队等待送达桌面"
        }
        "dispatching" -> "正在向桌面侧边栏注入"
        "failed" -> item.error.ifBlank { "送达桌面失败" }
        "cancelled" -> "已在电脑端取消"
        else -> item.status
    }

    val title = item.conversationTitle.trim().ifEmpty {
        if (item.target == "new") "新建对话任务" else "桌面当前会话"
    }
    val preview = item.previewText.ifBlank {
        if (item.attachments.isNotEmpty()) "[${item.attachments.size} 张图片消息]" else "(空消息)"
    }
    val footerMeta = listOf(detailLabel, item.clientName)
        .filter { it.isNotBlank() }
        .joinToString(" · ")
    val rel = formatRelativeTime(item.createdAt)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = p.surface,
        shadowElevation = if (p.isDark) 0.dp else 1.5.dp,
        border = if (p.isDark) BorderStroke(1.dp, p.cardBorderColor) else null,
    ) {
        Column(
            modifier = Modifier.padding(13.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = title,
                    color = p.inkPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                MiniBadgeChip(label = stateText, bg = pillBg, fg = pillFg)
            }

            Text(
                text = preview,
                color = p.inkSecondary,
                fontSize = 12.5.sp,
                lineHeight = 17.5.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = footerMeta,
                    color = p.inkTertiary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (rel.isNotBlank()) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = rel,
                        color = p.inkTertiary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        softWrap = false,
                        style = TabularNumStyle,
                    )
                }
            }
        }
    }
}
