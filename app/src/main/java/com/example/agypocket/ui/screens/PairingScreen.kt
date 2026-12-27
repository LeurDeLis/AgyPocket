package com.example.agypocket.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lan
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.agypocket.ui.components.BrandMark
import com.example.agypocket.ui.components.ThemeToggleButton
import com.example.agypocket.ui.theme.AgyPocketThemeTokens

@Composable
fun PairingScreen(
    isDarkTheme: Boolean,
    serverInput: String,
    pinInput: String,
    errorMessage: String,
    isPairing: Boolean,
    onToggleTheme: () -> Unit,
    onServerInputChange: (String) -> Unit,
    onPinInputChange: (String) -> Unit,
    onScanQrClick: () -> Unit,
    onSubmitClick: () -> Unit,
) {
    val c = AgyPocketThemeTokens.colors

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg),
    ) {
        // Subtle top-right theme toggle
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            ThemeToggleButton(isDarkTheme = isDarkTheme, onToggle = onToggleTheme)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Open Hero Brand Header
            BrandMark(size = 52.dp)
            Spacer(Modifier.height(16.dp))
            Text(
                text = "AgyPocket",
                color = c.textPrimary,
                fontSize = 24.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.3).sp,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "扫码或输入配对码，连接电脑端 Antigravity",
                color = c.textSecondary,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(28.dp))

            // Elevated Clean Pairing Card (16dp radius, whisper shadow on Light mode)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 380.dp),
                shape = RoundedCornerShape(16.dp),
                color = c.surface,
                shadowElevation = if (c.isDark) 0.dp else 2.dp,
                border = if (c.isDark) BorderStroke(1.dp, c.border) else null,
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    // Hero Primary CTA: QR Scan
                    Button(
                        onClick = onScanQrClick,
                        enabled = !isPairing,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = c.btnPrimaryBg,
                            contentColor = c.btnPrimaryFg,
                            disabledContainerColor = c.btnPrimaryBg.copy(alpha = 0.45f),
                            disabledContentColor = c.btnPrimaryFg.copy(alpha = 0.7f),
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.QrCodeScanner,
                            contentDescription = null,
                            modifier = Modifier.size(19.dp),
                        )
                        Spacer(Modifier.size(8.dp))
                        Text(
                            text = "扫码一键连接",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        HorizontalDivider(modifier = Modifier.weight(1f), color = c.border, thickness = 0.8.dp)
                        Text(
                            text = "或手动配对",
                            color = c.textMuted,
                            fontSize = 12.sp,
                        )
                        HorizontalDivider(modifier = Modifier.weight(1f), color = c.border, thickness = 0.8.dp)
                    }

                    // Tonal borderless server address field
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "电脑端局域网地址",
                            color = c.textSecondary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(c.surfaceRaised)
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Lan,
                                contentDescription = null,
                                tint = c.textMuted,
                                modifier = Modifier.size(18.dp),
                            )
                            Box(modifier = Modifier.weight(1f)) {
                                if (serverInput.isEmpty()) {
                                    Text(
                                        text = "192.168.x.x:18765",
                                        color = c.textMuted,
                                        fontSize = 14.sp,
                                        fontFamily = FontFamily.Monospace,
                                    )
                                }
                                BasicTextField(
                                    value = serverInput,
                                    onValueChange = onServerInputChange,
                                    singleLine = true,
                                    textStyle = TextStyle(
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 14.sp,
                                        color = c.textPrimary,
                                    ),
                                    cursorBrush = SolidColor(c.accent),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Uri,
                                        imeAction = ImeAction.Next,
                                    ),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }

                    // Tonal borderless 6-digit PIN field
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "6 位配对码",
                            color = c.textSecondary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(c.surfaceRaised)
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (pinInput.isEmpty()) {
                                Text(
                                    text = "000000",
                                    color = c.textMuted.copy(alpha = 0.65f),
                                    fontSize = 22.sp,
                                    fontFamily = FontFamily.Monospace,
                                    letterSpacing = 8.sp,
                                    textAlign = TextAlign.Center,
                                )
                            }
                            BasicTextField(
                                value = pinInput,
                                onValueChange = onPinInputChange,
                                singleLine = true,
                                textStyle = TextStyle(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 8.sp,
                                    textAlign = TextAlign.Center,
                                    color = c.textPrimary,
                                    fontFeatureSettings = "tnum",
                                ),
                                cursorBrush = SolidColor(c.accent),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Number,
                                    imeAction = ImeAction.Done,
                                ),
                                keyboardActions = KeyboardActions(onDone = { onSubmitClick() }),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    if (errorMessage.isNotBlank()) {
                        Text(
                            text = errorMessage,
                            color = c.statusErr,
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp,
                        )
                    }

                    Button(
                        onClick = onSubmitClick,
                        enabled = !isPairing,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = c.surfaceRaised,
                            contentColor = c.textPrimary,
                            disabledContainerColor = c.surfaceRaised.copy(alpha = 0.6f),
                            disabledContentColor = c.textMuted,
                        ),
                    ) {
                        if (isPairing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = c.textPrimary,
                            )
                            Spacer(Modifier.size(8.dp))
                            Text("正在连接…", fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
                        } else {
                            Text("连接电脑端", fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
    }
}
