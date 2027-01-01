package com.example.agypocket.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.agypocket.data.model.ConversationItem
import com.example.agypocket.data.model.ProjectItem
import com.example.agypocket.ui.state.AgyPocketUiState
import com.example.agypocket.ui.theme.LocalWorkBuddyPalette
import com.example.agypocket.ui.theme.TabularNumStyle
import com.example.agypocket.ui.theme.WorkBuddyMotion
import com.example.agypocket.ui.theme.WorkBuddyRadii
import java.util.Locale
import kotlin.math.roundToInt

/**
 * 82%-width WorkBuddy right-push card side drawer.
 * Strictly preserves the Phase 1 public signature while providing full WorkBuddy ceramic craft,
 * real-time search filtering, emerald highlight & auto-scroll on monitor project jumps,
 * live telemetry snippets, and read-only pin/star/desktop-active status.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WorkBuddyDrawer(
    state: AgyPocketUiState,
    onSelectConversation: (conversationId: String, projectId: String) -> Unit,
    onNewChat: (projectId: String) -> Unit,
    onRefresh: () -> Unit,
    onRescanQr: () -> Unit,
    onOpenCompanionTab: () -> Unit,
    onOpenQueueDetails: () -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = LocalWorkBuddyPalette.current
    val listState = rememberLazyListState()
    val collapsedProjects = remember { mutableStateMapOf<String, Boolean>() }
    var searchFocused by remember { mutableStateOf(false) }
    val query = state.drawerSearchQuery.trim().lowercase(Locale.ROOT)

    val convsByProject = remember(state.conversations) {
        val map = LinkedHashMap<String, MutableList<ConversationItem>>()
        state.conversations.forEach { conv ->
            val pid = conv.projectId.ifBlank { "outside-of-project" }
            map.getOrPut(pid) { mutableListOf() }.add(conv)
        }
        map
    }

    val filteredProjects = remember(state.projects, convsByProject, query) {
        val allProjects = state.projects.toMutableList()
        val knownIds = allProjects.map { it.id }.toSet()
        convsByProject.forEach { (pid, convs) ->
            if (!knownIds.contains(pid) && convs.isNotEmpty()) {
                val first = convs.first()
                allProjects.add(
                    ProjectItem(
                        id = pid,
                        name = first.projectName.ifBlank { "未归属项目" },
                        workspacePaths = first.workspacePaths,
                        count = convs.size,
                        lastUpdateTime = first.updateTime,
                    ),
                )
            }
        }
        allProjects.filter { proj ->
            if (query.isEmpty()) return@filter true
            if (proj.name.lowercase(Locale.ROOT).contains(query)) return@filter true
            val list = convsByProject[proj.id].orEmpty()
            list.any {
                it.title.lowercase(Locale.ROOT).contains(query) ||
                    it.summary.lowercase(Locale.ROOT).contains(query)
            }
        }
    }

    // Auto-expand and scroll to highlighted project when jumping from Usage Monitor
    LaunchedEffect(state.drawerHighlightedProjectId, state.isDrawerOpen, filteredProjects) {
        val highlighted = state.drawerHighlightedProjectId
        if (state.isDrawerOpen && highlighted.isNotBlank()) {
            collapsedProjects[highlighted] = false
            val targetIdx = filteredProjects.indexOfFirst { it.id == highlighted }
            if (targetIdx >= 0) {
                listState.animateScrollToItem(targetIdx)
            }
        }
    }

    val planTierLabel = (
        state.usageSnapshot?.planTier?.displayLabel
            ?: state.usageOverview?.planTier?.displayLabel
            ?: ""
        ).trim()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(p.canvas)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(start = 16.dp, top = 10.dp, end = 14.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        // 1. Top Desktop Companion Host Card
        DrawerHostCard(
            hostName = state.displayServerHost,
            planTierLabel = planTierLabel,
            connected = state.wsConnected,
            statusLabel = state.statusLabel,
            pluginVersion = state.bridgeStatus?.version ?: "1.2.0",
            onOpenCompanion = onOpenCompanionTab,
            onRescanQr = onRescanQr,
        )

        // 2. Full-width Ceramic Floating "新建对话" Large Capsule
        DrawerNewChatButton(
            onClick = { onNewChat(state.currentConvProjectId) },
        )

        // 3. Real-time Search Filter Input
        val searchBg by animateColorAsState(
            targetValue = if (searchFocused) p.surface else p.muted,
            animationSpec = tween(180),
            label = "drawer-search-bg",
        )
        val searchBorder by animateColorAsState(
            targetValue = if (searchFocused) p.hairline else p.subtleBorder,
            animationSpec = tween(180),
            label = "drawer-search-border",
        )
        val searchShape = RoundedCornerShape(WorkBuddyRadii.Input)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .clip(searchShape)
                .background(searchBg)
                .border(1.dp, searchBorder, searchShape)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = null,
                tint = p.inkSecondary,
                modifier = Modifier.size(16.dp),
            )
            Box(modifier = Modifier.weight(1f)) {
                if (state.drawerSearchQuery.isEmpty()) {
                    Text(
                        text = "搜索项目或会话...",
                        color = p.inkSecondary,
                        fontSize = 13.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = state.drawerSearchQuery,
                    onValueChange = onSearchQueryChanged,
                    singleLine = true,
                    textStyle = TextStyle(color = p.inkPrimary, fontSize = 13.5.sp),
                    cursorBrush = SolidColor(p.emerald),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { searchFocused = it.isFocused },
                )
            }
            if (state.drawerSearchQuery.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
                        .clickable { onSearchQueryChanged("") }
                        .padding(4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "清除搜索",
                        tint = p.inkSecondary,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
        }

        // 4. Project-Grouped Conversation List
        PullToRefreshBox(
            isRefreshing = state.isRefreshingHome,
            onRefresh = onRefresh,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            if (filteredProjects.isEmpty()) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 42.dp, horizontal = 16.dp),
                ) {
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = if (query.isNotEmpty()) Icons.Outlined.SearchOff else Icons.Outlined.FolderOpen,
                                contentDescription = null,
                                tint = p.inkTertiary,
                                modifier = Modifier.size(28.dp),
                            )
                            Text(
                                text = if (query.isNotEmpty()) "未找到匹配的项目或会话" else "暂无项目记录，下拉刷新同步桌面",
                                color = p.inkSecondary,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 10.dp),
                ) {
                    items(filteredProjects, key = { it.id }) { proj ->
                        val highlighted = state.drawerHighlightedProjectId == proj.id
                        val collapsed = query.isEmpty() && !highlighted && (collapsedProjects[proj.id] == true)
                        val allConvs = convsByProject[proj.id].orEmpty()
                        val filteredConvs = if (query.isEmpty() || proj.name.lowercase(Locale.ROOT).contains(query)) {
                            allConvs
                        } else {
                            allConvs.filter {
                                it.title.lowercase(Locale.ROOT).contains(query) ||
                                    it.summary.lowercase(Locale.ROOT).contains(query)
                            }
                        }
                        val hasRunning = allConvs.any { it.runState == "RUN_STATE_RUNNING" }
                        val containerBg by animateColorAsState(
                            targetValue = if (highlighted) p.surface else Color.Transparent,
                            animationSpec = tween(240, easing = WorkBuddyMotion.SpringEasing),
                            label = "drawer-proj-bg",
                        )
                        val arrowRotation by animateFloatAsState(
                            targetValue = if (collapsed) -90f else 0f,
                            animationSpec = tween(180, easing = WorkBuddyMotion.SpringEasing),
                            label = "drawer-proj-arrow",
                        )
                        val groupShape = RoundedCornerShape(18.dp)

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (highlighted) {
                                        Modifier.shadow(
                                            elevation = if (p.isDark) 6.dp else 5.dp,
                                            shape = groupShape,
                                            ambientColor = p.emerald.copy(alpha = if (p.isDark) 0.24f else 0.16f),
                                            spotColor = p.emerald.copy(alpha = if (p.isDark) 0.28f else 0.18f),
                                        )
                                    } else {
                                        Modifier
                                    },
                                )
                                .clip(groupShape)
                                .background(containerBg)
                                .then(
                                    if (highlighted) {
                                        Modifier.border(1.5.dp, p.emerald, groupShape)
                                    } else {
                                        Modifier
                                    },
                                )
                                .padding(6.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { collapsedProjects[proj.id] = !collapsed }
                                    .padding(horizontal = 6.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                WorkBuddyProjectAvatar(
                                    size = 34.dp,
                                    icon = drawerProjectIcon(proj),
                                    isRunning = hasRunning,
                                    dotAtTopRight = false,
                                    dotBorderColor = if (highlighted) p.surface else p.canvas,
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = proj.name,
                                            color = p.inkPrimary,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false),
                                        )
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
                                                .background(if (highlighted) p.emeraldSoft else p.muted)
                                                .padding(horizontal = 6.dp, vertical = 1.dp),
                                        ) {
                                            Text(
                                                text = "${filteredConvs.size}",
                                                color = if (highlighted) p.emerald else p.inkSecondary,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                style = TabularNumStyle,
                                                softWrap = false,
                                            )
                                        }
                                    }
                                    if (highlighted) {
                                        Text(
                                            text = formatShortPath(proj.workspacePaths),
                                            color = p.inkSecondary,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = Icons.Outlined.KeyboardArrowDown,
                                    contentDescription = if (collapsed) "展开项目" else "收起项目",
                                    tint = p.inkSecondary,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .graphicsLayer { rotationZ = arrowRotation },
                                )
                            }

                            AnimatedVisibility(
                                visible = !collapsed,
                                enter = expandVertically(tween(200, easing = WorkBuddyMotion.SpringEasing)) + fadeIn(tween(150)),
                                exit = shrinkVertically(tween(170, easing = WorkBuddyMotion.SpringEasing)) + fadeOut(tween(120)),
                            ) {
                                Column(modifier = Modifier.padding(top = 2.dp)) {
                                    filteredConvs.forEach { conv ->
                                        val selected = conv.id == state.currentConvId
                                        val isRunning = conv.runState == "RUN_STATE_RUNNING"
                                        val isDesktopActive = conv.id == state.activeDesktopConvId
                                        val (liveTps, liveUsedPct) = drawerLiveMetricsFor(state, conv.id)
                                        DrawerConversationRow(
                                            conversation = conv,
                                            selected = selected,
                                            isRunning = isRunning,
                                            isDesktopActive = isDesktopActive,
                                            liveTps = liveTps,
                                            liveUsedPct = liveUsedPct,
                                            onClick = { onSelectConversation(conv.id, proj.id) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. Pinned Bottom Read-only Delivery Queue & Companion Status Bar
        DrawerFooterQueueCard(
            connected = state.wsConnected,
            clientsCount = state.connectedClientsCount,
            pendingQueueCount = state.pendingQueueCount,
            waitUntilDesktopIdle = state.waitUntilDesktopIdle,
            onClick = onOpenQueueDetails,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DrawerHostCard(
    hostName: String,
    planTierLabel: String,
    connected: Boolean,
    statusLabel: String,
    pluginVersion: String,
    onOpenCompanion: () -> Unit,
    onRescanQr: () -> Unit,
) {
    val p = LocalWorkBuddyPalette.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.985f else 1f,
        animationSpec = tween(120, easing = WorkBuddyMotion.SpringEasing),
        label = "drawer-host-scale",
    )
    val cardShape = RoundedCornerShape(18.dp)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(cardShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onOpenCompanion,
            ),
        shape = cardShape,
        color = p.surface,
        border = if (p.isDark) BorderStroke(1.dp, p.cardBorderColor) else null,
        shadowElevation = if (p.isDark) 0.dp else 2.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 13.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(11.dp),
        ) {
            WorkBuddyProjectAvatar(
                size = 40.dp,
                icon = Icons.Outlined.DesktopWindows,
                isRunning = connected,
                dotAtTopRight = false,
                dotBorderColor = p.surface,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                // FlowRow prevents any overflow on 82%-width narrow columns
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = hostName,
                        color = p.inkPrimary,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.align(Alignment.CenterVertically),
                    )
                    if (planTierLabel.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterVertically)
                                .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
                                .background(p.muted)
                                .padding(horizontal = 6.dp, vertical = 1.dp),
                        ) {
                            Text(
                                text = planTierLabel,
                                color = p.inkSecondary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    WorkBuddyEmeraldDot(active = connected, pulse = false, size = 6.dp)
                    Text(
                        text = "$statusLabel · 插件 v$pluginVersion",
                        color = p.inkSecondary,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TabularNumStyle,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(p.muted)
                    .clickable(onClick = onRescanQr),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.QrCodeScanner,
                    contentDescription = "重扫二维码配对",
                    tint = p.inkPrimary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun DrawerNewChatButton(
    onClick: () -> Unit,
) {
    val p = LocalWorkBuddyPalette.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.98f else 1f,
        animationSpec = tween(120, easing = WorkBuddyMotion.SpringEasing),
        label = "drawer-new-scale",
    )
    val newBtnShape = RoundedCornerShape(16.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = if (p.isDark) 6.dp else 5.dp,
                shape = newBtnShape,
                ambientColor = p.ambientShadowColor,
                spotColor = p.spotShadowColor,
            )
            .clip(newBtnShape)
            .background(p.surface)
            .then(
                if (p.isDark) {
                    Modifier.border(1.dp, p.floatingControlBorderColor, newBtnShape)
                } else {
                    Modifier
                },
            )
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.Add,
            contentDescription = null,
            tint = p.inkPrimary,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(7.dp))
        Text(
            text = "新建对话",
            color = p.inkPrimary,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun DrawerFooterQueueCard(
    connected: Boolean,
    clientsCount: Int,
    pendingQueueCount: Int,
    waitUntilDesktopIdle: Boolean,
    onClick: () -> Unit,
) {
    val p = LocalWorkBuddyPalette.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.985f else 1f,
        animationSpec = tween(120, easing = WorkBuddyMotion.SpringEasing),
        label = "drawer-footer-scale",
    )
    val shape = RoundedCornerShape(14.dp)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        shape = shape,
        color = p.surface,
        border = if (p.isDark) BorderStroke(1.dp, p.cardBorderColor) else null,
        shadowElevation = if (p.isDark) 0.dp else 1.5.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            WorkBuddyEmeraldDot(active = connected, pulse = false, size = 6.5.dp)
            Text(
                text = "$clientsCount 台在线 · 队列 $pendingQueueCount · ${if (waitUntilDesktopIdle) "防误注已开" else "自由注入"}",
                color = p.inkSecondary,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TabularNumStyle,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = "查看送达队列与伴侣状态",
                tint = p.inkSecondary,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DrawerConversationRow(
    conversation: ConversationItem,
    selected: Boolean,
    isRunning: Boolean,
    isDesktopActive: Boolean,
    liveTps: Double?,
    liveUsedPct: Double?,
    onClick: () -> Unit,
) {
    val p = LocalWorkBuddyPalette.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.985f else 1f,
        animationSpec = tween(110, easing = WorkBuddyMotion.SpringEasing),
        label = "drawer-conv-scale",
    )
    // Selected capsule: #ECECEC in light mode, #222429 in dark mode
    val selectedBg = if (p.isDark) Color(0xFF222429) else Color(0xFFECECEC)
    val relTime = formatRelativeTime(conversation.updateTime)

    val rateParts = buildList {
        if (isRunning && liveTps != null && liveTps > 0.0) {
            add(String.format(Locale.US, "%.1f t/s", liveTps))
        }
        if (liveUsedPct != null) {
            add("上下文 ${liveUsedPct.roundToInt()}%")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 3.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(13.dp))
            .background(if (selected) selectedBg else Color.Transparent)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            if (isRunning) {
                Box(modifier = Modifier.padding(top = 5.dp)) {
                    WorkBuddyEmeraldDot(active = true, pulse = true, size = 7.dp)
                }
            }
            Text(
                text = conversation.title.trim().ifEmpty { "未命名对话" },
                color = p.inkPrimary,
                fontSize = 13.5.sp,
                lineHeight = 18.5.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (conversation.pinned || conversation.starred) {
                Row(
                    modifier = Modifier.padding(top = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    if (conversation.pinned) {
                        Icon(
                            imageVector = Icons.Outlined.PushPin,
                            contentDescription = "桌面置顶（只读）",
                            tint = p.inkSecondary,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                    if (conversation.starred) {
                        Icon(
                            imageVector = Icons.Outlined.StarOutline,
                            contentDescription = "桌面星标（只读）",
                            tint = p.inkSecondary,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
            }
        }

        if (isDesktopActive || rateParts.isNotEmpty() || relTime.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (isDesktopActive) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterVertically)
                            .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
                            .background(p.emeraldSoft)
                            .padding(horizontal = 6.dp, vertical = 1.5.dp),
                    ) {
                        Text(
                            text = "桌面当前",
                            color = p.emerald,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            softWrap = false,
                        )
                    }
                }
                if (rateParts.isNotEmpty()) {
                    Text(
                        text = rateParts.joinToString(" · "),
                        color = if (isRunning) p.inkPrimary.copy(alpha = 0.78f) else p.inkSecondary,
                        fontSize = 10.5.sp,
                        fontWeight = if (isRunning) FontWeight.Medium else FontWeight.Normal,
                        style = TabularNumStyle,
                        modifier = Modifier.align(Alignment.CenterVertically),
                    )
                }
                if (relTime.isNotEmpty()) {
                    Text(
                        text = relTime,
                        color = p.inkSecondary,
                        fontSize = 11.sp,
                        style = TabularNumStyle,
                        modifier = Modifier.align(Alignment.CenterVertically),
                    )
                }
            }
        }
    }
}

private fun drawerLiveMetricsFor(
    state: AgyPocketUiState,
    convId: String,
): Pair<Double?, Double?> {
    if (convId.isBlank()) return null to null
    val snap = state.usageSnapshot
    if (snap != null) {
        snap.activeSessions.firstOrNull { it.cascadeId.equals(convId, ignoreCase = true) }?.let {
            return (it.latestTps ?: it.avgTps) to it.usedPct
        }
        val ac = snap.activeConversation
        if (ac != null && ac.cascadeId.equals(convId, ignoreCase = true)) {
            return (ac.latestTps ?: ac.avgTps) to ac.usedPct
        }
    }
    val ov = state.usageOverview
    if (ov != null) {
        ov.activeSessions.firstOrNull { it.cascadeId.equals(convId, ignoreCase = true) }?.let {
            return (it.latestTps ?: it.avgTps) to it.usedPct
        }
        val sess = ov.session
        if (sess != null && sess.cascadeId.equals(convId, ignoreCase = true)) {
            return (sess.latestTps ?: sess.avgTps) to sess.usedPct
        }
    }
    return null to null
}

private fun drawerProjectIcon(proj: ProjectItem): ImageVector {
    val lower = "${proj.name} ${proj.workspacePaths.joinToString(" ")}".lowercase(Locale.ROOT)
    return when {
        lower.contains("plugin") || lower.contains("extension") || lower.contains("bridge") ->
            Icons.Outlined.Extension
        lower.contains("pocket") || lower.contains("flutter") || lower.contains("android") || lower.contains("mobile") ->
            Icons.Outlined.Smartphone
        lower.contains("dotfile") || lower.contains("shell") || lower.contains("cli") || lower.contains("script") ->
            Icons.Outlined.Terminal
        else -> Icons.Outlined.Folder
    }
}
