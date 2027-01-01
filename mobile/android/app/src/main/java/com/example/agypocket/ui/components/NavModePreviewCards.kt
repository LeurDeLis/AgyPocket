package com.example.agypocket.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.agypocket.data.model.HomeNavigationMode
import com.example.agypocket.ui.theme.LocalWorkBuddyPalette
import com.example.agypocket.ui.theme.WorkBuddyMotion
import com.example.agypocket.ui.theme.WorkBuddyRadii

/**
 * Interactive dual-mode navigation visual preview picker for the Companion / Settings page.
 * Renders two side-by-side ceramic cards ("抽屉直达" vs "工作台优先"), each embedding a
 * 136dp 60fps native miniature phone stage demonstrating the exact navigation choreography
 * with play/pause control, miniature floating pill nav bar, and emerald tap ripples.
 */
@Composable
fun NavModePreviewCards(
    currentMode: HomeNavigationMode,
    onSelectMode: (HomeNavigationMode) -> Unit,
    onTryNow: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val p = LocalWorkBuddyPalette.current
    val isDrawer = currentMode == HomeNavigationMode.DRAWER

    var isPaused by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }

    // 4800ms 60fps frame-clock loop supporting seamless pause & resume at the exact frame.
    LaunchedEffect(isPaused) {
        if (isPaused) return@LaunchedEffect
        var lastNanos = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val dtMs = ((now - lastNanos) / 1_000_000f).coerceIn(0f, 100f)
            lastNanos = now
            progress = (progress + dtMs / 4800f) % 1f
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(WorkBuddyRadii.CardLarge),
        color = p.surface,
        border = BorderStroke(1.dp, p.cardBorderColor),
        shadowElevation = if (p.isDark) 0.dp else 2.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, top = 15.dp, end = 14.dp, bottom = 14.dp),
        ) {
            // Header row: title + subtitle + play/pause capsule
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "首页与导航方式",
                        color = p.inkPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.1).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "默认抽屉直达 · 随时切换",
                        color = p.inkSecondary,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                AnimToggleCapsule(
                    isPaused = isPaused,
                    onClick = { isPaused = !isPaused },
                )
            }

            Spacer(Modifier.height(12.dp))

            // Dual side-by-side animated preview cards
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top,
            ) {
                NavModeOptionCard(
                    selected = isDrawer,
                    title = "抽屉直达",
                    isDefault = true,
                    description = "打开即聊天，左滑抽屉秒切项目与会话",
                    onClick = { onSelectMode(HomeNavigationMode.DRAWER) },
                    modifier = Modifier.weight(1f),
                ) {
                    MiniDrawerPreviewStage(t = progress)
                }
                NavModeOptionCard(
                    selected = !isDrawer,
                    title = "工作台优先",
                    isDefault = false,
                    description = "全局项目态势，逐级进项目详情与对话",
                    onClick = { onSelectMode(HomeNavigationMode.WORKSPACE) },
                    modifier = Modifier.weight(1f),
                ) {
                    MiniWorkspacePreviewStage(t = progress)
                }
            }

            Spacer(Modifier.height(11.dp))
            HorizontalDivider(color = p.hairline, thickness = 1.dp)
            Spacer(Modifier.height(10.dp))

            // Footer status + instant try CTA
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = p.inkSecondary)) {
                            append("当前：")
                        }
                        withStyle(SpanStyle(color = p.inkPrimary, fontWeight = FontWeight.SemiBold)) {
                            append(currentMode.label)
                        }
                        withStyle(SpanStyle(color = p.inkSecondary)) {
                            append(if (isDrawer) " · 底栏「对话」直入" else " · 底栏「工作台」进项目")
                        }
                    },
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (onTryNow != null) {
                    TryNowPillButton(onClick = onTryNow)
                }
            }
        }
    }
}

