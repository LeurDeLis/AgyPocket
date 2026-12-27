package com.example.agypocket.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.agypocket.data.voice.VoiceClientUiState
import com.example.agypocket.ui.components.TopBarActionButton
import com.example.agypocket.ui.theme.AgyPocketThemeTokens
import com.example.agypocket.ui.theme.MonoSmallStyle

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VoiceControlSheet(
    voiceState: VoiceClientUiState,
    onDismiss: () -> Unit,
    onTestPipeline: () -> Unit,
    onSendViaVoiceRoute: () -> Unit,
) {
    val c = AgyPocketThemeTokens.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val logScrollState = rememberScrollState()

    LaunchedEffect(voiceState.logs.size) {
        logScrollState.animateScrollTo(logScrollState.maxValue)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = c.surface,
        contentColor = c.textPrimary,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 4.dp)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(c.borderStrong),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 12.dp, top = 4.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "语音实时控制接口",
                    color = c.textPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                TopBarActionButton(
                    icon = Icons.Outlined.Close,
                    contentDescription = "关闭",
                    onClick = onDismiss,
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                InfoSectionCard(title = "当前输入模式：手机输入法语音听写") {
                    Text(
                        text = "直接使用系统键盘听写，零模型开销。客户端已预置 agypocket.voice.v1 全双工信令与 PCM16 16kHz 扩展接口，后续可直接接入实时语音模型操控电脑。",
                        color = c.textSecondary,
                        fontSize = 13.5.sp,
                        lineHeight = 20.sp,
                    )
                }

                InfoSectionCard(title = "已注册服务端适配器") {
                    val caps = voiceState.capabilities
                    if (caps == null) {
                        Text(
                            text = "连接电脑端后自动加载能力清单",
                            color = c.textSecondary,
                            fontSize = 13.sp,
                        )
                    } else {
                        Text(
                            text = "协议 ${caps.protocolVersion}",
                            style = MonoSmallStyle,
                            color = c.textMuted,
                        )
                        caps.providers.forEach { adapter ->
                            HorizontalDivider(
                                color = c.border,
                                thickness = 0.5.dp,
                                modifier = Modifier.padding(vertical = 4.dp),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = adapter.displayName,
                                        color = c.textPrimary,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Text(
                                        text = adapter.id,
                                        style = MonoSmallStyle,
                                        color = c.textMuted,
                                    )
                                }

                                val badgeColor = when (adapter.status) {
                                    "active" -> c.statusOk
                                    "reserved" -> c.accent
                                    else -> c.textSecondary
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(badgeColor.copy(alpha = 0.12f))
                                        .padding(horizontal = 8.dp, vertical = 3.dp),
                                ) {
                                    Text(
                                        text = adapter.status,
                                        color = badgeColor,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                            }
                        }
                    }
                }

                InfoSectionCard(title = "预留信令联调") {
                    Text(
                        text = "测试会话握手、PCM16 探测帧上行、Barge-in 语音打断与会话关闭全链路。",
                        color = c.textSecondary,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 4.dp),
                    ) {
                        Button(
                            onClick = onTestPipeline,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = c.btnPrimaryBg,
                                contentColor = c.btnPrimaryFg,
                            ),
                            modifier = Modifier.height(38.dp),
                        ) {
                            Text("测试预留语音信令", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        }
                        Button(
                            onClick = onSendViaVoiceRoute,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = c.surfaceRaised,
                                contentColor = c.textPrimary,
                            ),
                            modifier = Modifier.height(38.dp),
                        ) {
                            Text("经语音路由发送当前输入", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 96.dp, max = 160.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.codeBg)
                        .verticalScroll(logScrollState)
                        .padding(14.dp),
                ) {
                    Text(
                        text = voiceState.logs.joinToString("\n"),
                        style = MonoSmallStyle,
                        color = c.codeText,
                        lineHeight = 18.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun InfoSectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    val c = AgyPocketThemeTokens.colors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = c.surfaceSubtle,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = title,
                color = c.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
            content()
        }
    }
}
