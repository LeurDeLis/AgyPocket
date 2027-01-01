package com.example.agypocket.ui.screens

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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.agypocket.data.model.ChatFontSize
import com.example.agypocket.data.model.ChatNotchSide
import com.example.agypocket.data.model.ChatNotchVertical
import com.example.agypocket.data.model.PlanBadgeStyle
import com.example.agypocket.data.model.TargetMode
import com.example.agypocket.data.model.ThemeMode
import com.example.agypocket.data.update.AppUpdateUiState
import com.example.agypocket.data.update.UpdateChannel
import com.example.agypocket.ui.components.LocalWorkBuddyShell
import com.example.agypocket.ui.components.NavModePreviewCards
import com.example.agypocket.ui.components.WorkBuddyCircleButton
import com.example.agypocket.ui.components.WorkBuddyEmeraldDot
import com.example.agypocket.ui.components.WorkBuddyProjectAvatar
import com.example.agypocket.ui.components.WorkBuddySegmentItem
import com.example.agypocket.ui.components.WorkBuddySegmentedControl
import com.example.agypocket.ui.components.WorkBuddyTopFadeHeader
import com.example.agypocket.ui.state.AgyPocketUiState
import com.example.agypocket.ui.theme.LocalWorkBuddyPalette
import com.example.agypocket.ui.theme.TabularNumStyle
import com.example.agypocket.ui.theme.WorkBuddyMotion
import com.example.agypocket.ui.theme.WorkBuddyRadii
import java.util.Locale