@Composable
private fun AnimToggleCapsule(
    isPaused: Boolean,
    onClick: () -> Unit,
) {
    val p = LocalWorkBuddyPalette.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = tween(120, easing = WorkBuddyMotion.SpringEasing),
        label = "anim-toggle-scale",
    )

    Row(
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
            .background(p.muted)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Icon(
            imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
            contentDescription = if (isPaused) "播放演示" else "暂停演示",
            tint = p.inkSecondary,
            modifier = Modifier.size(13.5.dp),
        )
        Text(
            text = if (isPaused) "播放演示" else "暂停演示",
            color = p.inkSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun TryNowPillButton(
    onClick: () -> Unit,
) {
    val p = LocalWorkBuddyPalette.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = tween(120, easing = WorkBuddyMotion.SpringEasing),
        label = "try-now-scale",
    )

    Box(
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
            .background(p.btnPrimaryBg)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "立即去首页体验 ›",
            color = p.btnPrimaryInk,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun NavModeOptionCard(
    selected: Boolean,
    title: String,
    isDefault: Boolean,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    stage: @Composable () -> Unit,
) {
    val p = LocalWorkBuddyPalette.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.985f else 1f,
        animationSpec = tween(120, easing = WorkBuddyMotion.SpringEasing),
        label = "nav-card-press",
    )
    val bgColor by animateColorAsState(
        targetValue = if (selected) p.surface else p.canvas,
        animationSpec = tween(220, easing = WorkBuddyMotion.SpringEasing),
        label = "nav-card-bg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) p.inkPrimary else p.hairline,
        animationSpec = tween(220, easing = WorkBuddyMotion.SpringEasing),
        label = "nav-card-border",
    )
    val borderWidth by animateDpAsState(
        targetValue = if (selected) 2.dp else 1.5.dp,
        animationSpec = tween(220, easing = WorkBuddyMotion.SpringEasing),
        label = "nav-card-border-w",
    )
    val badgeAlpha by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = tween(180),
        label = "nav-badge-alpha",
    )
    val badgeScale by animateFloatAsState(
        targetValue = if (selected) 1f else 0.55f,
        animationSpec = tween(220, easing = WorkBuddyMotion.SpringEasing),
        label = "nav-badge-scale",
    )
    val cardShape = RoundedCornerShape(18.dp)

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .then(
                if (selected) {
                    Modifier.shadow(
                        elevation = if (p.isDark) 8.dp else 5.dp,
                        shape = cardShape,
                        ambientColor = p.ambientShadowColor,
                        spotColor = p.spotShadowColor,
                    )
                } else {
                    Modifier
                },
            )
            .clip(cardShape)
            .background(bgColor)
            .border(borderWidth, borderColor, cardShape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(start = 9.dp, top = 9.dp, end = 9.dp, bottom = 11.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            stage()
            Spacer(Modifier.height(8.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        text = title,
                        color = p.inkPrimary,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (isDefault) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
                                .background(p.btnPrimaryBg)
                                .padding(horizontal = 6.dp, vertical = 1.5.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "默认",
                                color = p.btnPrimaryInk,
                                fontSize = 9.5.sp,
                                lineHeight = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
                Text(
                    text = description,
                    color = p.inkSecondary,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    minLines = 2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Top-right emerald check circle badge
        if (badgeAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 5.dp, end = 5.dp)
                    .size(20.dp)
                    .graphicsLayer {
                        alpha = badgeAlpha
                        scaleX = badgeScale
                        scaleY = badgeScale
                    }
                    .shadow(
                        elevation = 4.dp,
                        shape = CircleShape,
                        ambientColor = p.emerald.copy(alpha = 0.4f),
                        spotColor = p.emerald.copy(alpha = 0.4f),
                    )
                    .clip(CircleShape)
                    .background(p.emerald),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "已选中",
                    tint = Color.White,
                    modifier = Modifier.size(12.5.dp),
                )
            }
        }
    }
}

// ==================== Keyframe Math Helpers ====================

private fun lerpFloat(start: Float, stop: Float, fraction: Float): Float =
    start + (stop - start) * fraction

private fun seg(t: Float, start: Float, end: Float): Float {
    if (end <= start) return if (t >= end) 1f else 0f
    return ((t - start) / (end - start)).coerceIn(0f, 1f)
}

private fun springSeg(t: Float, start: Float, end: Float): Float =
    WorkBuddyMotion.SpringEasing.transform(seg(t, start, end))

private fun easeOutQuad(u: Float): Float {
    val inv = 1f - u.coerceIn(0f, 1f)
    return 1f - inv * inv
}

// ==================== Shared Miniature Phone Chrome ====================

@Composable
private fun MiniStageShell(
    content: @Composable () -> Unit,
) {
    val p = LocalWorkBuddyPalette.current
    val shellShape = RoundedCornerShape(13.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(136.dp)
            .clip(shellShape)
            .background(p.canvas)
            .border(1.dp, p.subtleBorder, shellShape),
    ) {
        content()
        // Subtle bottom home indicator pill
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 3.5.dp)
                .size(width = 28.dp, height = 2.5.dp)
                .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
                .background(p.inkPrimary.copy(alpha = 0.18f)),
        )
    }
}

@Composable
private fun MiniStatusBar() {
    val p = LocalWorkBuddyPalette.current
    val tint = p.inkPrimary.copy(alpha = 0.36f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(width = 14.dp, height = 2.5.dp)
                .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
                .background(tint),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(width = 4.5.dp, height = 2.5.dp)
                    .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
                    .background(tint),
            )
            Box(
                modifier = Modifier
                    .size(width = 8.dp, height = 3.8.dp)
                    .clip(RoundedCornerShape(1.2.dp))
                    .border(0.7.dp, tint, RoundedCornerShape(1.2.dp))
                    .padding(0.8.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.75f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(0.5.dp))
                        .background(tint),
                )
            }
        }
    }
}

