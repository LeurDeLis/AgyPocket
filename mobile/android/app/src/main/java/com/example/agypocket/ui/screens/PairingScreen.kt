package com.example.agypocket.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Lan
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.agypocket.ui.components.WorkBuddyCircleButton
import com.example.agypocket.ui.theme.LocalWorkBuddyPalette
import com.example.agypocket.ui.theme.TabularNumStyle
import com.example.agypocket.ui.theme.WorkBuddyMotion
import com.example.agypocket.ui.theme.WorkBuddyRadii

/**
 * Pure WorkBuddy Ceramic LAN Pairing Screen.
 * Preserves the exact MainActivity.kt invocation signature and all QR / manual LAN pairing,
 * 6-digit ceramic PIN slot input, error banner, loading state, and private-LAN security copy.
 */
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
    val p = LocalWorkBuddyPalette.current
    val pinFocusRequester = remember { FocusRequester() }
    var serverFocused by remember { mutableStateOf(false) }
    var pinFocused by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(p.canvas),
    ) {
        // Main centered scrollable pairing content
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, top = 52.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 380.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Hero minimalist line-art companion emblem (desktop + phone + emerald dot)
                val emblemShape = RoundedCornerShape(22.dp)
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .shadow(
                            elevation = if (p.isDark) 10.dp else 8.dp,
                            shape = emblemShape,
                            ambientColor = p.ambientShadowColor,
                            spotColor = p.spotShadowColor,
                        )
                        .clip(emblemShape)
                        .background(p.surface)
                        .then(
                            if (p.isDark) {
                                Modifier.border(1.dp, p.subtleBorder, emblemShape)
                            } else {
                                Modifier
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    CompanionEmblem(
                        ink = p.inkPrimary,
                        surface = p.surface,
                        emerald = p.emerald,
                        modifier = Modifier.size(36.dp),
                    )
                }

                Spacer(Modifier.height(14.dp))

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
                        .background(p.muted)
                        .padding(horizontal = 9.dp, vertical = 2.5.dp),
                ) {
                    Text(
                        text = "AgyPocket",
                        color = p.inkSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.4.sp,
                    )
                }

                Spacer(Modifier.height(8.dp))

                Text(
                    text = "掌上反重力",
                    color = p.inkPrimary,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp,
                )

                Spacer(Modifier.height(6.dp))

                Text(
                    text = "桌面 Antigravity 局域网伴侣 · 扫码或输入 6 位配对码直连",
                    color = p.inkSecondary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    textAlign = TextAlign.Center,
                )

                Spacer(Modifier.height(24.dp))

                // Primary pure ink-black large pill: "扫码一键配对"
                PrimaryScanPillButton(
                    enabled = !isPairing,
                    onClick = onScanQrClick,
                )

                Spacer(Modifier.height(18.dp))

                // Ceramic white manual pairing card
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(WorkBuddyRadii.CardLarge),
                    color = p.surface,
                    border = if (p.isDark) BorderStroke(1.dp, p.cardBorderColor) else null,
                    shadowElevation = if (p.isDark) 0.dp else 2.dp,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, top = 18.dp, end = 18.dp, bottom = 16.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            HorizontalDivider(
                                modifier = Modifier.weight(1f),
                                color = p.hairline,
                                thickness = 1.dp,
                            )
                            Text(
                                text = "或手动局域网配对",
                                color = p.inkTertiary,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 10.dp),
                            )
                            HorizontalDivider(
                                modifier = Modifier.weight(1f),
                                color = p.hairline,
                                thickness = 1.dp,
                            )
                        }

                        Spacer(Modifier.height(14.dp))

                        // LAN Address Field
                        Text(
                            text = "局域网桥接地址（仅私网段）",
                            color = p.inkSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(6.dp))

                        val serverBorderColor by animateColorAsState(
                            targetValue = if (serverFocused) p.inkPrimary else p.hairline,
                            animationSpec = tween(180),
                            label = "server-border-color",
                        )
                        val serverBorderWidth by animateDpAsState(
                            targetValue = if (serverFocused) 1.3.dp else 1.dp,
                            animationSpec = tween(180),
                            label = "server-border-w",
                        )
                        val fieldShape = RoundedCornerShape(WorkBuddyRadii.Input)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .clip(fieldShape)
                                .background(p.canvas)
                                .border(serverBorderWidth, serverBorderColor, fieldShape)
                                .padding(horizontal = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(9.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Lan,
                                contentDescription = null,
                                tint = p.inkTertiary,
                                modifier = Modifier.size(18.dp),
                            )
                            Box(modifier = Modifier.weight(1f)) {
                                if (serverInput.isEmpty()) {
                                    Text(
                                        text = "192.168.x.x:18765",
                                        color = p.inkTertiary,
                                        fontSize = 14.sp,
                                        fontFamily = FontFamily.Monospace,
                                    )
                                }
                                BasicTextField(
                                    value = serverInput,
                                    onValueChange = onServerInputChange,
                                    enabled = !isPairing,
                                    singleLine = true,
                                    textStyle = TextStyle(
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 14.sp,
                                        color = p.inkPrimary,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    cursorBrush = SolidColor(p.emerald),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Uri,
                                        imeAction = ImeAction.Next,
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onNext = { pinFocusRequester.requestFocus() },
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .onFocusChanged { serverFocused = it.isFocused },
                                )
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        // 6-Digit Ceramic PIN Slots
                        Text(
                            text = "6 位配对码",
                            color = p.inkSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(6.dp))

                        SixSlotPinInput(
                            value = pinInput,
                            enabled = !isPairing,
                            focused = pinFocused,
                            focusRequester = pinFocusRequester,
                            onFocusChanged = { pinFocused = it },
                            onValueChange = onPinInputChange,
                            onSubmit = onSubmitClick,
                        )

                        // Error banner
                        if (errorMessage.isNotBlank()) {
                            Spacer(Modifier.height(12.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(p.dangerRedSoft)
                                    .padding(horizontal = 11.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ErrorOutline,
                                    contentDescription = null,
                                    tint = p.dangerRed,
                                    modifier = Modifier
                                        .padding(top = 1.dp)
                                        .size(15.dp),
                                )
                                Text(
                                    text = errorMessage,
                                    color = p.dangerRed,
                                    fontSize = 12.sp,
                                    lineHeight = 17.sp,
                                )
                            }
                        }

                        Spacer(Modifier.height(15.dp))

                        // Manual Connect Button
                        val submitShape = RoundedCornerShape(WorkBuddyRadii.Input)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(45.dp)
                                .clip(submitShape)
                                .background(p.muted)
                                .clickable(enabled = !isPairing, onClick = onSubmitClick),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isPairing) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = p.inkPrimary,
                                    )
                                    Text(
                                        text = "正在连接电脑端…",
                                        color = p.inkPrimary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            } else {
                                Text(
                                    text = "使用配对码连接",
                                    color = p.inkPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(22.dp))

                // Private-LAN isolation security footnote
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = p.inkTertiary,
                        modifier = Modifier.size(13.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "私网段严格隔离 · 零云端中转 · 单 IP 8 次/分限流",
                        color = p.inkTertiary,
                        fontSize = 11.5.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }

        // Top-right floating ceramic light/dark toggle circle button
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 10.dp, end = 16.dp),
        ) {
            WorkBuddyCircleButton(
                icon = if (isDarkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                contentDescription = if (isDarkTheme) "切换为浅色主题" else "切换为深色主题",
                onClick = onToggleTheme,
                size = 40.dp,
                iconSize = 18.dp,
            )
        }
    }
}

