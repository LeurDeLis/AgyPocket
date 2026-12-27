package com.example.agypocket.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.agypocket.data.model.ChatFontSize
import com.example.agypocket.data.model.ChatNotchSide
import com.example.agypocket.data.model.ChatNotchVertical
import com.example.agypocket.data.model.TargetMode
import com.example.agypocket.data.model.ThemeMode
import com.example.agypocket.ui.components.StatusDot
import com.example.agypocket.ui.components.StatusTone
import com.example.agypocket.ui.state.AgyPocketUiState
import com.example.agypocket.ui.theme.AgyPocketThemeTokens
import com.example.agypocket.ui.theme.MonoSmallStyle

private data class VoiceProviderOption(
    val id: String,
    val label: String,
    val defaultEndpoint: String,
    val defaultModel: String,
)

private val VoiceProviders = listOf(
    VoiceProviderOption("ime_dictation", "输入法听写", "", ""),
    VoiceProviderOption(
        "gemini_live",
        "Gemini Live",
        "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent",
        "gemini-2.5-flash-native-audio-preview",
    ),
    VoiceProviderOption(
        "openai_realtime",
        "OpenAI Realtime",
        "wss://api.openai.com/v1/realtime",
        "gpt-4o-realtime-preview",
    ),
    VoiceProviderOption("custom", "自定义端点", "", ""),
)