/**
 * Miniature replica of WorkBuddyFloatingNavBar: near-full-width floating ceramic pill
 * with 3 equal segments, ink-black solid active capsule, and emerald micro-dot.
 */
@Composable
private fun MiniFloatingNavPill() {
    val p = LocalWorkBuddyPalette.current
    val pillShape = RoundedCornerShape(WorkBuddyRadii.Pill)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(14.dp)
            .then(
                if (p.isDark) {
                    Modifier
                } else {
                    Modifier.shadow(
                        elevation = 2.dp,
                        shape = pillShape,
                        ambientColor = Color(0x16000000),
                        spotColor = Color(0x1A000000),
                    )
                },
            )
            .clip(pillShape)
            .background(p.surface)
            .border(0.8.dp, p.subtleBorder, pillShape)
            .padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Active solid ink-black (or white in dark) pill + emerald dot
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(pillShape)
                .background(p.btnPrimaryBg),
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(width = 12.dp, height = 2.5.dp)
                    .clip(pillShape)
                    .background(p.btnPrimaryInk.copy(alpha = 0.92f)),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 1.5.dp, end = 3.5.dp)
                    .size(2.6.dp)
                    .clip(CircleShape)
                    .background(p.emerald),
            )
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(width = 11.dp, height = 2.5.dp)
                    .clip(pillShape)
                    .background(p.inkTertiary.copy(alpha = 0.45f)),
            )
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(width = 11.dp, height = 2.5.dp)
                    .clip(pillShape)
                    .background(p.inkTertiary.copy(alpha = 0.45f)),
            )
        }
    }
}

@Composable
private fun MiniComposer() {
    val p = LocalWorkBuddyPalette.current
    val shape = RoundedCornerShape(WorkBuddyRadii.Pill)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(14.dp)
            .clip(shape)
            .background(p.surface)
            .border(0.8.dp, p.subtleBorder, shape)
            .padding(start = 3.5.dp, end = 2.5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(width = 16.dp, height = 8.dp)
                .clip(shape)
                .background(p.muted),
        )
        Box(
            modifier = Modifier
                .size(9.5.dp)
                .clip(CircleShape)
                .background(p.btnPrimaryBg),
        )
    }
}

