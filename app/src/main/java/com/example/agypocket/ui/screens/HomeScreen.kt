package com.example.agypocket.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.agypocket.data.model.ConversationItem
import com.example.agypocket.data.model.ProjectItem
import com.example.agypocket.data.model.UsageActiveConversation
import com.example.agypocket.data.model.UsageLiveSnapshot
import com.example.agypocket.data.model.UsageSessionStats
import com.example.agypocket.ui.components.StatusDot
import com.example.agypocket.ui.components.StatusPill
import com.example.agypocket.ui.components.StatusTone
import com.example.agypocket.ui.components.TopBarActionButton
import com.example.agypocket.ui.components.formatRelativeTime
import com.example.agypocket.ui.components.formatShortPath
import com.example.agypocket.ui.state.AgyPocketUiState
import com.example.agypocket.ui.theme.AgyPocketThemeTokens
import com.example.agypocket.ui.theme.MonoSmallStyle
import kotlin.math.abs

private val ProjectAvatarColors = listOf(
    Color(0xFF0D9488),
    Color(0xFF2563EB),
    Color(0xFF7C3AED),
    Color(0xFFD97706),
    Color(0xFF059669),
    Color(0xFFDB2777),
)

private fun avatarColorFor(name: String): Color {
    val idx = abs(name.hashCode()) % ProjectAvatarColors.size
    return ProjectAvatarColors[idx]
}

