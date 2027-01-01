package com.example.agypocket.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.agypocket.data.model.DeliveryItem
import com.example.agypocket.data.model.HomeNavigationMode
import com.example.agypocket.data.model.MainTab
import com.example.agypocket.data.update.AppUpdateUiState
import com.example.agypocket.data.update.UpdateChannel
import com.example.agypocket.ui.state.AgyPocketUiState
import com.example.agypocket.ui.state.TaskCompletedBanner
import com.example.agypocket.ui.theme.AgyPocketThemeTokens
import com.example.agypocket.ui.theme.LocalWorkBuddyPalette
import com.example.agypocket.ui.theme.TabularNumStyle
import com.example.agypocket.ui.theme.WorkBuddyMotion
import com.example.agypocket.ui.theme.WorkBuddyRadii
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

enum class StatusTone {
    OK,
    WARN,
    ERR,
    MUTED,
}

object WorkBuddyFloatingNavBarDefaults {
    val BarHeight: Dp = 54.dp
    val HorizontalMargin: Dp = 16.dp
    val BreathingGap: Dp = 10.dp
}

/**
 * Shell-level state & callbacks exposed via [LocalWorkBuddyShell] so all Phase 2 screens can
 * coordinate with the floating nav bar, 82% right-push drawer, read-only queue sheet, and dual
 * navigation switcher without modifying `MainActivity.kt` screen signatures.
 */
@Immutable
data class WorkBuddyShellState(
    val hasFloatingNavBar: Boolean = false,
    val floatingNavBarHeight: Dp = WorkBuddyFloatingNavBarDefaults.BarHeight,
    val floatingNavBarBottomOffset: Dp = 16.dp,
    val navBarClearance: Dp = 0.dp,
    val onOpenDrawer: (highlightProjectId: String?) -> Unit = {},
    val onCloseDrawer: () -> Unit = {},
    val onToggleDrawer: () -> Unit = {},
    val onNewChat: (projectId: String) -> Unit = {},
    val onSelectConversation: (conversationId: String, projectId: String, fromProjectDetail: Boolean) -> Unit = { _, _, _ -> },
    val onOpenProjectFromMonitor: (projectId: String) -> Unit = {},
    val onSetHomeNavigationMode: (HomeNavigationMode) -> Unit = {},
    val onGoToHomeTab: () -> Unit = {},
    val onOpenCompanionTab: () -> Unit = {},
    val onOpenQueueSheet: () -> Unit = {},
    val onRefreshQueue: () -> Unit = {},
    val onRescanQr: () -> Unit = {},
) {
    fun openDrawer(highlightProjectId: String? = null) = onOpenDrawer(highlightProjectId)
    fun newChat(projectId: String = "") = onNewChat(projectId)
    fun selectConversation(
        conversationId: String,
        projectId: String = "",
        fromProjectDetail: Boolean = false,
    ) = onSelectConversation(conversationId, projectId, fromProjectDetail)
}

val LocalWorkBuddyShell = staticCompositionLocalOf { WorkBuddyShellState() }

@Composable
fun rememberFloatingNavBarBottomOffset(): Dp {
    val density = LocalDensity.current
    val navBarBottomPx = WindowInsets.navigationBars.getBottom(density)
    val navBarBottomDp = with(density) { navBarBottomPx.toDp() }
    return maxOf(16.dp, navBarBottomDp + 6.dp)
}

/**
 * Emerald pulsing status dot (or neutral idle dot) strictly reserved for live/online state.
 */
@Composable
fun WorkBuddyEmeraldDot(
    modifier: Modifier = Modifier,
    active: Boolean = true,
    pulse: Boolean = true,
    size: Dp = 7.5.dp,
    borderColor: Color? = null,
    borderWidth: Dp = 0.dp,
) {
    val p = LocalWorkBuddyPalette.current
    val coreColor = if (active) p.emerald else p.inkTertiary
    val shouldAnimate = active && pulse

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        if (shouldAnimate) {
            val infiniteTransition = rememberInfiniteTransition(label = "emerald-pulse")
            val progress by infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Restart,
                ),
                label = "emerald-pulse-t",
            )
            val haloScale = 0.85f + 1.05f * progress
            val haloAlpha = (1f - progress) * 0.42f
            Box(
                modifier = Modifier
                    .size(size)
                    .graphicsLayer {
                        scaleX = haloScale
                        scaleY = haloScale
                        alpha = haloAlpha
                    }
                    .clip(CircleShape)
                    .background(p.emerald),
            )
        }
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(coreColor)
                .then(
                    if (borderColor != null && borderWidth > 0.dp) {
                        Modifier.border(borderWidth, borderColor, CircleShape)
                    } else {
                        Modifier
                    },
                ),
        )
    }
}