@Composable
private fun MiniTapRipple(
    t: Float,
    start: Float,
    peak: Float,
    end: Float,
    x: Dp,
    y: Dp,
) {
    if (t < start || t > end) return
    val p = LocalWorkBuddyPalette.current

    val opacity: Float
    val scale: Float
    val ringProgress: Float
    if (t <= peak) {
        val u = easeOutQuad(seg(t, start, peak))
        opacity = lerpFloat(0f, 0.95f, u)
        scale = lerpFloat(0.45f, 1f, u)
        ringProgress = u * 0.55f
    } else {
        val u = easeOutQuad(seg(t, peak, end))
        opacity = lerpFloat(0.95f, 0f, u)
        scale = lerpFloat(1f, 1.18f, u)
        ringProgress = 0.55f + u * 0.45f
    }

    val coreSize = 11.dp
    val ringSize = coreSize + 13.dp * ringProgress
    val ringOpacity = ((1f - ringProgress) * 0.52f * opacity).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .offset(x = x - ringSize / 2, y = y - ringSize / 2)
            .size(ringSize),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(p.emerald.copy(alpha = ringOpacity * 0.35f))
                .border(1.6.dp, p.emerald.copy(alpha = ringOpacity), CircleShape),
        )
        Box(
            modifier = Modifier
                .size(coreSize)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(CircleShape)
                .background(p.emerald.copy(alpha = opacity.coerceIn(0f, 1f))),
        )
    }
}

// ==================== Left Card Animation: Drawer Direct ====================