/**
 * WorkBuddy Plan-A Companion / Settings screen.
 * Preserves the exact MainActivity.kt invocation signature and 100% of real preferences,
 * multi-channel OTA, install permission guidance, and Store compliance logic.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: AgyPocketUiState,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetChatFontSize: (ChatFontSize) -> Unit,
    onSetPlanBadgeStyle: (PlanBadgeStyle) -> Unit,
    onSetCollapseThinking: (Boolean) -> Unit,
    onSetCollapseTools: (Boolean) -> Unit,
    onSetDefaultTargetMode: (TargetMode) -> Unit,
    onSetHapticFeedback: (Boolean) -> Unit,
    onSetKeepScreenAwake: (Boolean) -> Unit,
    onSetChatNotchEnabled: (Boolean) -> Unit,
    onSetChatNotchAlwaysVisible: (Boolean) -> Unit,
    onSetChatNotchAutoHide: (Boolean) -> Unit,
    onSetChatNotchIdleSec: (Int) -> Unit,
    onSetChatNotchSide: (ChatNotchSide) -> Unit,
    onSetChatNotchVertical: (ChatNotchVertical) -> Unit,
    onSetTaskCompleteNotify: (Boolean) -> Unit,
    onSetEnterToSend: (Boolean) -> Unit,
    onSetAutoReconnect: (Boolean) -> Unit,
    onSetUsageRefreshSec: (Int) -> Unit,
    onRescanQrClick: () -> Unit,
    onDisconnectClick: () -> Unit,
    onClearImageCache: () -> Unit,
    onSelectUpdateChannel: (UpdateChannel) -> Unit,
    onCheckAppUpdate: () -> Unit,
    onStartAppUpdateInstall: () -> Unit,
) {
    val p = LocalWorkBuddyPalette.current
    val shell = LocalWorkBuddyShell.current
    val prefs = state.preferences

    var advancedExpanded by remember { mutableStateOf(false) }

    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomClearance = maxOf(shell.navBarClearance, navBarBottom) + 24.dp

    val planTierLabel = (
        state.usageSnapshot?.planTier?.displayLabel
            ?: state.usageOverview?.planTier?.displayLabel
            ?: ""
        ).trim()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(p.canvas),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = WorkBuddyRadii.PagePadding,
                top = statusBarTop + 72.dp,
                end = WorkBuddyRadii.PagePadding,
                bottom = bottomClearance,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 1. Desktop Companion Hero Card
            item(key = "companion-hero") {
                CompanionHeroCard(
                    hostName = state.displayServerHost,
                    connected = state.wsConnected,
                    statusLabel = state.statusLabel,
                    planTierLabel = planTierLabel,
                    pluginVersion = state.bridgeStatus?.version ?: "1.2.0",
                    clientVersion = state.appUpdate.buildInfo.versionName,
                    onRescanQr = onRescanQrClick,
                    onDisconnect = onDisconnectClick,
                )
            }

            // 2. Single-row Read-only Delivery Queue & Safety Strip
            item(key = "queue-status-strip") {
                QueueStatusStripCard(
                    connected = state.wsConnected,
                    clientsCount = state.connectedClientsCount,
                    pendingQueueCount = state.pendingQueueCount,
                    waitUntilDesktopIdle = state.waitUntilDesktopIdle,
                    onClick = shell.onOpenQueueSheet,
                )
            }

            // 3. Prominent Dual-Animation Navigation Mode Visual Preview Picker
            item(key = "nav-mode-preview") {
                NavModePreviewCards(
                    currentMode = state.homeNavigationMode,
                    onSelectMode = shell.onSetHomeNavigationMode,
                    onTryNow = shell.onGoToHomeTab,
                )
            }

            // 4. High-Frequency Settings Ceramic Card
            item(key = "high-freq-prefs") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeading("外观与常用偏好")
                    CeramicCard(radius = WorkBuddyRadii.Card) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            StackedSegmentedRow(
                                title = "外观主题",
                                hint = when (prefs.themeMode) {
                                    ThemeMode.LIGHT -> "浅色陶瓷"
                                    ThemeMode.DARK -> "墨石深色"
                                    ThemeMode.SYSTEM -> "跟随系统"
                                },
                                items = ThemeMode.entries.map { WorkBuddySegmentItem(it, it.label) },
                                value = prefs.themeMode,
                                onValueChange = onSetThemeMode,
                            )
                            CardHairline()
                            StackedSegmentedRow(
                                title = "聊天字号",
                                hint = "${prefs.chatFontSize.label} · ${String.format(Locale.US, "%.1f", prefs.chatFontSize.bodySp)}sp",
                                items = ChatFontSize.entries.map { WorkBuddySegmentItem(it, it.label) },
                                value = prefs.chatFontSize,
                                onValueChange = onSetChatFontSize,
                            )
                            CardHairline()
                            PlanBadgeStyleSelector(
                                selected = prefs.planBadgeStyle,
                                onSelect = onSetPlanBadgeStyle,
                            )
                            CardHairline()
                            StackedSegmentedRow(
                                title = "默认发送模式",
                                hint = "历史会话默认目标",
                                items = listOf(
                                    WorkBuddySegmentItem(TargetMode.CONTINUE, "接力续写"),
                                    WorkBuddySegmentItem(TargetMode.CURRENT, "电脑当前"),
                                    WorkBuddySegmentItem(TargetMode.NEW, "新建"),
                                ),
                                value = prefs.defaultTargetMode,
                                onValueChange = onSetDefaultTargetMode,
                            )
                        }
                    }
                }
            }

            // 5. App Version & Multi-Channel OTA Card (LAN / GitHub / Store Compliance)
            item(key = "app-updates-ota") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeading("应用版本与多通道更新")
                    OtaVersionCard(
                        updateState = state.appUpdate,
                        onSelectChannel = onSelectUpdateChannel,
                        onCheckUpdate = onCheckAppUpdate,
                        onStartInstall = onStartAppUpdateInstall,
                    )
                }
            }

            // 6. Smoothly Expandable Advanced Parameters Ceramic Card (all real toggles preserved)
            item(key = "advanced-parameters") {
                val arrowRotation by animateFloatAsState(
                    targetValue = if (advancedExpanded) 180f else 0f,
                    animationSpec = tween(220, easing = WorkBuddyMotion.SpringEasing),
                    label = "adv-arrow-rot",
                )

                CeramicCard(radius = WorkBuddyRadii.Card) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { advancedExpanded = !advancedExpanded }
                                .padding(horizontal = 16.dp, vertical = 15.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(p.muted),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Tune,
                                    contentDescription = null,
                                    tint = p.inkPrimary,
                                    modifier = Modifier.size(17.dp),
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = "进阶参数",
                                    color = p.inkPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "态势胶囊/刘海 · 折叠偏好 · 交互通知 · 重连与缓存",
                                    color = p.inkSecondary,
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Icon(
                                imageVector = Icons.Outlined.KeyboardArrowDown,
                                contentDescription = if (advancedExpanded) "收起进阶参数" else "展开进阶参数",
                                tint = p.inkSecondary,
                                modifier = Modifier
                                    .size(20.dp)
                                    .graphicsLayer { rotationZ = arrowRotation },
                            )
                        }

                        AnimatedVisibility(
                            visible = advancedExpanded,
                            enter = expandVertically(tween(260, easing = WorkBuddyMotion.SpringEasing)) + fadeIn(tween(180)),
                            exit = shrinkVertically(tween(220, easing = WorkBuddyMotion.SpringEasing)) + fadeOut(tween(140)),
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                HorizontalDivider(color = p.hairline, thickness = 1.dp)

                                // --- Group A: Chat Telemetry Capsule / Side Notch ---
                                AdvSubhead("聊天顶栏态势胶囊与侧边刘海")
                                SettingSwitchRow(
                                    title = "显示聊天态势胶囊 / 侧边刘海",
                                    subtitle = "实时显示当前会话上下文占用、首字延迟、生成速率与缓存命中率",
                                    checked = prefs.chatNotchEnabled,
                                    onCheckedChange = onSetChatNotchEnabled,
                                )
                                if (prefs.chatNotchEnabled) {
                                    CardHairline()
                                    SettingSwitchRow(
                                        title = "默认常驻展开",
                                        subtitle = "开启时进入会话即完整显示速率与上下文 %；关闭后默认收起为极窄态",
                                        checked = prefs.chatNotchAlwaysVisible,
                                        onCheckedChange = onSetChatNotchAlwaysVisible,
                                    )
                                    CardHairline()
                                    SettingSwitchRow(
                                        title = "闲置自动淡化收起",
                                        subtitle = "无新输出一段时间后降低透明度或贴边收起，减少阅读干扰",
                                        checked = prefs.chatNotchAutoHide,
                                        onCheckedChange = onSetChatNotchAutoHide,
                                    )
                                    if (prefs.chatNotchAutoHide) {
                                        CardHairline()
                                        StackedSegmentedRow(
                                            title = "闲置收起时长",
                                            hint = "无操作后",
                                            items = listOf(
                                                WorkBuddySegmentItem(5, "5秒"),
                                                WorkBuddySegmentItem(10, "10秒"),
                                                WorkBuddySegmentItem(20, "20秒"),
                                            ),
                                            value = prefs.chatNotchIdleSec,
                                            onValueChange = onSetChatNotchIdleSec,
                                        )
                                    }
                                    CardHairline()
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 13.dp),
                                        verticalArrangement = Arrangement.spacedBy(9.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = "停靠侧边 / 上下位置",
                                                color = p.inkPrimary,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Medium,
                                            )
                                            Text(
                                                text = "兼容侧边刘海偏好",
                                                color = p.inkSecondary,
                                                fontSize = 11.5.sp,
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            WorkBuddySegmentedControl(
                                                items = ChatNotchSide.entries.map { WorkBuddySegmentItem(it, it.label) },
                                                value = prefs.chatNotchSide,
                                                onValueChange = onSetChatNotchSide,
                                                modifier = Modifier.weight(10f),
                                            )
                                            WorkBuddySegmentedControl(
                                                items = ChatNotchVertical.entries.map { WorkBuddySegmentItem(it, it.label) },
                                                value = prefs.chatNotchVertical,
                                                onValueChange = onSetChatNotchVertical,
                                                modifier = Modifier.weight(13f),
                                            )
                                        }
                                    }
                                }

                                // --- Group B: Reading & Folding ---
                                CardHairline()
                                AdvSubhead("阅读折叠偏好")
                                SettingSwitchRow(
                                    title = "默认折叠 AI 思考过程",
                                    subtitle = "保持对话界面整洁，需要时手动展开查看推理过程",
                                    checked = prefs.collapseThinkingByDefault,
                                    onCheckedChange = onSetCollapseThinking,
                                )
                                CardHairline()
                                SettingSwitchRow(
                                    title = "默认折叠工具调用明细",
                                    subtitle = "折叠文件读取、命令执行等步骤列表，优先显示阶段摘要",
                                    checked = prefs.collapseToolsByDefault,
                                    onCheckedChange = onSetCollapseTools,
                                )

                                // --- Group C: Sending & Interaction ---
                                CardHairline()
                                AdvSubhead("发送、通知与交互")
                                SettingSwitchRow(
                                    title = "回车键发送消息",
                                    subtitle = "开启后按输入法回车直接发送；关闭时回车仅换行，需点击发送按钮",
                                    checked = prefs.enterToSend,
                                    onCheckedChange = onSetEnterToSend,
                                )
                                CardHairline()
                                SettingSwitchRow(
                                    title = "任务完成通知弹窗",
                                    subtitle = "电脑端任务执行完成后触发系统顶部横幅通知与应用内浮窗",
                                    checked = prefs.taskCompleteNotifyEnabled,
                                    onCheckedChange = onSetTaskCompleteNotify,
                                )
                                CardHairline()
                                SettingSwitchRow(
                                    title = "消息发送震动反馈",
                                    subtitle = "发送送达或切换关键状态时给予轻触觉反馈",
                                    checked = prefs.hapticFeedbackEnabled,
                                    onCheckedChange = onSetHapticFeedback,
                                )
                                CardHairline()
                                SettingSwitchRow(
                                    title = "聊天页保持屏幕常亮",
                                    subtitle = "盯看长任务输出时不自动息屏",
                                    checked = prefs.keepScreenAwakeInChat,
                                    onCheckedChange = onSetKeepScreenAwake,
                                )

                                // --- Group D: Connection & Maintenance ---
                                CardHairline()
                                AdvSubhead("连接与维护")
                                SettingSwitchRow(
                                    title = "局域网断线自动重连",
                                    subtitle = "切回前台或 Wi-Fi 抖动时自动指数退避恢复 WebSocket",
                                    checked = prefs.autoReconnectEnabled,
                                    onCheckedChange = onSetAutoReconnect,
                                )
                                CardHairline()
                                StackedSegmentedRow(
                                    title = "监控自动刷新频率",
                                    hint = "WebSocket 补充轮询",
                                    items = listOf(
                                        WorkBuddySegmentItem(0, "手动"),
                                        WorkBuddySegmentItem(15, "15秒"),
                                        WorkBuddySegmentItem(30, "30秒"),
                                    ),
                                    value = prefs.usageAutoRefreshSec,
                                    onValueChange = onSetUsageRefreshSec,
                                )
                                CardHairline()
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 13.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = "清理本地图片缓存",
                                            color = p.inkPrimary,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium,
                                        )
                                        Text(
                                            text = "当前已缓存 ${state.imageCacheSizeLabel}",
                                            color = p.inkSecondary,
                                            fontSize = 11.5.sp,
                                            style = TabularNumStyle,
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(p.muted)
                                            .clickable(onClick = onClearImageCache)
                                            .padding(horizontal = 12.dp, vertical = 7.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "清理",
                                            color = p.inkPrimary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            softWrap = false,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Borderless soft-fade centered "伴侣" top header with quick light/dark switch
        WorkBuddyTopFadeHeader(
            bottomFadePadding = 20.dp,
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(Modifier.width(44.dp))
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "伴侣",
                        color = p.inkPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.2).sp,
                    )
                }
                WorkBuddyCircleButton(
                    icon = if (p.isDark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                    contentDescription = if (p.isDark) "切换为浅色陶瓷主题" else "切换为墨石深色主题",
                    onClick = { onSetThemeMode(if (p.isDark) ThemeMode.LIGHT else ThemeMode.DARK) },
                    iconSize = 19.dp,
                )
            }
        }
    }
}

// ==================== Companion Hero Card ====================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CompanionHeroCard(
    hostName: String,
    connected: Boolean,
    statusLabel: String,
    planTierLabel: String,
    pluginVersion: String,
    clientVersion: String,
    onRescanQr: () -> Unit,
    onDisconnect: () -> Unit,
) {
    val p = LocalWorkBuddyPalette.current

    CeramicCard(radius = WorkBuddyRadii.CardLarge) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(13.dp),
            ) {
                WorkBuddyProjectAvatar(
                    size = 50.dp,
                    icon = Icons.Outlined.DesktopWindows,
                    isRunning = connected,
                    dotAtTopRight = false,
                    dotBorderColor = p.surface,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    // FlowRow + Ellipsis prevents narrow-screen (360dp) overflow
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = hostName,
                            color = p.inkPrimary,
                            fontSize = 16.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.2).sp,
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
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = "$planTierLabel 只读",
                                    color = p.inkSecondary,
                                    fontSize = 10.5.sp,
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
                        WorkBuddyEmeraldDot(active = connected, pulse = false, size = 6.5.dp)
                        Text(
                            text = "$statusLabel · 插件 v$pluginVersion · 客户端 v$clientVersion",
                            color = p.inkSecondary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = TabularNumStyle,
                        )
                    }
                }
            }

            Spacer(Modifier.height(13.dp))
            HorizontalDivider(color = p.hairline, thickness = 1.dp)
            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                PillActionButton(
                    icon = Icons.Outlined.QrCodeScanner,
                    label = "重扫配对",
                    backgroundColor = p.btnPrimaryBg,
                    foregroundColor = p.btnPrimaryInk,
                    onClick = onRescanQr,
                    modifier = Modifier.weight(12f),
                )
                PillActionButton(
                    icon = Icons.Outlined.LinkOff,
                    label = "断开",
                    backgroundColor = p.dangerRedSoft,
                    foregroundColor = p.dangerRed,
                    onClick = onDisconnect,
                    modifier = Modifier.weight(9f),
                )
            }
        }
    }
}

@Composable
private fun PillActionButton(
    icon: ImageVector,
    label: String,
    backgroundColor: Color,
    foregroundColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = tween(120, easing = WorkBuddyMotion.SpringEasing),
        label = "pill-action-scale",
    )

    Row(
        modifier = modifier
            .height(38.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
            .background(backgroundColor)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = foregroundColor,
            modifier = Modifier.size(15.5.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            color = foregroundColor,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
        )
    }
}

// ==================== Read-Only Queue Status Strip ====================

@Composable
private fun QueueStatusStripCard(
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
        label = "queue-strip-scale",
    )
    val shape = RoundedCornerShape(16.dp)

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
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            WorkBuddyEmeraldDot(active = connected, pulse = false, size = 7.dp)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "连接与送达队列（只读）",
                    color = p.inkPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "$clientsCount 台客户端在线 · 送达队列 $pendingQueueCount · ${if (waitUntilDesktopIdle) "自动防误注开启" else "自由注入"}",
                    color = p.inkSecondary,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TabularNumStyle,
                )
            }
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = "查看送达队列详情",
                tint = p.inkSecondary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

// ==================== Multi-Channel OTA & Store Compliance Card ====================

@Composable
private fun OtaVersionCard(
    updateState: AppUpdateUiState,
    onSelectChannel: (UpdateChannel) -> Unit,
    onCheckUpdate: () -> Unit,
    onStartInstall: () -> Unit,
) {
    val p = LocalWorkBuddyPalette.current
    val info = updateState.buildInfo
    val isStoreLocked = updateState.isStoreLocked
    val hasRelease = updateState.availableRelease != null

    val actionLabel = when {
        hasRelease && !isStoreLocked -> "立即更新"
        isStoreLocked -> "前往商店"
        else -> "检查更新"
    }
    val onActionClick: () -> Unit = {
        if (hasRelease && !isStoreLocked) onStartInstall() else onCheckUpdate()
    }
    val channelHint = when (updateState.effectiveChannel) {
        UpdateChannel.LAN -> "局域网直连 + SHA-256"
        UpdateChannel.GITHUB -> "GitHub Releases"
        UpdateChannel.STORE -> "应用商店合规分发"
    }

    CeramicCard(radius = WorkBuddyRadii.Card) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(11.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (hasRelease && !isStoreLocked) p.emeraldSoft else p.muted),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.SystemUpdate,
                        contentDescription = null,
                        tint = if (hasRelease && !isStoreLocked) p.emerald else p.inkPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "AgyPocket v${info.versionName} (#${info.versionCode})",
                        color = p.inkPrimary,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TabularNumStyle,
                    )
                    val buildTag = buildString {
                        append(info.primaryAbi)
                        append(" · ")
                        append(updateState.effectiveChannel.label)
                        if (info.buildId.isNotBlank()) {
                            append(" · ")
                            append(info.buildId)
                        }
                    }
                    Text(
                        text = buildTag,
                        color = p.inkSecondary,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TabularNumStyle,
                    )
                }
                if (updateState.isChecking || updateState.isDownloading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = p.emerald,
                    )
                } else {
                    val primaryCta = hasRelease && !isStoreLocked
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (primaryCta) p.btnPrimaryBg else p.muted)
                            .clickable(onClick = onActionClick)
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = actionLabel,
                            color = if (primaryCta) p.btnPrimaryInk else p.inkPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            softWrap = false,
                        )
                    }
                }
            }

            // Store compliance banner (strictly disables in-app APK sideloading)
            if (isStoreLocked) {
                CardHairline()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, top = 10.dp, end = 16.dp, bottom = 12.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(p.warnAmberSoft)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.VerifiedUser,
                        contentDescription = null,
                        tint = p.warnAmber,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = "当前为应用商店分发合规版，已禁用应用内 APK 侧载安装",
                        color = p.warnAmber,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 16.sp,
                    )
                }
            } else {
                // LAN / GitHub update channel selector
                CardHairline()
                StackedSegmentedRow(
                    title = "更新通道",
                    hint = channelHint,
                    items = listOf(
                        WorkBuddySegmentItem(UpdateChannel.LAN, "局域网 LAN"),
                        WorkBuddySegmentItem(UpdateChannel.GITHUB, "GitHub"),
                    ),
                    value = if (updateState.effectiveChannel == UpdateChannel.GITHUB) {
                        UpdateChannel.GITHUB
                    } else {
                        UpdateChannel.LAN
                    },
                    onValueChange = onSelectChannel,
                )
            }

            // Unknown-sources install permission guidance when needed
            if (updateState.needsInstallPermission && !isStoreLocked) {
                CardHairline()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, top = 10.dp, end = 16.dp, bottom = 12.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(p.warnAmberSoft)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "需要授予「安装未知应用」权限后才能唤起系统安装器",
                        color = p.warnAmber,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(p.btnPrimaryBg)
                            .clickable(onClick = onStartInstall)
                            .padding(horizontal = 9.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = "继续安装",
                            color = p.btnPrimaryInk,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            softWrap = false,
                        )
                    }
                }
            }

            // Streaming download progress bar
            if (updateState.isDownloading) {
                CardHairline()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, top = 11.dp, end = 16.dp, bottom = 13.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val barMod = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
                    if (updateState.downloadProgress > 0f) {
                        LinearProgressIndicator(
                            progress = { updateState.downloadProgress },
                            modifier = barMod,
                            color = p.emerald,
                            trackColor = p.muted,
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = barMod,
                            color = p.emerald,
                            trackColor = p.muted,
                        )
                    }
                    Text(
                        text = updateState.statusMessage.ifBlank { "正在流式下载安装包…" },
                        color = p.inkSecondary,
                        fontSize = 11.5.sp,
                        style = TabularNumStyle,
                    )
                }
            } else if (updateState.statusMessage.isNotBlank() || !updateState.errorMessage.isNullOrBlank()) {
                CardHairline()
                val hasError = !updateState.errorMessage.isNullOrBlank()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, top = 10.dp, end = 16.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = updateState.errorMessage ?: updateState.statusMessage,
                        color = if (hasError) p.dangerRed else p.inkSecondary,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        modifier = Modifier.weight(1f),
                    )
                    if (hasRelease && !updateState.isChecking) {
                        Text(
                            text = "重新检查",
                            color = p.linkBlue,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            softWrap = false,
                            modifier = Modifier
                                .clickable(onClick = onCheckUpdate)
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                        )
                    }
                }
            }
        }
    }
}

// ==================== 4-Style Plan Badge Selector ====================

@Composable
private fun PlanBadgeStyleSelector(
    selected: PlanBadgeStyle,
    onSelect: (PlanBadgeStyle) -> Unit,
) {
    val p = LocalWorkBuddyPalette.current
    val rows = PlanBadgeStyle.entries.chunked(2)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, top = 13.dp, end = 16.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "套餐徽章样式（只读）",
                color = p.inkPrimary,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = "监控页顶部 · 桌面同步",
                color = p.inkSecondary,
                fontSize = 11.5.sp,
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            rows.forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rowItems.forEach { style ->
                        val isSel = style == selected
                        val swatchColors = when (style) {
                            PlanBadgeStyle.PRISM -> listOf(Color(0xFF2563EB), Color(0xFF7C3AED), Color(0xFFEC4899), Color(0xFFF59E0B))
                            PlanBadgeStyle.AURORA -> listOf(Color(0xFF0D9488), Color(0xFF0EA5E9), Color(0xFF3B82F6), Color(0xFF8B5CF6))
                            PlanBadgeStyle.GOLD -> listOf(Color(0xFFB45309), Color(0xFFEA580C), Color(0xFFDB2777), Color(0xFFD97706))
                            PlanBadgeStyle.CUTOUT -> listOf(Color(0xFF2563EB), Color(0xFF9333EA), Color(0xFFEC4899), Color(0xFFF59E0B))
                        }
                        val swatchBrush = Brush.horizontalGradient(swatchColors)
                        val tileBg by animateColorAsState(
                            targetValue = if (isSel) p.surface else p.canvas,
                            animationSpec = tween(180),
                            label = "badge-tile-bg",
                        )
                        val tileBorder by animateColorAsState(
                            targetValue = if (isSel) p.inkPrimary else p.subtleBorder,
                            animationSpec = tween(180),
                            label = "badge-tile-border",
                        )
                        val tileShape = RoundedCornerShape(13.dp)

                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(tileShape)
                                .background(tileBg)
                                .border(if (isSel) 1.6.dp else 1.dp, tileBorder, tileShape)
                                .clickable { onSelect(style) }
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (style == PlanBadgeStyle.CUTOUT) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 24.dp, height = 16.dp)
                                        .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
                                        .background(p.muted),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "✦",
                                        style = TextStyle(
                                            brush = swatchBrush,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                    )
                                }
                            } else {
                                Surface(
                                    modifier = Modifier.size(width = 24.dp, height = 16.dp),
                                    shape = RoundedCornerShape(WorkBuddyRadii.Pill),
                                    color = p.surface,
                                    border = BorderStroke(1.3.dp, swatchBrush),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Box(
                                            modifier = Modifier
                                                .size(width = 12.dp, height = 4.dp)
                                                .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
                                                .background(swatchBrush),
                                        )
                                    }
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(1.dp),
                            ) {
                                Text(
                                    text = style.label,
                                    color = if (isSel) p.inkPrimary else p.inkSecondary,
                                    fontSize = 12.5.sp,
                                    fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = style.subtitle,
                                    color = p.inkTertiary,
                                    fontSize = 10.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (isSel) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "已选中",
                                    tint = p.emerald,
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==================== Shared Ceramic Settings Primitives ====================

@Composable
private fun CeramicCard(
    radius: Dp,
    content: @Composable () -> Unit,
) {
    val p = LocalWorkBuddyPalette.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(radius),
        color = p.surface,
        border = if (p.isDark) BorderStroke(1.dp, p.cardBorderColor) else null,
        shadowElevation = if (p.isDark) 0.dp else 1.5.dp,
        content = content,
    )
}

@Composable
private fun SectionHeading(text: String) {
    val p = LocalWorkBuddyPalette.current
    Text(
        text = text,
        color = p.inkSecondary,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.2.sp,
        modifier = Modifier.padding(horizontal = 6.dp),
    )
}

@Composable
private fun AdvSubhead(text: String) {
    val p = LocalWorkBuddyPalette.current
    Text(
        text = text,
        color = p.inkTertiary,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.4.sp,
        modifier = Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 4.dp),
    )
}

@Composable
private fun CardHairline() {
    val p = LocalWorkBuddyPalette.current
    HorizontalDivider(
        color = p.hairline,
        thickness = 1.dp,
        modifier = Modifier.padding(horizontal = 16.dp),
    )
}

@Composable
private fun <T> StackedSegmentedRow(
    title: String,
    hint: String,
    items: List<WorkBuddySegmentItem<T>>,
    value: T,
    onValueChange: (T) -> Unit,
) {
    val p = LocalWorkBuddyPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, top = 13.dp, end = 16.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                color = p.inkPrimary,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = hint,
                color = p.inkSecondary,
                fontSize = 11.5.sp,
                maxLines = 1,
                softWrap = false,
                style = TabularNumStyle,
            )
        }
        WorkBuddySegmentedControl(
            items = items,
            value = value,
            onValueChange = onValueChange,
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val p = LocalWorkBuddyPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                color = p.inkPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = subtitle,
                color = p.inkSecondary,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = p.emerald,
                checkedBorderColor = Color.Transparent,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = p.mutedStrong,
                uncheckedBorderColor = Color.Transparent,
            ),
        )
    }
}
