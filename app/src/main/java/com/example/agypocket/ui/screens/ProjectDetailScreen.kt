package com.example.agypocket.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Refresh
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.agypocket.data.model.ConversationItem
import com.example.agypocket.ui.components.StatusDot
import com.example.agypocket.ui.components.StatusTone
import com.example.agypocket.ui.components.TopBarActionButton
import com.example.agypocket.ui.components.formatRelativeTime
import com.example.agypocket.ui.components.formatShortPath
import com.example.agypocket.ui.state.AgyPocketUiState
import com.example.agypocket.ui.theme.AgyPocketThemeTokens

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

    val c = AgyPocketThemeTokens.colors
    val project = state.activeProject

    val projectConversations = remember(state.conversations, state.activeProjectId, state.projectConvSearchQuery) {
        val q = state.projectConvSearchQuery.trim().lowercase()
        state.conversations.filter { conv ->
            if (conv.projectId != state.activeProjectId) return@filter false
            if (q.isEmpty()) return@filter true
            conv.title.lowercase().contains(q) || conv.summary.lowercase().contains(q)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg),
    ) {
        // Seamless Native Level-2 Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 8.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            TopBarActionButton(
                icon = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = "返回项目列表",
                onClick = onBack,
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = project?.name ?: "项目对话",
                    color = c.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${projectConversations.size} 个对话 · ${formatShortPath(project?.workspacePaths.orEmpty())}",
                    color = c.textMuted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            TopBarActionButton(
                icon = Icons.Outlined.Refresh,
                contentDescription = "刷新对话",
                onClick = onRefresh,
            )

            // Crisp pill CTA for New Chat in this project
            Row(
                modifier = Modifier
                    .height(34.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(c.btnPrimaryBg)
                    .clickable(onClick = onNewChatClick)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = null,
                    tint = c.btnPrimaryFg,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "新建",
                    color = c.btnPrimaryFg,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }

        // Project Conversations List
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
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item(key = "project-search") {
                    ProjectSearchField(
                        value = state.projectConvSearchQuery,
                        placeholder = "搜索该项目内的对话",
                        onValueChange = onSearchQueryChange,
                    )
                }

                item(key = "project-conversations") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = c.surface,
                        shadowElevation = if (c.isDark) 0.dp else 1.5.dp,
                        border = if (c.isDark) BorderStroke(1.dp, c.border) else null,
                    ) {
                        if (projectConversations.isEmpty()) {
                            Text(
                                text = if (state.projectConvSearchQuery.isBlank()) {
                                    "该项目下暂无对话记录，点击右上角「新建」即可开始"
                                } else {
                                    "未找到匹配的对话记录"
                                },
                                color = c.textMuted,
                                fontSize = 14.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 40.dp, horizontal = 20.dp),
                            )
                        } else {
                            Column {
                                projectConversations.forEachIndexed { idx, conv ->
                                    ProjectConversationRow(
                                        conv = conv,
                                        isDesktopActive = conv.id == state.activeDesktopConvId,
                                        onClick = { onOpenConversation(conv.id) },
                                    )
                                    if (idx < projectConversations.lastIndex) {
                                        HorizontalDivider(
                                            color = c.border,
                                            thickness = 0.6.dp,
                                            modifier = Modifier.padding(start = 48.dp),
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
}

@Composable
private fun ProjectConversationRow(
    conv: ConversationItem,
    isDesktopActive: Boolean,
    onClick: () -> Unit,
) {
    val c = AgyPocketThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.ChatBubbleOutline,
            contentDescription = null,
            tint = if (isDesktopActive) c.accent else c.textMuted,
            modifier = Modifier
                .align(Alignment.Top)
                .padding(top = 3.dp)
                .size(18.dp),
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = conv.title,
                    color = c.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                val timeLabel = formatRelativeTime(conv.updateTime)
                if (timeLabel.isNotBlank()) {
                    Text(
                        text = timeLabel,
                        color = c.textMuted,
                        fontSize = 12.sp,
                    )
                }
            }

            if (conv.summary.isNotBlank() && conv.summary != conv.title) {
                Text(
                    text = conv.summary,
                    color = c.textSecondary,
                    fontSize = 13.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 19.sp,
                )
            }

            val showMeta = isDesktopActive || conv.runState == "RUN_STATE_RUNNING" || conv.pinned
            if (showMeta) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 2.dp),
                ) {
                    if (isDesktopActive) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(c.accentSoft)
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = "桌面当前会话",
                                color = c.accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }

                    if (conv.runState == "RUN_STATE_RUNNING") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            StatusDot(tone = StatusTone.OK, size = 6.dp)
                            Text(
                                text = "运行中",
                                color = c.statusOk,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }

                    if (conv.pinned) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PushPin,
                                contentDescription = null,
                                tint = c.textMuted,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = "置顶",
                                color = c.textMuted,
                                fontSize = 11.sp,
                            )
                        }
                    }
                }
            }
        }

        Icon(
            imageVector = Icons.Outlined.ChevronRight,
            contentDescription = null,
            tint = c.textMuted.copy(alpha = 0.7f),
            modifier = Modifier.size(19.dp),
        )
    }
}