@Composable
private fun MiniDrawerPreviewStage(t: Float) {
    val p = LocalWorkBuddyPalette.current
    val density = LocalDensity.current

    // Main canvas right-push progress
    val push = when {
        t < 0.22f -> 0f
        t < 0.34f -> springSeg(t, 0.22f, 0.34f)
        t < 0.64f -> 1f
        t < 0.76f -> 1f - springSeg(t, 0.64f, 0.76f)
        else -> 0f
    }

    // Drawer conversation row 2 emerald selection highlight
    val conv2Highlight = when {
        t < 0.53f -> 0f
        t < 0.58f -> seg(t, 0.53f, 0.58f)
        t < 0.77f -> 1f
        t < 0.84f -> 1f - seg(t, 0.77f, 0.84f)
        else -> 0f
    }

    // Subtle chat stream fade & layout swap after picking row 2
    val chatOpacity: Float
    val chatOffsetYPx: Float
    if (t in 0.68f..0.73f) {
        val u = seg(t, 0.68f, 0.73f)
        chatOpacity = lerpFloat(1f, 0.25f, u)
        chatOffsetYPx = with(density) { lerpFloat(0f, 3f, u).dp.toPx() }
    } else if (t > 0.73f && t < 0.81f) {
        val u = seg(t, 0.73f, 0.81f)
        chatOpacity = lerpFloat(0.25f, 1f, u)
        chatOffsetYPx = with(density) { lerpFloat(3f, 0f, u).dp.toPx() }
    } else {
        chatOpacity = 1f
        chatOffsetYPx = 0f
    }
    val swappedThread = t >= 0.73f && t < 0.98f

    MiniStageShell {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val w = maxWidth
            val wPx = with(density) { w.toPx() }
            val translateXPx = wPx * 0.74f * push
            val scale = lerpFloat(1f, 0.92f, push)
            val cornerRadius = 12.dp * push
            val canvasShape = RoundedCornerShape(cornerRadius)

            // Underlying miniature side drawer
            Column(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .width(w * 0.78f)
                    .background(p.canvas)
                    .padding(start = 7.dp, top = 13.dp, end = 6.dp, bottom = 10.dp),
            ) {
                // Mini host card
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(p.surface)
                        .border(0.7.dp, p.subtleBorder, RoundedCornerShape(5.dp))
                        .padding(horizontal = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(4.5.dp)
                            .clip(CircleShape)
                            .background(p.emerald),
                    )
                    Box(
                        modifier = Modifier
                            .size(width = 34.dp, height = 3.2.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(p.inkPrimary.copy(alpha = 0.55f)),
                    )
                }
                Spacer(Modifier.height(5.dp))
                // Mini ceramic new-chat pill
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(12.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(p.surface)
                        .border(0.6.dp, p.subtleBorder, RoundedCornerShape(4.dp)),
                )
                Spacer(Modifier.height(6.dp))
                // Conv row 1
                MiniDrawerRow(
                    bgColor = lerp(p.muted, Color.Transparent, (conv2Highlight * 0.7f).coerceIn(0f, 1f)),
                    dotColor = lerp(p.emerald, p.inkTertiary, (conv2Highlight * 0.7f).coerceIn(0f, 1f)),
                    lineFactor = 0.85f,
                )
                Spacer(Modifier.height(4.dp))
                // Conv row 2 (highlighted on tap)
                MiniDrawerRow(
                    bgColor = lerp(Color.Transparent, p.emeraldSoft, conv2Highlight.coerceIn(0f, 1f)),
                    dotColor = lerp(p.inkTertiary, p.emerald, conv2Highlight.coerceIn(0f, 1f)),
                    lineFactor = 0.72f,
                )
                Spacer(Modifier.height(4.dp))
                // Conv row 3
                MiniDrawerRow(
                    bgColor = Color.Transparent,
                    dotColor = p.inkTertiary,
                    lineFactor = 0.60f,
                )
            }

            // Right-pushed, scaled, rounded miniature main chat canvas
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        transformOrigin = TransformOrigin(0f, 0.5f)
                        translationX = translateXPx
                        scaleX = scale
                        scaleY = scale
                        shape = canvasShape
                        clip = push > 0.01f
                        shadowElevation = if (push > 0.02f) with(density) { (10.dp * push).toPx() } else 0f
                        ambientShadowColor = p.ambientShadowColor
                        spotShadowColor = p.spotShadowColor
                    }
                    .background(p.canvas, canvasShape)
                    .then(
                        if (p.isDark && push > 0.02f) {
                            Modifier.border(
                                width = 0.8.dp,
                                color = Color.White.copy(alpha = 0.09f * push),
                                shape = canvasShape,
                            )
                        } else {
                            Modifier
                        },
                    )
                    .padding(start = 7.dp, top = 4.dp, end = 7.dp, bottom = 9.dp),
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    MiniStatusBar()
                    Spacer(Modifier.height(3.dp))
                    // Chat top bar: dual-bar drawer icon + telemetry pill
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(15.dp)
                                .clip(CircleShape)
                                .background(p.surface)
                                .border(0.6.dp, p.subtleBorder, CircleShape)
                                .padding(start = 3.5.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 8.dp, height = 1.4.dp)
                                        .clip(RoundedCornerShape(1.dp))
                                        .background(p.inkPrimary),
                                )
                                Box(
                                    modifier = Modifier
                                        .size(width = 5.dp, height = 1.4.dp)
                                        .clip(RoundedCornerShape(1.dp))
                                        .background(p.inkPrimary),
                                )
                            }
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .padding(horizontal = 4.dp)
                                .widthIn(max = 64.dp)
                                .height(9.dp)
                                .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
                                .background(p.surface)
                                .border(0.7.dp, p.subtleBorder, RoundedCornerShape(WorkBuddyRadii.Pill))
                                .padding(horizontal = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(3.5.dp)
                                    .clip(CircleShape)
                                    .background(p.emerald),
                            )
                            Box(
                                modifier = Modifier
                                    .width(26.dp)
                                    .height(2.6.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(p.inkPrimary.copy(alpha = 0.45f)),
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                    }

                    // Miniature chat stream
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .graphicsLayer {
                                alpha = chatOpacity
                                translationY = chatOffsetYPx
                            },
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.End)
                                .fillMaxWidth(if (swappedThread) 0.54f else 0.62f)
                                .height(11.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(p.bubbleUser),
                        )
                        Spacer(Modifier.height(5.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(if (swappedThread) 0.80f else 0.88f)
                                .height(3.4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(p.inkPrimary.copy(alpha = 0.22f)),
                        )
                        Spacer(Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(if (swappedThread) 0.90f else 0.70f)
                                .height(3.4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(p.inkPrimary.copy(alpha = 0.22f)),
                        )
                        Spacer(Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(if (swappedThread) 0.62f else 0.52f)
                                .height(3.4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(p.emerald.copy(alpha = 0.58f)),
                        )
                    }

                    // Mini composer + mini near-full-width floating pill nav bar
                    MiniComposer()
                    Spacer(Modifier.height(3.5.dp))
                    MiniFloatingNavPill()
                }
            }

            // Emerald tap ripple 1: tapping top-left dual-bar menu button
            MiniTapRipple(
                t = t,
                start = 0.14f,
                peak = 0.20f,
                end = 0.26f,
                x = 15.dp,
                y = 23.dp,
            )

            // Emerald tap ripple 2: tapping 2nd drawer conversation item
            MiniTapRipple(
                t = t,
                start = 0.50f,
                peak = 0.56f,
                end = 0.63f,
                x = w * 0.34f,
                y = 74.dp,
            )
        }
    }
}