@Composable
private fun PrimaryScanPillButton(
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val p = LocalWorkBuddyPalette.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.975f else 1f,
        animationSpec = tween(120, easing = WorkBuddyMotion.SpringEasing),
        label = "scan-btn-scale",
    )
    val alpha by animateFloatAsState(
        targetValue = if (enabled) 1f else 0.55f,
        animationSpec = tween(160),
        label = "scan-btn-alpha",
    )
    val pillShape = RoundedCornerShape(WorkBuddyRadii.Pill)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                this.alpha = alpha
            }
            .shadow(
                elevation = if (p.isDark) 10.dp else 7.dp,
                shape = pillShape,
                ambientColor = p.ambientShadowColor,
                spotColor = p.spotShadowColor,
            )
            .clip(pillShape)
            .background(p.btnPrimaryBg)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            ),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Outlined.QrCodeScanner,
            contentDescription = null,
            tint = p.btnPrimaryInk,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(9.dp))
        Text(
            text = "扫码一键配对",
            color = p.btnPrimaryInk,
            fontSize = 15.5.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/**
 * 6 crisp ceramic digit slots powered by a single native [BasicTextField] decorationBox
 * so Android IME input, paste, backspace, and keyboard Done work flawlessly.
 */
@Composable
private fun SixSlotPinInput(
    value: String,
    enabled: Boolean,
    focused: Boolean,
    focusRequester: FocusRequester,
    onFocusChanged: (Boolean) -> Unit,
    onValueChange: (String) -> Unit,
    onSubmit: () -> Unit,
) {
    val p = LocalWorkBuddyPalette.current
    val digits = value.filter { it.isDigit() }.take(6)
    val activeIdx = digits.length.coerceIn(0, 5)
    val fieldValue = TextFieldValue(
        text = digits,
        selection = TextRange(digits.length),
    )

    BasicTextField(
        value = fieldValue,
        onValueChange = { tfv ->
            val next = tfv.text.filter { it.isDigit() }.take(6)
            if (next != digits) {
                onValueChange(next)
            }
        },
        enabled = enabled,
        singleLine = true,
        textStyle = TextStyle(color = Color.Transparent, fontSize = 1.sp),
        cursorBrush = SolidColor(Color.Transparent),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Number,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { onSubmit() }),
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focusRequester)
            .onFocusChanged { onFocusChanged(it.isFocused) },
        decorationBox = { innerTextField ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                contentAlignment = Alignment.Center,
            ) {
                // Mount CoreTextField invisibly so Android IME, paste & backspace work natively
                Box(
                    modifier = Modifier
                        .size(1.dp)
                        .graphicsLayer { alpha = 0f },
                ) {
                    innerTextField()
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    for (idx in 0 until 6) {
                        val hasChar = idx < digits.length
                        val ch = if (hasChar) digits[idx].toString() else ""
                        val isActiveSlot = focused && idx == activeIdx
                        val borderColor by animateColorAsState(
                            targetValue = when {
                                isActiveSlot -> p.emerald
                                hasChar -> p.inkPrimary.copy(alpha = 0.35f)
                                else -> p.hairline
                            },
                            animationSpec = tween(160),
                            label = "pin-slot-border-$idx",
                        )
                        val borderWidth by animateDpAsState(
                            targetValue = if (isActiveSlot) 1.6.dp else 1.dp,
                            animationSpec = tween(160),
                            label = "pin-slot-w-$idx",
                        )
                        val slotShape = RoundedCornerShape(12.dp)

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .clip(slotShape)
                                .background(p.canvas)
                                .border(borderWidth, borderColor, slotShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (hasChar) {
                                Text(
                                    text = ch,
                                    color = p.inkPrimary,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.Bold,
                                    style = TabularNumStyle,
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isActiveSlot) {
                                                p.emerald.copy(alpha = 0.7f)
                                            } else {
                                                p.inkTertiary.copy(alpha = 0.35f)
                                            },
                                        ),
                                )
                            }
                        }
                    }
                }
            }
        },
    )
}

