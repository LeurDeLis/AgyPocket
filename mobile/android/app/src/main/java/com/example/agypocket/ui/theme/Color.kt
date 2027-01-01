package com.example.agypocket.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Shared WorkBuddy ceramic spring motion curve.
 */
object WorkBuddyMotion {
    val SpringEasing = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)
}

/**
 * Shared geometry & corner-radius tokens across all WorkBuddy native Compose screens.
 */
object WorkBuddyRadii {
    val PagePadding: Dp = 16.dp
    val Card: Dp = 20.dp
    val CardLarge: Dp = 22.dp
    val DrawerCanvas: Dp = 28.dp
    val Composer: Dp = 28.dp
    val ComposerExpanded: Dp = 24.dp
    val UserBubble: Dp = 20.dp
    val Avatar: Dp = 12.dp
    val Segmented: Dp = 12.dp
    val SegmentedItem: Dp = 9.dp
    val FoldBlock: Dp = 14.dp
    val CodeBlock: Dp = 16.dp
    val Input: Dp = 13.dp
    val Sheet: Dp = 26.dp
    val Pill: Dp = 999.dp
}

/**
 * First-class WorkBuddy Ceramic (Light) + Inkstone (Dark) design system palette.
 */
@Immutable
data class WorkBuddyPalette(
    val isDark: Boolean,
    val canvas: Color,
    val surface: Color,
    val bubbleUser: Color,
    val muted: Color,
    val mutedStrong: Color,
    val codeBg: Color,
    val codeHeaderBg: Color,
    val codeText: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkTertiary: Color,
    val inkInverse: Color,
    val btnPrimaryBg: Color,
    val btnPrimaryInk: Color,
    val hairline: Color,
    val subtleBorder: Color,
    val emerald: Color,
    val emeraldBright: Color,
    val emeraldSoft: Color,
    val linkBlue: Color,
    val linkBlueSoft: Color,
    val warnAmber: Color,
    val warnAmberSoft: Color,
    val dangerRed: Color,
    val dangerRedSoft: Color,
    val subagentSlate: Color,
    val subagentSlateSoft: Color,
    val scrim: Color,
    val scrimModal: Color,
) {
    val cardBorderColor: Color
        get() = if (isDark) Color(0x12FFFFFF) else subtleBorder

    val floatingControlBorderColor: Color
        get() = if (isDark) Color(0x14FFFFFF) else Color(0x0B000000)

    val composerBorderColor: Color
        get() = if (isDark) Color(0x16FFFFFF) else Color(0x0B000000)

    val sheetBorderColor: Color
        get() = if (isDark) Color(0x17FFFFFF) else subtleBorder

    val ambientShadowColor: Color
        get() = if (isDark) Color(0x8A000000) else Color(0x20000000)

    val spotShadowColor: Color
        get() = if (isDark) Color(0xB0000000) else Color(0x2E000000)

    /**
     * Borderless top header soft-fade curtain (80% solid canvas to prevent scrolled text bleed).
     */
    fun topFadeBrush(): Brush = Brush.verticalGradient(
        0.0f to canvas,
        0.80f to canvas,
        0.90f to canvas.copy(alpha = 0.88f),
        1.0f to canvas.copy(alpha = 0f),
    )

    /**
     * Bottom soft transparent veil beneath the near-full-width floating nav pill.
     */
    fun bottomNavVeilBrush(): Brush = Brush.verticalGradient(
        0.0f to canvas.copy(alpha = 0f),
        0.42f to canvas.copy(alpha = 0.76f),
        0.78f to canvas,
        1.0f to canvas,
    )

    /**
     * Soft bottom veil behind the floating chat composer (prevents text bleed above nav bar).
     */
    fun composerVeilBrush(): Brush = Brush.verticalGradient(
        0.0f to canvas.copy(alpha = 0f),
        0.14f to canvas.copy(alpha = 0.62f),
        0.24f to canvas.copy(alpha = 0.92f),
        0.34f to canvas,
        1.0f to canvas,
    )
}