@Composable
private fun MiniDrawerRow(
    bgColor: Color,
    dotColor: Color,
    lineFactor: Float,
) {
    val p = LocalWorkBuddyPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(16.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(bgColor)
            .padding(horizontal = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(4.dp)
                .clip(CircleShape)
                .background(dotColor),
        )
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(lineFactor)
                    .height(3.3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(p.inkPrimary.copy(alpha = 0.45f)),
            )
        }
    }
}

// ==================== Right Card Animation: Workspace First ====================

@Composable
private fun MiniWorkspacePreviewStage(t: Float) {
    val p = LocalWorkBuddyPalette.current
    val density = LocalDensity.current

    // Frame 1 (Workspace) slide/fade
    val s1DxFactor: Float
    val s1Opacity: Float
    when {
        t < 0.24f -> {
            s1DxFactor = 0f
            s1Opacity = 1f
        }
        t < 0.34f -> {
            val u = springSeg(t, 0.24f, 0.34f)
            s1DxFactor = lerpFloat(0f, -0.24f, u)
            s1Opacity = lerpFloat(1f, 0.30f, u)
        }
        t < 0.88f -> {
            s1DxFactor = -0.24f
            s1Opacity = 0.30f
        }
        t < 0.96f -> {
            val u = springSeg(t, 0.88f, 0.96f)
            s1DxFactor = lerpFloat(-0.24f, 0f, u)
            s1Opacity = lerpFloat(0.30f, 1f, u)
        }
        else -> {
            s1DxFactor = 0f
            s1Opacity = 1f
        }
    }

    // Frame 2 (Project Detail) slide/fade
    val s2DxFactor: Float
    val s2Opacity: Float
    when {
        t < 0.24f -> {
            s2DxFactor = 1.04f
            s2Opacity = 0f
        }
        t < 0.34f -> {
            val u = springSeg(t, 0.24f, 0.34f)
            s2DxFactor = lerpFloat(1.04f, 0f, u)
            s2Opacity = 1f
        }
        t < 0.56f -> {
            s2DxFactor = 0f
            s2Opacity = 1f
        }
        t < 0.66f -> {
            val u = springSeg(t, 0.56f, 0.66f)
            s2DxFactor = lerpFloat(0f, -0.24f, u)
            s2Opacity = lerpFloat(1f, 0.30f, u)
        }
        t < 0.88f -> {
            s2DxFactor = -0.24f
            s2Opacity = 0.30f
        }
        else -> {
            val u = seg(t, 0.88f, 0.94f)
            s2DxFactor = -0.24f
            s2Opacity = lerpFloat(0.30f, 0f, u)
        }
    }

    // Frame 3 (Chat) slide/fade
    val s3DxFactor: Float
    val s3Opacity: Float
    when {
        t < 0.56f -> {
            s3DxFactor = 1.04f
            s3Opacity = 0f
        }
        t < 0.66f -> {
            val u = springSeg(t, 0.56f, 0.66f)
            s3DxFactor = lerpFloat(1.04f, 0f, u)
            s3Opacity = 1f
        }
        t < 0.88f -> {
            s3DxFactor = 0f
            s3Opacity = 1f
        }
        t < 0.96f -> {
            val u = springSeg(t, 0.88f, 0.96f)
            s3DxFactor = lerpFloat(0f, 1.04f, u)
            s3Opacity = lerpFloat(1f, 0f, u)
        }
        else -> {
            s3DxFactor = 1.04f
            s3Opacity = 0f
        }
    }

    // Card tap highlights
    val proj1Highlight = if (t in 0.17f..0.34f) {
        when {
            t < 0.22f -> seg(t, 0.17f, 0.22f)
            t > 0.28f -> 1f - seg(t, 0.28f, 0.34f)
            else -> 1f
        }
    } else {
        0f
    }
    val row1Highlight = if (t in 0.48f..0.66f) {
        when {
            t < 0.53f -> seg(t, 0.48f, 0.53f)
            t > 0.60f -> 1f - seg(t, 0.60f, 0.66f)
            else -> 1f
        }
    } else {
        0f
    }

    MiniStageShell {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val w = maxWidth
            val wPx = with(density) { w.toPx() }

            // Frame 1: Workspace (host pill + emerald status strip + 2 project cards + floating nav)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = s1Opacity
                        translationX = wPx * s1DxFactor
                    }
                    .background(p.canvas)
                    .padding(start = 7.dp, top = 4.dp, end = 7.dp, bottom = 9.dp),
            ) {
                MiniStatusBar()
                Spacer(Modifier.height(3.dp))
                // Top host capsule
                Row(
                    modifier = Modifier
                        .fillMaxWidth(0.64f)
                        .height(11.dp)
                        .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
                        .background(p.surface)
                        .border(0.7.dp, p.subtleBorder, RoundedCornerShape(WorkBuddyRadii.Pill))
                        .padding(horizontal = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(p.emerald),
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(2.8.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(p.inkPrimary.copy(alpha = 0.50f)),
                    )
                }
                Spacer(Modifier.height(4.5.dp))
                // Live emerald status strip
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(19.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(p.surface)
                        .border(0.7.dp, p.subtleBorder, RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 3.5.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 30.dp, height = 2.8.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(p.inkPrimary.copy(alpha = 0.50f)),
                        )
                        Box(
                            modifier = Modifier
                                .size(width = 14.dp, height = 2.8.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(p.emerald),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.58f)
                            .height(2.8.dp)
                            .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
                            .background(p.emerald),
                    )
                }
                Spacer(Modifier.height(4.5.dp))
                MiniProjectCard(highlight = proj1Highlight, hasRunningDot = true)
                Spacer(Modifier.height(4.5.dp))
                MiniProjectCard(highlight = 0f, hasRunningDot = false)
                Spacer(Modifier.weight(1f))
                MiniFloatingNavPill()
            }

            // Frame 2: Project Detail (white header + underline tabs + session rows)
            if (s2Opacity > 0.01f) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = s2Opacity
                            translationX = wPx * s2DxFactor
                        }
                        .background(p.canvas)
                        .padding(start = 7.dp, top = 4.dp, end = 7.dp, bottom = 9.dp),
                ) {
                    MiniStatusBar()
                    Spacer(Modifier.height(3.dp))
                    // Project detail header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(23.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(p.surface)
                            .border(0.7.dp, p.subtleBorder, RoundedCornerShape(7.dp))
                            .padding(horizontal = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(p.muted),
                            )
                            Box(
                                modifier = Modifier
                                    .size(width = 36.dp, height = 3.3.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(p.inkPrimary.copy(alpha = 0.65f)),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(width = 20.dp, height = 10.dp)
                                .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
                                .background(p.btnPrimaryBg),
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    // Underline tabs
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(start = 3.dp, top = 2.dp, end = 3.dp, bottom = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 24.dp, height = 3.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(p.inkPrimary.copy(alpha = 0.72f)),
                            )
                            Box(
                                modifier = Modifier
                                    .size(width = 24.dp, height = 3.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(p.inkPrimary.copy(alpha = 0.22f)),
                            )
                        }
                        HorizontalDivider(color = p.hairline, thickness = 0.9.dp)
                    }
                    Spacer(Modifier.height(5.dp))
                    // Session row 1 (highlighted on tap)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(19.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(lerp(p.surface, p.emeraldSoft, row1Highlight.coerceIn(0f, 1f)))
                            .border(
                                width = 0.8.dp,
                                color = lerp(p.subtleBorder, p.emerald, row1Highlight.coerceIn(0f, 1f)),
                                shape = RoundedCornerShape(6.dp),
                            )
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(4.5.dp)
                                .clip(CircleShape)
                                .background(p.emerald),
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(3.3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(p.inkPrimary.copy(alpha = 0.55f)),
                        )
                    }
                    Spacer(Modifier.height(4.5.dp))
                    // Session row 2
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(19.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(p.surface)
                            .border(0.8.dp, p.subtleBorder, RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(4.5.dp)
                                .clip(CircleShape)
                                .background(p.inkTertiary),
                        )
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.72f)
                                    .height(3.3.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(p.inkPrimary.copy(alpha = 0.35f)),
                            )
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    MiniFloatingNavPill()
                }
            }

            // Frame 3: Chat screen
            if (s3Opacity > 0.01f) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = s3Opacity
                            translationX = wPx * s3DxFactor
                        }
                        .background(p.canvas)
                        .padding(start = 7.dp, top = 4.dp, end = 7.dp, bottom = 9.dp),
                ) {
                    MiniStatusBar()
                    Spacer(Modifier.height(3.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ChevronLeft,
                            contentDescription = null,
                            tint = p.inkPrimary,
                            modifier = Modifier.size(13.dp),
                        )
                        Row(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .widthIn(max = 62.dp)
                                .height(9.dp)
                                .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
                                .background(p.surface)
                                .border(0.7.dp, p.subtleBorder, RoundedCornerShape(WorkBuddyRadii.Pill))
                                .padding(horizontal = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(3.5.dp)
                                    .clip(CircleShape)
                                    .background(p.emerald),
                            )
                            Box(
                                modifier = Modifier
                                    .width(24.dp)
                                    .height(2.6.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(p.inkPrimary.copy(alpha = 0.45f)),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.End)
                                .fillMaxWidth(0.60f)
                                .height(11.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(p.bubbleUser),
                        )
                        Spacer(Modifier.height(5.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.86f)
                                .height(3.4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(p.inkPrimary.copy(alpha = 0.22f)),
                        )
                        Spacer(Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.66f)
                                .height(3.4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(p.inkPrimary.copy(alpha = 0.22f)),
                        )
                    }
                    MiniComposer()
                    Spacer(Modifier.height(3.5.dp))
                    MiniFloatingNavPill()
                }
            }

            // Emerald tap ripple 1: tapping Project Card 1 on Workspace
            MiniTapRipple(
                t = t,
                start = 0.14f,
                peak = 0.20f,
                end = 0.26f,
                x = w * 0.52f,
                y = 66.dp,
            )

            // Emerald tap ripple 2: tapping Session Row 1 on Project Detail
            MiniTapRipple(
                t = t,
                start = 0.46f,
                peak = 0.52f,
                end = 0.58f,
                x = w * 0.52f,
                y = 64.dp,
            )
        }
    }
}

@Composable
private fun MiniProjectCard(
    highlight: Float,
    hasRunningDot: Boolean,
) {
    val p = LocalWorkBuddyPalette.current
    val h = highlight.coerceIn(0f, 1f)
    val shape = RoundedCornerShape(6.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(19.dp)
            .clip(shape)
            .background(lerp(p.surface, p.emeraldSoft, h))
            .border(0.8.dp, lerp(p.subtleBorder, p.emerald, h), shape)
            .padding(horizontal = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(modifier = Modifier.size(12.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(3.5.dp))
                    .background(p.muted),
            )
            if (hasRunningDot) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 1.dp, y = (-1).dp)
                        .size(3.6.dp)
                        .clip(CircleShape)
                        .background(p.emerald),
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.72f)
                    .height(2.8.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(p.inkPrimary.copy(alpha = 0.42f)),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.44f)
                    .height(2.6.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(p.inkPrimary.copy(alpha = 0.20f)),
            )
        }
    }
}