@Composable
fun StatusDot(
    tone: StatusTone,
    modifier: Modifier = Modifier,
    size: Dp = 7.dp,
    pulse: Boolean = false,
) {
    if (pulse && tone == StatusTone.OK) {
        WorkBuddyEmeraldDot(active = true, pulse = true, size = size, modifier = modifier)
        return
    }
    val c = AgyPocketThemeTokens.colors
    val color = when (tone) {
        StatusTone.OK -> c.statusOk
        StatusTone.WARN -> c.statusWarn
        StatusTone.ERR -> c.statusErr
        StatusTone.MUTED -> c.textMuted
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(color),
    )
}

@Composable
fun StatusPill(
    tone: StatusTone,
    label: String,
    modifier: Modifier = Modifier,
) {
    val c = AgyPocketThemeTokens.colors
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
            .background(c.surfaceRaised)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        StatusDot(tone = tone, size = 6.dp)
        Text(
            text = label,
            color = c.textSecondary,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun BrandMark(
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
) {
    val p = LocalWorkBuddyPalette.current
    val corner = if (size >= 40.dp) 16.dp else 11.dp
    val shape = RoundedCornerShape(corner)

    Box(
        modifier = modifier
            .size(size)
            .shadow(
                elevation = if (p.isDark) 8.dp else 6.dp,
                shape = shape,
                ambientColor = p.ambientShadowColor,
                spotColor = p.spotShadowColor,
            )
            .clip(shape)
            .background(p.surface)
            .border(1.dp, p.subtleBorder, shape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Outlined.PhoneAndroid,
            contentDescription = "AgyPocket",
            tint = p.inkPrimary,
            modifier = Modifier.size(size * 0.52f),
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = size * 0.16f, bottom = size * 0.16f)
                .size(size * 0.20f)
                .clip(CircleShape)
                .background(p.emerald)
                .border(1.5.dp, p.surface, CircleShape),
        )
    }
}

/**
 * Clean borderless native mobile icon button (40dp circular touch target).
 */
@Composable
fun TopBarActionButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    enabled: Boolean = true,
    tint: Color? = null,
) {
    val c = AgyPocketThemeTokens.colors
    val bgColor = if (active && enabled) c.accentSoft else Color.Transparent
    val fgColor = when {
        !enabled -> c.textMuted.copy(alpha = 0.36f)
        tint != null -> tint
        active -> c.accent
        else -> c.textPrimary.copy(alpha = 0.82f)
    }

    Box(
        modifier = modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(bgColor)
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = fgColor,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
fun ThemeToggleButton(
    isDarkTheme: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TopBarActionButton(
        icon = if (isDarkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
        contentDescription = if (isDarkTheme) "切换为浅色主题" else "切换为深色主题",
        onClick = onToggle,
        modifier = modifier,
    )
}

/**
 * Iconic WorkBuddy asymmetric dual-bar drawer icon (long top bar, short bottom bar).
 */
@Composable
fun WorkBuddyDrawerIcon(
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    color: Color = LocalWorkBuddyPalette.current.inkPrimary,
    strokeWidth: Dp = 1.85.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val strokePx = strokeWidth.toPx()
        val left = this.size.width * (4.5f / 24f)
        val topY = this.size.height * (9.0f / 24f)
        val bottomY = this.size.height * (15.0f / 24f)
        val topRight = this.size.width * (19.5f / 24f)
        val bottomRight = this.size.width * (14.0f / 24f)

        drawLine(
            color = color,
            start = Offset(left, topY),
            end = Offset(topRight, topY),
            strokeWidth = strokePx,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(left, bottomY),
            end = Offset(bottomRight, bottomY),
            strokeWidth = strokePx,
            cap = StrokeCap.Round,
        )
    }
}

/**
 * 44dp ceramic floating circle button with gentle press scale and optional WorkBuddy drawer icon.
 */
@Composable
fun WorkBuddyCircleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    isDrawerMenu: Boolean = false,
    contentDescription: String? = null,
    size: Dp = 44.dp,
    iconSize: Dp = 20.dp,
    iconColor: Color? = null,
    enabled: Boolean = true,
    content: (@Composable () -> Unit)? = null,
) {
    val p = LocalWorkBuddyPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.93f else 1f,
        animationSpec = tween(durationMillis = 140, easing = WorkBuddyMotion.SpringEasing),
        label = "circle-btn-scale",
    )
    val fg = when {
        !enabled -> p.inkTertiary.copy(alpha = 0.45f)
        iconColor != null -> iconColor
        else -> p.inkPrimary
    }

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = if (p.isDark) 8.dp else 7.dp,
                shape = CircleShape,
                ambientColor = p.ambientShadowColor,
                spotColor = p.spotShadowColor,
            )
            .clip(CircleShape)
            .background(p.surface)
            .then(
                if (p.isDark) {
                    Modifier.border(1.dp, p.floatingControlBorderColor, CircleShape)
                } else {
                    Modifier
                },
            )
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        when {
            content != null -> content()
            isDrawerMenu -> WorkBuddyDrawerIcon(size = iconSize, color = fg)
            icon != null -> Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = fg,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

/**
 * 88x44 merged ceramic dual-action pill (e.g. New Chat + More, Refresh + Scan).
 */
@Composable
fun WorkBuddyDoublePillButton(
    onLeftClick: () -> Unit,
    onRightClick: () -> Unit,
    modifier: Modifier = Modifier,
    leftIcon: ImageVector? = Icons.Outlined.Edit,
    leftContentDescription: String? = null,
    leftEnabled: Boolean = true,
    leftContent: (@Composable () -> Unit)? = null,
    rightIcon: ImageVector? = Icons.Outlined.MoreHoriz,
    rightContentDescription: String? = null,
    rightEnabled: Boolean = true,
    rightContent: (@Composable () -> Unit)? = null,
    width: Dp = 88.dp,
    height: Dp = 44.dp,
) {
    val p = LocalWorkBuddyPalette.current
    val pillShape = RoundedCornerShape(WorkBuddyRadii.Pill)

    Row(
        modifier = modifier
            .size(width = width, height = height)
            .shadow(
                elevation = if (p.isDark) 8.dp else 7.dp,
                shape = pillShape,
                ambientColor = p.ambientShadowColor,
                spotColor = p.spotShadowColor,
            )
            .clip(pillShape)
            .background(p.surface)
            .then(
                if (p.isDark) {
                    Modifier.border(1.dp, p.floatingControlBorderColor, pillShape)
                } else {
                    Modifier
                },
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clickable(enabled = leftEnabled, onClick = onLeftClick),
            contentAlignment = Alignment.Center,
        ) {
            if (leftContent != null) {
                leftContent()
            } else if (leftIcon != null) {
                Icon(
                    imageVector = leftIcon,
                    contentDescription = leftContentDescription,
                    tint = if (leftEnabled) p.inkPrimary else p.inkTertiary.copy(alpha = 0.45f),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Box(
            modifier = Modifier
                .width(1.dp)
                .height((height - 24.dp).coerceAtLeast(12.dp))
                .background(p.hairline),
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clickable(enabled = rightEnabled, onClick = onRightClick),
            contentAlignment = Alignment.Center,
        ) {
            if (rightContent != null) {
                rightContent()
            } else if (rightIcon != null) {
                Icon(
                    imageVector = rightIcon,
                    contentDescription = rightContentDescription,
                    tint = if (rightEnabled) p.inkPrimary else p.inkTertiary.copy(alpha = 0.45f),
                    modifier = Modifier.size(19.dp),
                )
            }
        }
    }
}

/**
 * Borderless soft-fade top header curtain (80% solid canvas to prevent scrolled text bleed).
 */
@Composable
fun WorkBuddyTopFadeHeader(
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = WorkBuddyRadii.PagePadding,
    extraTopPadding: Dp = 8.dp,
    bottomFadePadding: Dp = 24.dp,
    transparentBackdrop: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val p = LocalWorkBuddyPalette.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(if (transparentBackdrop) Modifier else Modifier.background(p.topFadeBrush()))
            .statusBarsPadding()
            .padding(
                start = horizontalPadding,
                top = extraTopPadding,
                end = horizontalPadding,
                bottom = bottomFadePadding,
            ),
        content = content,
    )
}

/**
 * De-rainbowed 44dp neutral ceramic project avatar tile with optional pulsing emerald running dot.
 */
@Composable
fun WorkBuddyProjectAvatar(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    icon: ImageVector = Icons.Outlined.Folder,
    isRunning: Boolean = false,
    dotAtTopRight: Boolean = true,
    dotBorderColor: Color? = null,
    backgroundColor: Color? = null,
    iconColor: Color? = null,
) {
    val p = LocalWorkBuddyPalette.current
    val radius = (size * (WorkBuddyRadii.Avatar.value / 44f)).coerceIn(8.dp, 16.dp)
    val dotSize = if (size >= 40.dp) 10.dp else 9.dp

    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(radius))
                .background(backgroundColor ?: p.muted),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconColor ?: p.inkPrimary,
                modifier = Modifier.size(size * 0.46f),
            )
        }
        if (isRunning) {
            WorkBuddyEmeraldDot(
                active = true,
                pulse = true,
                size = dotSize,
                borderColor = dotBorderColor ?: p.surface,
                borderWidth = 2.dp,
                modifier = Modifier
                    .align(if (dotAtTopRight) Alignment.TopEnd else Alignment.BottomEnd)
                    .offset(x = 2.dp, y = if (dotAtTopRight) (-2).dp else 2.dp),
            )
        }
    }
}