private val VoiceModes = listOf(
    "ime_dictation" to "输入法听写",
    "ptt_audio" to "按键说话",
    "duplex_realtime" to "全双工对话",
    "computer_control" to "语音控电脑",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: AgyPocketUiState,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetChatFontSize: (ChatFontSize) -> Unit,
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
    onSetVoiceBargeIn: (Boolean) -> Unit,
    onSetVoiceAutoTts: (Boolean) -> Unit,
    onRescanQrClick: () -> Unit,
    onDisconnectClick: () -> Unit,
    onClearImageCache: () -> Unit,
) {
    val c = AgyPocketThemeTokens.colors
    val prefs = state.preferences
    val cfg = state.voiceConfig

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "设置",
                color = c.textPrimary,
                fontSize = 23.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.3).sp,
            )
            Text(
                text = "v${state.bridgeStatus?.version ?: "0.1.0"}",
                style = MonoSmallStyle,
                color = c.textMuted,
            )
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 108.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Group 1: Compact Mobile Voice Toggle Controls (all API config lives in Desktop Side Panel)
            item(key = "voice-control-center") {
                val providerName = VoiceProviders.find { it.id == cfg.provider }?.label ?: cfg.provider
                val callReady = state.voiceCallReady
                SettingsGroupCard(title = "语音通话开关（API 在电脑侧边栏配置）") {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (callReady) c.accentSoft else c.surfaceRaised),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.GraphicEq,
                                        contentDescription = null,
                                        tint = if (callReady) c.accent else c.textMuted,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = if (callReady) "语音通话已激活" else "语音通话未启用",
                                        color = c.textPrimary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = if (callReady) {
                                            val parts = buildList {
                                                if (cfg.provider != "ime_dictation") add(providerName)
                                                if (cfg.computerControlEnabled) add("电脑控制")
                                            }.joinToString(" · ")
                                            "电脑端已配置：$parts"
                                        } else {
                                            "请在电脑端 AgyPocket 侧边栏配置语音 API 或开启电脑控制"
                                        },
                                        color = c.textMuted,
                                        fontSize = 11.5.sp,
                                    )
                                }
                            }
                            StatusDot(
                                tone = if (callReady) StatusTone.OK else StatusTone.MUTED,
                                size = 8.dp,
                            )
                        }
                        HorizontalDivider(color = c.border, thickness = 0.6.dp, modifier = Modifier.padding(start = 16.dp))
                        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                            SettingSwitchRow(
                                title = "语音打断（Barge-in）",
                                subtitle = "说话时自动打断当前语音播报",
                                checked = cfg.bargeInEnabled,
                                onCheckedChange = onSetVoiceBargeIn,
                            )
                        }
                        HorizontalDivider(color = c.border, thickness = 0.6.dp, modifier = Modifier.padding(start = 16.dp))
                        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                            SettingSwitchRow(
                                title = "回复自动语音播报（TTS）",
                                subtitle = "接入实时语音适配器后自动朗读摘要",
                                checked = cfg.autoTts,
                                onCheckedChange = onSetVoiceAutoTts,
                            )
                        }
                    }
                }
            }

            // Group 2: Connected Desktop Bridge Card
            item(key = "desktop-connection") {
                SettingsGroupCard(title = "已连接电脑桥接") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                StatusDot(tone = state.statusTone, size = 7.dp)
                                Text(
                                    text = state.statusLabel,
                                    color = c.textPrimary,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Text(
                                text = state.displayServerHost,
                                style = MonoSmallStyle,
                                color = c.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(c.surfaceRaised)
                                    .clickable(onClick = onRescanQrClick)
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.QrCodeScanner,
                                    contentDescription = "重新扫码",
                                    tint = c.textPrimary,
                                    modifier = Modifier.size(15.dp),
                                )
                                Text("重扫", color = c.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(c.statusErr.copy(alpha = if (c.isDark) 0.16f else 0.10f))
                                    .clickable(onClick = onDisconnectClick)
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                            ) {
                                Text("断开", color = c.statusErr, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
            }

            // Group 3: Appearance & Reading
            item(key = "appearance-reading") {
                SettingsGroupCard(title = "外观与阅读偏好") {
                    Column {
                        SegmentedRow(
                            title = "界面主题",
                            options = ThemeMode.entries.map { it to it.label },
                            selected = prefs.themeMode,
                            onSelect = onSetThemeMode,
                        )
                        HorizontalDivider(color = c.border, thickness = 0.6.dp, modifier = Modifier.padding(start = 16.dp))
                        SegmentedRow(
                            title = "聊天字号",
                            options = ChatFontSize.entries.map { it to it.label },
                            selected = prefs.chatFontSize,
                            onSelect = onSetChatFontSize,
                        )
                        HorizontalDivider(color = c.border, thickness = 0.6.dp, modifier = Modifier.padding(start = 16.dp))
                        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                            SettingSwitchRow(
                                title = "默认折叠 AI 思考过程",
                                subtitle = "保持对话界面整洁，需要时手动展开",
                                checked = prefs.collapseThinkingByDefault,
                                onCheckedChange = onSetCollapseThinking,
                            )
                        }
                        HorizontalDivider(color = c.border, thickness = 0.6.dp, modifier = Modifier.padding(start = 16.dp))
                        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                            SettingSwitchRow(
                                title = "默认折叠工具调用明细",
                                subtitle = "折叠文件读取、命令执行等步骤列表",
                                checked = prefs.collapseToolsByDefault,
                                onCheckedChange = onSetCollapseTools,
                            )
                        }
                    }
                }
            }

            // Group 3.5: Chat Telemetry Side Notch
            item(key = "chat-side-notch") {
                SettingsGroupCard(title = "聊天侧边数据刘海") {
                    Column {
                        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                            SettingSwitchRow(
                                title = "显示聊天侧边刘海",
                                subtitle = "实时显示当前会话上下文占用、首字延迟、生成速率与缓存命中率",
                                checked = prefs.chatNotchEnabled,
                                onCheckedChange = onSetChatNotchEnabled,
                            )
                        }
                        if (prefs.chatNotchEnabled) {
                            HorizontalDivider(color = c.border, thickness = 0.6.dp, modifier = Modifier.padding(start = 16.dp))
                            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                                SettingSwitchRow(
                                    title = "默认常驻展开",
                                    subtitle = "开启时在聊天侧边始终展开主题自适应灵动刘海；关闭后默认收起为极窄边耳",
                                    checked = prefs.chatNotchAlwaysVisible,
                                    onCheckedChange = onSetChatNotchAlwaysVisible,
                                )
                            }
                            HorizontalDivider(color = c.border, thickness = 0.6.dp, modifier = Modifier.padding(start = 16.dp))
                            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                                SettingSwitchRow(
                                    title = "闲置自动淡化收起",
                                    subtitle = "无操作一段时间后降低透明度并缩小尺寸隐藏数据贴边收起",
                                    checked = prefs.chatNotchAutoHide,
                                    onCheckedChange = onSetChatNotchAutoHide,
                                )
                            }
                            if (prefs.chatNotchAutoHide) {
                                HorizontalDivider(color = c.border, thickness = 0.6.dp, modifier = Modifier.padding(start = 16.dp))
                                SegmentedRow(
                                    title = "闲置收起时长",
                                    options = listOf(5 to "5秒", 10 to "10秒", 20 to "20秒"),
                                    selected = prefs.chatNotchIdleSec,
                                    onSelect = onSetChatNotchIdleSec,
                                )
                            }
                            HorizontalDivider(color = c.border, thickness = 0.6.dp, modifier = Modifier.padding(start = 16.dp))
                            SegmentedRow(
                                title = "停靠侧边",
                                options = ChatNotchSide.entries.map { it to it.label },
                                selected = prefs.chatNotchSide,
                                onSelect = onSetChatNotchSide,
                            )
                            HorizontalDivider(color = c.border, thickness = 0.6.dp, modifier = Modifier.padding(start = 16.dp))
                            SegmentedRow(
                                title = "上下位置",
                                options = ChatNotchVertical.entries.map { it to it.label },
                                selected = prefs.chatNotchVertical,
                                onSelect = onSetChatNotchVertical,
                            )
                        }
                    }
                }
            }

            // Group 4: Sending & Interaction
            item(key = "sending-interaction") {
                SettingsGroupCard(title = "发送与交互开关") {
                    Column {
                        SegmentedRow(
                            title = "默认发送目标",
                            options = listOf(
                                TargetMode.CONTINUE to "续写",
                                TargetMode.CURRENT to "桌面当前",
                                TargetMode.NEW to "新建",
                            ),
                            selected = prefs.defaultTargetMode,
                            onSelect = onSetDefaultTargetMode,
                        )
                        HorizontalDivider(color = c.border, thickness = 0.6.dp, modifier = Modifier.padding(start = 16.dp))
                        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                            SettingSwitchRow(
                                title = "回车键发送消息",
                                subtitle = "开启后按输入法回车直接发送；关闭时回车仅换行，需点击发送按钮",
                                checked = prefs.enterToSend,
                                onCheckedChange = onSetEnterToSend,
                            )
                        }
                        HorizontalDivider(color = c.border, thickness = 0.6.dp, modifier = Modifier.padding(start = 16.dp))
                        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                            SettingSwitchRow(
                                title = "任务完成通知弹窗",
                                subtitle = "电脑端任务执行完成后触发系统顶部横幅通知与应用内弹窗",
                                checked = prefs.taskCompleteNotifyEnabled,
                                onCheckedChange = onSetTaskCompleteNotify,
                            )
                        }
                        HorizontalDivider(color = c.border, thickness = 0.6.dp, modifier = Modifier.padding(start = 16.dp))
                        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                            SettingSwitchRow(
                                title = "消息发送震动反馈",
                                subtitle = "发送或切换状态时给予轻触觉反馈",
                                checked = prefs.hapticFeedbackEnabled,
                                onCheckedChange = onSetHapticFeedback,
                            )
                        }
                        HorizontalDivider(color = c.border, thickness = 0.6.dp, modifier = Modifier.padding(start = 16.dp))
                        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                            SettingSwitchRow(
                                title = "聊天页保持屏幕常亮",
                                subtitle = "盯长任务输出时不自动息屏",
                                checked = prefs.keepScreenAwakeInChat,
                                onCheckedChange = onSetKeepScreenAwake,
                            )
                        }
                    }
                }
            }

            // Group 5: Connection & Maintenance
            item(key = "connection-maintenance") {
                SettingsGroupCard(title = "连接与维护") {
                    Column {
                        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                            SettingSwitchRow(
                                title = "局域网断线自动重连",
                                subtitle = "切回前台或 Wi-Fi 抖动时自动恢复 WebSocket",
                                checked = prefs.autoReconnectEnabled,
                                onCheckedChange = onSetAutoReconnect,
                            )
                        }
                        HorizontalDivider(color = c.border, thickness = 0.6.dp, modifier = Modifier.padding(start = 16.dp))
                        SegmentedRow(
                            title = "监控自动刷新",
                            options = listOf(0 to "手动", 15 to "15秒", 30 to "30秒"),
                            selected = prefs.usageAutoRefreshSec,
                            onSelect = onSetUsageRefreshSec,
                        )
                        HorizontalDivider(color = c.border, thickness = 0.6.dp, modifier = Modifier.padding(start = 16.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onClearImageCache)
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = null,
                                    tint = c.textSecondary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "清理本地图片缓存",
                                    color = c.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                            Text(
                                text = state.imageCacheSizeLabel,
                                style = MonoSmallStyle,
                                color = c.textMuted,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsGroupCard(
    title: String,
    content: @Composable () -> Unit,
) {
    val c = AgyPocketThemeTokens.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            color = c.textSecondary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = c.surface,
            shadowElevation = if (c.isDark) 0.dp else 1.5.dp,
            border = if (c.isDark) BorderStroke(1.dp, c.border) else null,
            content = content,
        )
    }
}

@Composable
private fun <T> SegmentedRow(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    val c = AgyPocketThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            color = c.textPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
        )
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(c.surfaceRaised)
                .padding(2.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            options.forEach { (value, label) ->
                val isSel = value == selected
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isSel) c.surface else Color.Transparent)
                        .clickable { onSelect(value) }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = label,
                        color = if (isSel) c.textPrimary else c.textMuted,
                        fontSize = 12.sp,
                        fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Medium,
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val c = AgyPocketThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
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
                color = c.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = subtitle,
                color = c.textMuted,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = c.accent,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = c.borderStrong,
                uncheckedBorderColor = Color.Transparent,
            ),
        )
    }
}

@Composable
private fun SettingsInputField(
    label: String?,
    value: String,
    placeholder: String,
    isPassword: Boolean = false,
    onValueChange: (String) -> Unit,
) {
    val c = AgyPocketThemeTokens.colors
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        if (!label.isNullOrBlank()) {
            Text(label, color = c.textSecondary, fontSize = 12.sp)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(11.dp))
                .background(c.surfaceRaised)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    color = c.textMuted,
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
                textStyle = TextStyle(
                    color = c.textPrimary,
                    fontSize = 13.sp,
                ),
                cursorBrush = SolidColor(c.accent),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