/**
 * Minimalist line-art companion emblem: desktop display + overlapping phone + emerald pulse dot.
 */
@Composable
private fun CompanionEmblem(
    ink: Color,
    surface: Color,
    emerald: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val sx = size.width / 36f
        val sy = size.height / 36f
        val stroke = Stroke(
            width = 2.0f * sx,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )

        // Desktop display outline
        drawRoundRect(
            color = ink,
            topLeft = Offset(5f * sx, 7f * sy),
            size = Size(18f * sx, 14f * sy),
            cornerRadius = CornerRadius(4f * sx, 4f * sy),
            style = stroke,
        )

        // Overlapping phone body (opaque surface fill cleanly masks back edge)
        val phoneTopLeft = Offset(17f * sx, 14f * sy)
        val phoneSize = Size(14f * sx, 16f * sy)
        val phoneRadius = CornerRadius(4f * sx, 4f * sy)
        drawRoundRect(
            color = surface,
            topLeft = phoneTopLeft,
            size = phoneSize,
            cornerRadius = phoneRadius,
        )
        drawRoundRect(
            color = ink,
            topLeft = phoneTopLeft,
            size = phoneSize,
            cornerRadius = phoneRadius,
            style = stroke,
        )

        // Emerald live connection dot inside phone
        drawCircle(
            color = emerald,
            radius = 2.6f * sx,
            center = Offset(24f * sx, 22f * sy),
        )
    }
}