@Immutable
data class WorkBuddySegmentItem<T>(
    val value: T,
    val label: String,
    val icon: ImageVector? = null,
)

/**
 * Sliding ceramic segmented control reusable across Monitor, Workspace, and Companion Settings.
 */
@Composable
fun <T> WorkBuddySegmentedControl(
    items: List<WorkBuddySegmentItem<T>>,
    value: T,
    onValueChange: (T) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    if (items.isEmpty()) return
    val p = LocalWorkBuddyPalette.current
    val selectedIndex = items.indexOfFirst { it.value == value }.coerceIn(0, items.lastIndex)
    val height = if (compact) 30.dp else 36.dp
    val outerRadius = if (compact) 10.dp else WorkBuddyRadii.Segmented
    val innerRadius = if (compact) 8.dp else WorkBuddyRadii.SegmentedItem
    val thumbShape = RoundedCornerShape(innerRadius)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(outerRadius))
            .background(p.muted)
            .padding(3.dp),
    ) {
        val segWidth = maxWidth / items.size
        val thumbOffset by animateDpAsState(
            targetValue = segWidth * selectedIndex,
            animationSpec = tween(durationMillis = 240, easing = WorkBuddyMotion.SpringEasing),
            label = "segment-thumb-offset",
        )

        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .width(segWidth)
                .fillMaxHeight()
                .then(
                    if (p.isDark) {
                        Modifier
                    } else {
                        Modifier.shadow(
                            elevation = 2.dp,
                            shape = thumbShape,
                            ambientColor = Color(0x14000000),
                            spotColor = Color(0x18000000),
                        )
                    },
                )
                .clip(thumbShape)
                .background(p.surface),
        )

        Row(modifier = Modifier.fillMaxSize()) {
            items.forEach { item ->
                val selected = item.value == value
                val fg by animateColorAsState(
                    targetValue = if (selected) p.inkPrimary else p.inkSecondary,
                    animationSpec = tween(180),
                    label = "segment-fg",
                )
                val interaction = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                            onClick = { onValueChange(item.value) },
                        )
                        .padding(horizontal = if (compact) 6.dp else 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (item.icon != null) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = null,
                            tint = fg,
                            modifier = Modifier.size(if (compact) 13.dp else 14.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(
                        text = item.label,
                        color = fg,
                        fontSize = if (compact) 11.5.sp else 12.5.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        style = TabularNumStyle,
                    )
                }
            }
        }
    }
}