val LightWorkBuddyPalette = WorkBuddyPalette(
    isDark = false,
    canvas = Color(0xFFF8F8F8),
    surface = Color(0xFFFFFFFF),
    bubbleUser = Color(0xFFEAEAEA),
    muted = Color(0xFFF0F0F0),
    mutedStrong = Color(0xFFE5E5E5),
    codeBg = Color(0xFF17191E),
    codeHeaderBg = Color(0xFF1F2229),
    codeText = Color(0xFFE5E9F0),
    inkPrimary = Color(0xFF1E1E1E),
    inkSecondary = Color(0xFF7A7A7A),
    inkTertiary = Color(0xFF9B9B9B),
    inkInverse = Color(0xFFFFFFFF),
    btnPrimaryBg = Color(0xFF1E1E1E),
    btnPrimaryInk = Color(0xFFFFFFFF),
    hairline = Color(0xFFEDEDED),
    subtleBorder = Color(0x11000000),
    emerald = Color(0xFF00A885),
    emeraldBright = Color(0xFF03BF98),
    emeraldSoft = Color(0x1C00A885),
    linkBlue = Color(0xFF4468B9),
    linkBlueSoft = Color(0x1C4468B9),
    warnAmber = Color(0xFFD97706),
    warnAmberSoft = Color(0x1FD97706),
    dangerRed = Color(0xFFE6595A),
    dangerRedSoft = Color(0x1FE6595A),
    subagentSlate = Color(0xFF5B708B),
    subagentSlateSoft = Color(0x245B708B),
    scrim = Color(0x290F1012),
    scrimModal = Color(0x570F1012),
)

val DarkWorkBuddyPalette = WorkBuddyPalette(
    isDark = true,
    canvas = Color(0xFF0F1012),
    surface = Color(0xFF1A1B1E),
    bubbleUser = Color(0xFF26282E),
    muted = Color(0xFF222429),
    mutedStrong = Color(0xFF2C2F36),
    codeBg = Color(0xFF121418),
    codeHeaderBg = Color(0xFF1A1D23),
    codeText = Color(0xFFE5E9F0),
    inkPrimary = Color(0xFFF2F3F5),
    inkSecondary = Color(0xFF9196A1),
    inkTertiary = Color(0xFF6C717D),
    inkInverse = Color(0xFF141518),
    btnPrimaryBg = Color(0xFFF2F3F5),
    btnPrimaryInk = Color(0xFF141518),
    hairline = Color(0x14FFFFFF),
    subtleBorder = Color(0x14FFFFFF),
    emerald = Color(0xFF10C89E),
    emeraldBright = Color(0xFF1AD9AD),
    emeraldSoft = Color(0x2410C89E),
    linkBlue = Color(0xFF6E95EB),
    linkBlueSoft = Color(0x266E95EB),
    warnAmber = Color(0xFFF59E0B),
    warnAmberSoft = Color(0x26F59E0B),
    dangerRed = Color(0xFFF87171),
    dangerRedSoft = Color(0x26F87171),
    subagentSlate = Color(0xFF8DA2BC),
    subagentSlateSoft = Color(0x268DA2BC),
    scrim = Color(0x61000000),
    scrimModal = Color(0x8F000000),
)

/**
 * Backward-compatible color tokens mapped 1:1 to WorkBuddy Ceramic (Light) & Inkstone (Dark).
 */