private fun avatarAbbrevFor(name: String): String {
    val clean = name.trim()
    if (clean.isEmpty()) return "AG"
    val firstChar = clean.first()
    return if (firstChar.code > 127) {
        clean.take(1)
    } else {
        val parts = clean.split('-', '_', ' ', '.').filter { it.isNotBlank() }
        if (parts.size >= 2) {
            "${parts[0].first()}${parts[1].first()}".uppercase()
        } else {
            clean.take(2).uppercase()
        }
    }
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
    val c = AgyPocketThemeTokens.colors

    val activeBannerConvs = remember(state.conversations, state.activeDesktopConvId) {
        val running = state.conversations
            .filter { it.runState == "RUN_STATE_RUNNING" }
            .sortedWith(
                compareByDescending<ConversationItem> { it.id == state.activeDesktopConvId }
                    .thenByDescending { it.updateTime },
            )
            .take(6)
        if (running.isNotEmpty()) {
            running
        } else {
            listOfNotNull(
                state.conversations.find { it.id == state.activeDesktopConvId },
            )
        }
    }

    val telemetryByConvId = remember(state.usageSnapshot, state.usageOverview) {
        val map = LinkedHashMap<String, LiveBannerTelemetry>()
        state.usageOverview?.activeSessions.orEmpty().forEach { s ->
            val key = s.cascadeId.lowercase()
            if (key.isNotBlank()) {
                map[key] = LiveBannerTelemetry(
                    isRunning = s.isRunning,
                    latestTps = s.latestTps ?: s.avgTps,
                    usedPct = s.usedPct,
                    contextTokens = s.contextTokens,
                    limitTokens = s.limitTokens,
                )
            }
        }
        state.usageOverview?.session?.let { s ->
            val key = s.cascadeId.lowercase()
            if (key.isNotBlank() && !map.containsKey(key)) {
                map[key] = LiveBannerTelemetry(
                    isRunning = s.isRunning,
                    latestTps = s.latestTps ?: s.avgTps,
                    usedPct = s.usedPct,
                    contextTokens = s.contextTokens,
                    limitTokens = s.limitTokens,
                )
            }
        }
        state.usageSnapshot?.activeSessions.orEmpty().forEach { a ->
            val key = a.cascadeId.lowercase()
            if (key.isNotBlank()) {
                val prev = map[key]
                map[key] = LiveBannerTelemetry(
                    isRunning = a.isRunning || (prev?.isRunning == true),
                    latestTps = a.latestTps ?: a.avgTps ?: prev?.latestTps,
                    usedPct = a.usedPct ?: prev?.usedPct,
                    contextTokens = a.contextTokens ?: prev?.contextTokens,
                    limitTokens = a.limitTokens ?: prev?.limitTokens,
                )
            }
        }
        state.usageSnapshot?.activeConversation?.let { a ->
            val key = a.cascadeId.lowercase()
            if (key.isNotBlank()) {
                val prev = map[key]
                map[key] = LiveBannerTelemetry(
                    isRunning = a.isRunning || (prev?.isRunning == true),
                    latestTps = a.latestTps ?: a.avgTps ?: prev?.latestTps,
                    usedPct = a.usedPct ?: prev?.usedPct,
                    contextTokens = a.contextTokens ?: prev?.contextTokens,
                    limitTokens = a.limitTokens ?: prev?.limitTokens,
                )
            }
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

    val filteredProjects = remember(state.projects, state.conversations, state.projectSearchQuery) {
        val q = state.projectSearchQuery.trim().lowercase()
        if (q.isEmpty()) {
            state.projects
        } else {
            state.projects.filter { p ->
                p.name.lowercase().contains(q) ||
                    p.workspacePaths.any { it.lowercase().contains(q) } ||
                    state.conversations.any { conv ->
                        conv.projectId == p.id &&
                            (conv.title.lowercase().contains(q) || conv.summary.lowercase().contains(q))
                    }
            }
        }
    }

    val runningProjects = remember(filteredProjects, runningProjectIds) {
        filteredProjects.filter { runningProjectIds.contains(it.id) }
    }
    val recentProjects = remember(filteredProjects, runningProjectIds) {
        filteredProjects.filterNot { runningProjectIds.contains(it.id) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg),
    ) {
        // Minimal IM Header (Theme, Voice, Disconnect moved cleanly to Tab 3 Settings)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "消息",
                    color = c.textPrimary,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.3).sp,
                    maxLines = 1,
                )
                StatusPill(tone = state.statusTone, label = state.statusLabel)
            }

            TopBarActionButton(
                icon = Icons.Outlined.Refresh,
                contentDescription = "刷新项目与对话",
                onClick = onRefresh,
            )
        }

        // Level 1 Body: Telemetry-Enhanced Active Banner + Soft Search + Sectioned IM Project Directory
        PullToRefreshBox(
            isRefreshing = state.isRefreshingHome,
            onRefresh = onRefresh,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 106.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Scheme 3: Live Desktop Telemetry Active Card(s) — split per active conversation for 1-tap direct jump
                if (activeBannerConvs.isNotEmpty()) {
                    item(key = "live-telemetry-banners") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (activeBannerConvs.size >= 2) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "活跃对话直达",
                                        color = c.accent,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = "${activeBannerConvs.size} 个运行中",
                                        color = c.textMuted,
                                        fontSize = 11.5.sp,
                                    )
                                }
                            }
                            activeBannerConvs.forEach { conv ->
                                val tel = telemetryByConvId[conv.id.lowercase()]
                                LiveDesktopTelemetryBanner(
                                    conv = conv,
                                    telemetry = tel,
                                    onClick = { onOpenLiveConversation(conv.id) },
                                )
                            }
                        }
                    }
                }

                // Soft Search Field
                item(key = "project-search") {
                    ProjectSearchField(
                        value = state.projectSearchQuery,
                        placeholder = "搜索项目、路径或子聊天",
                        onValueChange = onSearchQueryChange,
                    )
                }

                // Empty State
                if (filteredProjects.isEmpty()) {
                    item(key = "projects-empty") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            color = c.surface,
                            shadowElevation = if (c.isDark) 0.dp else 1.5.dp,
                            border = if (c.isDark) BorderStroke(1.dp, c.border) else null,
                        ) {
                            Text(
                                text = if (state.projects.isEmpty()) {
                                    "正在同步电脑端项目列表…"
                                } else {
                                    "未找到匹配的项目或子聊天"
                                },
                                color = c.textMuted,
                                fontSize = 14.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 44.dp, horizontal = 16.dp),
                            )
                        }
                    }
                } else {
                    // Section A: Running Projects (Scheme 3 elevated highlight group)
                    if (runningProjects.isNotEmpty()) {
                        item(key = "projects-running-group") {
                            ProjectGroupSection(
                                title = "运行中项目",
                                count = runningProjects.size,
                                highlightBorder = true,
                                projects = runningProjects,
                                runningProjectIds = runningProjectIds,
                                latestConvByProject = latestConvByProject,
                                onOpenProject = onOpenProject,
                            )
                        }
                    }

                    // Section B: Recent Projects
                    if (recentProjects.isNotEmpty()) {
                        item(key = "projects-recent-group") {
                            ProjectGroupSection(
                                title = if (runningProjects.isNotEmpty()) "最近项目" else "项目列表",
                                count = recentProjects.size,
                                highlightBorder = false,
                                projects = recentProjects,
                                runningProjectIds = runningProjectIds,
                                latestConvByProject = latestConvByProject,
                                onOpenProject = onOpenProject,
                            )
                        }
                    }
                }
            }
        }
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
private fun LiveDesktopTelemetryBanner(
    conv: ConversationItem,
    telemetry: LiveBannerTelemetry?,
    onClick: () -> Unit,
) {
    val c = AgyPocketThemeTokens.colors
    val isRunning = conv.runState == "RUN_STATE_RUNNING" || telemetry?.isRunning == true
    val tag = if (isRunning) {
        "桌面实时态势 · ${conv.projectName.ifBlank { "本地项目" }}"
    } else {
        "桌面当前活跃 · ${conv.projectName.ifBlank { "本地项目" }}"
    }

    val liveTps = telemetry?.latestTps
    val ctxTokens = telemetry?.contextTokens
    val limitTokens = telemetry?.limitTokens
    val ctxPct = telemetry?.usedPct
        ?: if (ctxTokens != null && limitTokens != null && limitTokens > 0L) {
            (ctxTokens.toDouble() / limitTokens.toDouble()) * 100.0
        } else {
            null
        }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = c.surface,
        shadowElevation = if (c.isDark) 0.dp else 2.5.dp,
        border = BorderStroke(1.dp, c.accentBorder),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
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
                    StatusDot(tone = if (isRunning) StatusTone.OK else StatusTone.WARN, size = 7.dp)
                    Text(
                        text = tag,
                        color = c.accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (liveTps != null && liveTps > 0.0) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(c.surfaceRaised)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = String.format("%.1f tok/s", liveTps),
                            style = MonoSmallStyle,
                            color = c.textPrimary,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = conv.title.ifBlank { "未命名对话" },
                    color = c.textPrimary,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "直达",
                    color = c.accent,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                )
                Icon(
                    imageVector = Icons.Outlined.ChevronRight,
                    contentDescription = null,
                    tint = c.accent,
                    modifier = Modifier.size(18.dp),
                )
            }

            if (ctxPct != null) {
                val clamped = ctxPct.coerceIn(0.0, 100.0)
                val barColor = when {
                    clamped >= 82.0 -> c.statusErr
                    clamped >= 65.0 -> c.statusWarn
                    else -> c.accent
                }
                val ctxLabel = if (ctxTokens != null && limitTokens != null && limitTokens > 0) {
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
                            color = c.textMuted,
                            fontSize = 11.5.sp,
                        )
                        Text(
                            text = String.format("%.0f%%", clamped),
                            style = MonoSmallStyle,
                            color = barColor,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(c.surfaceRaised),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth((clamped / 100.0).toFloat().coerceAtLeast(0.02f))
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(999.dp))
                                .background(barColor),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProjectGroupSection(
    title: String,
    count: Int,
    highlightBorder: Boolean,
    projects: List<ProjectItem>,
    runningProjectIds: Set<String>,
    latestConvByProject: Map<String, ConversationItem>,
    onOpenProject: (String) -> Unit,
) {
    val c = AgyPocketThemeTokens.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = title,
                color = if (highlightBorder) c.accent else c.textSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = "$count 个项目",
                color = c.textMuted,
                fontSize = 12.sp,
            )
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = c.surface,
            shadowElevation = if (c.isDark) 0.dp else 1.5.dp,
            border = when {
                highlightBorder -> BorderStroke(1.dp, c.accentBorder)
                c.isDark -> BorderStroke(1.dp, c.border)
                else -> null
            },
        ) {
            Column {
                projects.forEachIndexed { idx, project ->
                    ImProjectRow(
                        project = project,
                        latestConv = latestConvByProject[project.id],
                        hasRunningTask = runningProjectIds.contains(project.id),
                        onClick = { onOpenProject(project.id) },
                    )
                    if (idx < projects.lastIndex) {
                        HorizontalDivider(
                            color = c.border,
                            thickness = 0.6.dp,
                            modifier = Modifier.padding(start = 74.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ImProjectRow(
    project: ProjectItem,
    latestConv: ConversationItem?,
    hasRunningTask: Boolean,
    onClick: () -> Unit,
) {
    val c = AgyPocketThemeTokens.colors
    val avatarBg = remember(project.name) { avatarColorFor(project.name) }
    val avatarText = remember(project.name) { avatarAbbrevFor(project.name) }

    val previewLine = remember(latestConv, project) {
        when {
            latestConv != null && latestConv.title.isNotBlank() -> latestConv.title
            latestConv != null && latestConv.summary.isNotBlank() -> latestConv.summary
            else -> formatShortPath(project.workspacePaths)
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // WeChat/IM style rounded square avatar with live running badge
        Box(modifier = Modifier.size(44.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(13.dp))
                    .background(avatarBg.copy(alpha = if (c.isDark) 0.85f else 0.92f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = avatarText,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            if (hasRunningTask) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(c.statusOk)
                        .border(2.dp, c.surface, CircleShape),
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = project.name,
                    color = c.textPrimary,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(c.surfaceRaised)
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                ) {
                    Text(
                        text = "${project.count}",
                        color = c.textMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Box(modifier = Modifier.weight(1f))
                val rel = formatRelativeTime(latestConv?.updateTime?.ifBlank { project.lastUpdateTime } ?: project.lastUpdateTime)
                if (rel.isNotBlank()) {
                    Text(
                        text = rel,
                        color = c.textMuted,
                        fontSize = 12.sp,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (hasRunningTask) {
                    Text(
                        text = "[运行中]",
                        color = c.statusOk,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Text(
                    text = previewLine,
                    color = c.textSecondary,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Icon(
            imageVector = Icons.Outlined.ChevronRight,
            contentDescription = null,
            tint = c.textMuted.copy(alpha = 0.65f),
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
internal fun ProjectSearchField(
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = AgyPocketThemeTokens.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(c.surfaceRaised)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.Search,
            contentDescription = null,
            tint = c.textMuted,
            modifier = Modifier.size(18.dp),
        )
        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    color = c.textMuted,
                    fontSize = 14.sp,
                    maxLines = 1,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(
                    color = c.textPrimary,
                    fontSize = 14.sp,
                ),
                cursorBrush = SolidColor(c.accent),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (value.isNotEmpty()) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = "清除搜索",
                tint = c.textMuted,
                modifier = Modifier
                    .size(18.dp)
                    .clickable { onValueChange("") },
            )
        }
    }
}