/**
 * Near-full-width floating ceramic pill bottom navigation bar (`left/right = 16.dp`, `height = 54.dp`)
 * with 3 equal horizontal "icon + text" tabs, silky ink-black (or dark inverse white) solid sliding
 * indicator capsule, emerald running dot badge, and bottom soft transparent fade veil.
 */
@Composable
fun WorkBuddyFloatingNavBar(
    activeTab: MainTab,
    navigationMode: HomeNavigationMode,
    hasRunningConversation: Boolean,
    onSelectTab: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
    includeBottomVeil: Boolean = true,
) {
    val p = LocalWorkBuddyPalette.current
    val bottomOffset = rememberFloatingNavBarBottomOffset()
    val activeIdx = when (activeTab) {
        MainTab.MESSAGES -> 0
        MainTab.MONITOR -> 1
        MainTab.SETTINGS -> 2
    }
    val primaryLabel = navigationMode.homeTabLabel
    val primaryIcon = if (navigationMode == HomeNavigationMode.DRAWER) {
        Icons.Outlined.ChatBubbleOutline
    } else {
        Icons.Outlined.GridView
    }
    val pillShape = RoundedCornerShape(WorkBuddyRadii.Pill)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(bottomOffset + WorkBuddyFloatingNavBarDefaults.BarHeight + 22.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        if (includeBottomVeil) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(p.bottomNavVeilBrush()),
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = WorkBuddyFloatingNavBarDefaults.HorizontalMargin,
                    end = WorkBuddyFloatingNavBarDefaults.HorizontalMargin,
                    bottom = bottomOffset,
                )
                .height(WorkBuddyFloatingNavBarDefaults.BarHeight)
                .shadow(
                    elevation = if (p.isDark) 16.dp else 11.dp,
                    shape = pillShape,
                    ambientColor = p.ambientShadowColor,
                    spotColor = p.spotShadowColor,
                )
                .clip(pillShape)
                .background(p.surface.copy(alpha = if (p.isDark) 0.94f else 0.97f))
                .border(
                    width = 1.dp,
                    color = if (p.isDark) Color(0x17FFFFFF) else Color(0x0C000000),
                    shape = pillShape,
                )
                .padding(5.dp),
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val tabWidth = maxWidth / 3f
                val sliderOffset by animateDpAsState(
                    targetValue = tabWidth * activeIdx,
                    animationSpec = tween(durationMillis = 280, easing = WorkBuddyMotion.SpringEasing),
                    label = "floating-nav-slider",
                )

                // Solid ink-black (light) / ceramic-white (dark) sliding active pill
                Box(
                    modifier = Modifier
                        .offset(x = sliderOffset)
                        .width(tabWidth)
                        .fillMaxHeight()
                        .shadow(
                            elevation = 3.dp,
                            shape = pillShape,
                            ambientColor = Color(0x24000000),
                            spotColor = Color(0x28000000),
                        )
                        .clip(pillShape)
                        .background(p.btnPrimaryBg),
                )

                Row(modifier = Modifier.fillMaxSize()) {
                    FloatingNavPillItem(
                        label = primaryLabel,
                        icon = primaryIcon,
                        selected = activeTab == MainTab.MESSAGES,
                        showEmeraldDot = hasRunningConversation,
                        onClick = { onSelectTab(MainTab.MESSAGES) },
                        modifier = Modifier.weight(1f),
                    )
                    FloatingNavPillItem(
                        label = "监控",
                        icon = Icons.Outlined.Schedule,
                        selected = activeTab == MainTab.MONITOR,
                        showEmeraldDot = false,
                        onClick = { onSelectTab(MainTab.MONITOR) },
                        modifier = Modifier.weight(1f),
                    )
                    FloatingNavPillItem(
                        label = "伴侣",
                        icon = Icons.Outlined.DesktopWindows,
                        selected = activeTab == MainTab.SETTINGS,
                        showEmeraldDot = false,
                        onClick = { onSelectTab(MainTab.SETTINGS) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun FloatingNavPillItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    showEmeraldDot: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = LocalWorkBuddyPalette.current
    val fg by animateColorAsState(
        targetValue = if (selected) p.btnPrimaryInk else p.inkSecondary,
        animationSpec = tween(200),
        label = "nav-pill-fg",
    )
    val dotBorder by animateColorAsState(
        targetValue = if (selected) p.btnPrimaryBg else p.surface,
        animationSpec = tween(220),
        label = "nav-pill-dot-border",
    )
    val interaction = remember { MutableInteractionSource() }

    Row(
        modifier = modifier
            .fillMaxHeight()
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            ),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = fg,
                modifier = Modifier.size(18.dp),
            )
            if (showEmeraldDot) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 3.dp, y = (-2).dp)
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(p.emerald)
                        .border(1.5.dp, dotBorder, CircleShape),
                )
            }
        }
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            color = fg,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            letterSpacing = 0.1.sp,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/**
 * Light/Dark adaptive WorkBuddy ceramic task-completed top floating banner.
 */