@Immutable
data class AgyPocketColors(
    val isDark: Boolean,
    val bg: Color,
    val chatBg: Color,
    val surface: Color,
    val surfaceRaised: Color,
    val surfaceSubtle: Color,
    val surfaceHover: Color,
    val border: Color,
    val borderStrong: Color,
    val shadowColor: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accent: Color,
    val accentInk: Color,
    val accentSoft: Color,
    val accentBorder: Color,
    val userBubble: Color,
    val userBubbleText: Color,
    val userBubbleBorder: Color,
    val codeBg: Color,
    val codeHeaderBg: Color,
    val codeText: Color,
    val inlineCodeBg: Color,
    val statusOk: Color,
    val statusWarn: Color,
    val statusErr: Color,
    val btnPrimaryBg: Color,
    val btnPrimaryFg: Color,
) {
    val workBuddy: WorkBuddyPalette
        get() = if (isDark) DarkWorkBuddyPalette else LightWorkBuddyPalette

    val linkBlue: Color
        get() = workBuddy.linkBlue

    val subagentSlate: Color
        get() = workBuddy.subagentSlate

    val hairline: Color
        get() = workBuddy.hairline
}

/**
 * WorkBuddy Ceramic Light palette (backward-compatible AgyPocketColors mapping).
 */
val LightAgyPocketColors = AgyPocketColors(
    isDark = false,
    bg = Color(0xFFF8F8F8),
    chatBg = Color(0xFFF8F8F8),
    surface = Color(0xFFFFFFFF),
    surfaceRaised = Color(0xFFF0F0F0),
    surfaceSubtle = Color(0xFFF4F4F4),
    surfaceHover = Color(0xFFE5E5E5),
    border = Color(0xFFEDEDED),
    borderStrong = Color(0x1C1E1E1E),
    shadowColor = Color(0x14000000),
    textPrimary = Color(0xFF1E1E1E),
    textSecondary = Color(0xFF7A7A7A),
    textMuted = Color(0xFF9B9B9B),
    accent = Color(0xFF00A885),
    accentInk = Color(0xFFFFFFFF),
    accentSoft = Color(0x1C00A885),
    accentBorder = Color(0x4700A885),
    userBubble = Color(0xFFEAEAEA),
    userBubbleText = Color(0xFF1E1E1E),
    userBubbleBorder = Color.Transparent,
    codeBg = Color(0xFF17191E),
    codeHeaderBg = Color(0xFF1F2229),
    codeText = Color(0xFFE5E9F0),
    inlineCodeBg = Color(0xFFF0F0F0),
    statusOk = Color(0xFF00A885),
    statusWarn = Color(0xFFD97706),
    statusErr = Color(0xFFE6595A),
    btnPrimaryBg = Color(0xFF1E1E1E),
    btnPrimaryFg = Color(0xFFFFFFFF),
)

/**
 * WorkBuddy Inkstone Dark palette (backward-compatible AgyPocketColors mapping).
 */
val DarkAgyPocketColors = AgyPocketColors(
    isDark = true,
    bg = Color(0xFF0F1012),
    chatBg = Color(0xFF0F1012),
    surface = Color(0xFF1A1B1E),
    surfaceRaised = Color(0xFF222429),
    surfaceSubtle = Color(0xFF16171A),
    surfaceHover = Color(0xFF2C2F36),
    border = Color(0x14FFFFFF),
    borderStrong = Color(0x1FFFFFFF),
    shadowColor = Color.Transparent,
    textPrimary = Color(0xFFF2F3F5),
    textSecondary = Color(0xFF9196A1),
    textMuted = Color(0xFF6C717D),
    accent = Color(0xFF10C89E),
    accentInk = Color(0xFF141518),
    accentSoft = Color(0x2410C89E),
    accentBorder = Color(0x4D10C89E),
    userBubble = Color(0xFF26282E),
    userBubbleText = Color(0xFFF2F3F5),
    userBubbleBorder = Color.Transparent,
    codeBg = Color(0xFF121418),
    codeHeaderBg = Color(0xFF1A1D23),
    codeText = Color(0xFFE5E9F0),
    inlineCodeBg = Color(0xFF222429),
    statusOk = Color(0xFF10C89E),
    statusWarn = Color(0xFFF59E0B),
    statusErr = Color(0xFFF87171),
    btnPrimaryBg = Color(0xFFF2F3F5),
    btnPrimaryFg = Color(0xFF141518),
)
