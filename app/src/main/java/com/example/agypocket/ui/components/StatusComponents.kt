package com.example.agypocket.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.agypocket.data.model.DeliveryItem
import com.example.agypocket.ui.theme.AgyPocketThemeTokens
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

enum class StatusTone {
    OK,
    WARN,
    ERR,
    MUTED,
}

@Composable
fun StatusDot(
    tone: StatusTone,
    modifier: Modifier = Modifier,
    size: Dp = 7.dp,
) {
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
            .clip(RoundedCornerShape(999.dp))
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
    val c = AgyPocketThemeTokens.colors
    val tileBg = if (c.isDark) c.surfaceRaised else Color(0xFF111317)
    val iconTint = if (c.isDark) c.accent else Color(0xFF2DD4BF)
    val corner = if (size >= 40.dp) 14.dp else 10.dp

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(corner))
            .background(tileBg),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Outlined.PhoneAndroid,
            contentDescription = "AgyPocket",
            tint = iconTint,
            modifier = Modifier.size(size * 0.54f),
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
        else -> c.textPrimary.copy(alpha = 0.78f)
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
        contentDescription = if (isDarkTheme) "切换为白色主题" else "切换为深色主题",
        onClick = onToggle,
        modifier = modifier,
    )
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
                    "电脑任务执行中，已排队${posSuffix}，完成后自动发送"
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
            .clip(RoundedCornerShape(999.dp))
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