@Composable
fun WorkBuddyTaskCompletedBanner(
    banner: TaskCompletedBanner,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = LocalWorkBuddyPalette.current
    val cardShape = RoundedCornerShape(WorkBuddyRadii.Card)
    val titleText = banner.title.trim().ifEmpty { "电脑端任务" }
    val subText = listOfNotNull(
        banner.projectName.trim().takeIf { it.isNotEmpty() },
        banner.preview.trim().ifEmpty { "点击直达对应会话查看结果" },
    ).joinToString(" · ")

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (p.isDark) 18.dp else 12.dp,
                shape = cardShape,
                ambientColor = p.ambientShadowColor,
                spotColor = p.spotShadowColor,
            )
            .clip(cardShape)
            .clickable(onClick = onOpen),
        shape = cardShape,
        color = p.surface,
        border = BorderStroke(1.dp, p.sheetBorderColor),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 13.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(p.emeraldSoft),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = null,
                    tint = p.emerald,
                    modifier = Modifier.size(18.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "任务已完成 · $titleText",
                    color = p.inkPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subText,
                    color = p.inkSecondary,
                    fontSize = 11.5.sp,
                    lineHeight = 15.5.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(p.btnPrimaryBg)
                    .clickable(onClick = onOpen)
                    .padding(horizontal = 11.dp, vertical = 6.dp),
            ) {
                Text(
                    text = "查看",
                    color = p.btnPrimaryInk,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    softWrap = false,
                )
            }
            BannerCloseCircle(onClick = onDismiss)
        }
    }
}

/**
 * Light/Dark adaptive WorkBuddy ceramic OTA update floating banner.
 * Preserves LAN/GitHub streaming download progress & SHA-256 status as well as Store compliance state.
 */
@Composable
fun WorkBuddyAppUpdateBanner(
    updateState: AppUpdateUiState,
    onInstall: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val rel = updateState.availableRelease ?: return
    val p = LocalWorkBuddyPalette.current
    val cardShape = RoundedCornerShape(WorkBuddyRadii.Card)
    val isStoreCompliant = updateState.isStoreLocked || rel.channel == UpdateChannel.STORE

    val title = if (rel.channel == UpdateChannel.LAN) {
        "局域网发现新版本 v${rel.versionName}${if (rel.sizeLabel.isNotBlank()) " (${rel.sizeLabel})" else ""}"
    } else {
        "发现新版本 v${rel.versionName}"
    }

    val sub = when {
        updateState.isDownloading ->
            updateState.statusMessage.ifBlank { "正在流式下载安装包…" }
        isStoreCompliant ->
            "当前为商店分发版，请前往应用商店检查更新"
        else ->
            rel.releaseNotes.ifBlank { "局域网高速直连 · 下载后自动校验 SHA-256" }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (p.isDark) 18.dp else 12.dp,
                shape = cardShape,
                ambientColor = p.ambientShadowColor,
                spotColor = p.spotShadowColor,
            ),
        shape = cardShape,
        color = p.surface,
        border = BorderStroke(1.dp, p.sheetBorderColor),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 13.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(if (updateState.isDownloading) p.emeraldSoft else p.muted),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Download,
                        contentDescription = null,
                        tint = if (updateState.isDownloading) p.emerald else p.inkPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = title,
                        color = p.inkPrimary,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TabularNumStyle,
                    )
                    Text(
                        text = sub,
                        color = p.inkSecondary,
                        fontSize = 11.5.sp,
                        lineHeight = 15.5.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!updateState.isDownloading) {
                    BannerCloseCircle(onClick = onDismiss)
                }
            }

            if (updateState.isDownloading) {
                val trackModifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
                if (updateState.downloadProgress > 0f) {
                    LinearProgressIndicator(
                        progress = { updateState.downloadProgress },
                        modifier = trackModifier,
                        color = p.emerald,
                        trackColor = p.muted,
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = trackModifier,
                        color = p.emerald,
                        trackColor = p.muted,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = updateState.statusMessage.ifBlank { "正在下载…" },
                        color = p.inkSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TabularNumStyle,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "SHA-256 校验就绪",
                        color = p.inkSecondary,
                        fontSize = 11.sp,
                        softWrap = false,
                    )
                }
            } else if (isStoreCompliant) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
                        .background(p.warnAmberSoft)
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = "应用商店分发版已禁用应用内侧载安装",
                        color = p.warnAmber,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(p.btnPrimaryBg)
                            .clickable(onClick = onInstall)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = "前往应用商店",
                            color = p.btnPrimaryInk,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            softWrap = false,
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.End),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(p.muted)
                            .clickable(onClick = onDismiss)
                            .padding(horizontal = 11.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = "稍后",
                            color = p.inkPrimary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            softWrap = false,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(p.btnPrimaryBg)
                            .clickable(onClick = onInstall)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = "立即更新",
                            color = p.btnPrimaryInk,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BannerCloseCircle(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = LocalWorkBuddyPalette.current
    Box(
        modifier = modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(p.muted)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Outlined.Close,
            contentDescription = "关闭",
            tint = p.inkSecondary,
            modifier = Modifier.size(14.dp),
        )
    }
}

/**
 * Reusable ceramic read-only Delivery Queue (`/api/queue`) & Desktop Safety Status bottom sheet.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WorkBuddyQueueSheet(
    state: AgyPocketUiState,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit,
) {
    val p = LocalWorkBuddyPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val clients = state.connectedClients
    val items = state.queueItems

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = p.surface,
        contentColor = p.inkPrimary,
        scrimColor = p.scrimModal,
        shape = RoundedCornerShape(topStart = WorkBuddyRadii.Sheet, topEnd = WorkBuddyRadii.Sheet),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 6.dp)
                    .width(38.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
                    .background(p.mutedStrong),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "送达队列与安全态（只读）",
                        color = p.inkPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${state.connectedClientsCount} 台在线 · 最近 ${items.size} 条记录",
                        color = p.inkSecondary,
                        fontSize = 11.5.sp,
                        style = TabularNumStyle,
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(p.muted)
                        .clickable(enabled = !state.isLoadingQueue, onClick = onRefresh)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = if (state.isLoadingQueue) "刷新中…" else "刷新",
                        color = p.inkPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        softWrap = false,
                    )
                }
                Spacer(Modifier.width(6.dp))
                BannerCloseCircle(onClick = onDismiss)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                SafetyStatusTile(
                    label = "允许手机发送",
                    enabled = state.allowMobileSend,
                    modifier = Modifier.weight(1f),
                )
                SafetyStatusTile(
                    label = "面板自动注入",
                    enabled = state.autoInjectOnPanel,
                    modifier = Modifier.weight(1f),
                )
                SafetyStatusTile(
                    label = "等待桌面空闲",
                    enabled = state.waitUntilDesktopIdle,
                    enabledLabel = "防误注开启",
                    modifier = Modifier.weight(1f),
                )
            }

            if (clients.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "在线客户端",
                        color = p.inkSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        clients.forEach { cl ->
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(p.canvas)
                                    .border(1.dp, p.subtleBorder, RoundedCornerShape(10.dp))
                                    .padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                WorkBuddyEmeraldDot(active = true, pulse = false, size = 6.dp)
                                Text(
                                    text = "${cl.clientName} (${cl.deviceType})",
                                    color = p.inkPrimary,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = "最近送达记录 (/api/queue)",
                color = p.inkSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            )

            if (items.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(p.canvas)
                        .border(1.dp, p.subtleBorder, RoundedCornerShape(14.dp))
                        .padding(vertical = 22.dp, horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "当前暂无排队或近期送达记录",
                        color = p.inkSecondary,
                        fontSize = 12.5.sp,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 4.dp),
                ) {
                    items(items, key = { it.id }) { item ->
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
                        val meta = listOf(
                            item.conversationTitle,
                            item.clientName,
                            formatRelativeTime(item.createdAt),
                        ).filter { it.isNotBlank() }.joinToString(" · ")

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(p.canvas)
                                .border(1.dp, p.subtleBorder, RoundedCornerShape(14.dp))
                                .padding(11.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = item.previewText.ifBlank { "(图片消息)" },
                                    color = p.inkPrimary,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
                                        .background(pillBg)
                                        .padding(horizontal = 7.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = stateText,
                                        color = pillFg,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        softWrap = false,
                                    )
                                }
                            }
                            if (meta.isNotBlank()) {
                                Text(
                                    text = meta,
                                    color = p.inkSecondary,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SafetyStatusTile(
    label: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    enabledLabel: String = "已开启",
) {
    val p = LocalWorkBuddyPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(p.canvas)
            .border(1.dp, p.subtleBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(
            text = label,
            color = p.inkSecondary,
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = if (enabled) enabledLabel else "已关闭",
            color = if (enabled) p.emerald else p.inkTertiary,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun DeliveryStatusChip(
    item: DeliveryItem,
    modifier: Modifier = Modifier,
) {
    val c = AgyPocketThemeTokens.colors
    val posSuffix = if (item.queuePosition > 0) "（第 ${item.queuePosition} 位）" else ""
    val (color, icon, label) = when (item.status) {
        "queued" -> Triple(
            c.statusWarn,
            Icons.Outlined.Schedule,
            when {
                item.waitReason == "desktop_busy" ->
                    "当前会话执行中，已排队${posSuffix}，完成后自动原位发送"
                item.waitReason == "target_panel_offline" ->
                    "目标会话空闲，请在电脑切换到该窗口并打开 AgyPocket 面板即可秒发（严禁误注其他窗口）"
                item.waitReason == "manual_approval" ->
                    "已入队${posSuffix}，等待电脑端确认注入"
                item.continuationMode == "relay" ->
                    "已入队${posSuffix}，等待开启接力续写"
                else ->
                    "已入队${posSuffix}，等待电脑侧边栏发送"
            },
        )
        "dispatching" -> Triple(c.statusWarn, Icons.Outlined.Schedule, "正在送入电脑对话")
        "delivered" -> Triple(
            c.statusOk,
            Icons.Outlined.Check,
            if (item.continuationMode == "relay") "已送达（接力续写会话）" else "已送达电脑对话",
        )
        "failed" -> Triple(c.statusErr, Icons.Outlined.ErrorOutline, "送达失败：${item.error.ifBlank { "未知错误" }}")
        "cancelled" -> Triple(c.statusErr, Icons.Outlined.ErrorOutline, "已在电脑端取消")
        else -> Triple(c.textSecondary, Icons.Outlined.Schedule, item.status)
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
            .background(color.copy(alpha = if (c.isDark) 0.14f else 0.10f))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(13.dp),
        )
        Text(
            text = label,
            color = color,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

fun formatRelativeTime(iso: String, nowInstant: Instant = Instant.now()): String {
    if (iso.isBlank()) return ""
    val instant = runCatching { Instant.parse(iso) }.getOrNull() ?: return ""
    val diffSeconds = Duration.between(instant, nowInstant).seconds
    if (diffSeconds < 60) return "刚刚"
    if (diffSeconds < 3600) return "${diffSeconds / 60}m"
    if (diffSeconds < 86400) return "${diffSeconds / 3600}h"
    val localDate = instant.atZone(ZoneId.systemDefault()).toLocalDate()
    return "${localDate.monthValue}/${localDate.dayOfMonth}"
}

fun formatShortPath(paths: List<String>): String {
    if (paths.isEmpty()) return "本地对话记录"
    val first = paths.first().replace('\\', '/')
    val parts = first.split('/').filter { it.isNotEmpty() }
    return if (parts.size >= 2) parts.takeLast(2).joinToString("/") else first
}
