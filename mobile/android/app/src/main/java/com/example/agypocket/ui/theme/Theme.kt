package com.example.agypocket.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

val LocalAgyPocketColors = staticCompositionLocalOf { LightAgyPocketColors }
val LocalWorkBuddyPalette = staticCompositionLocalOf { LightWorkBuddyPalette }

object AgyPocketThemeTokens {
    val colors: AgyPocketColors
        @Composable
        get() = LocalAgyPocketColors.current

    val workBuddy: WorkBuddyPalette
        @Composable
        get() = LocalWorkBuddyPalette.current
}

@Composable
fun AgyPocketTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) DarkAgyPocketColors else LightAgyPocketColors
    val palette = if (darkTheme) DarkWorkBuddyPalette else LightWorkBuddyPalette

    val materialScheme = if (darkTheme) {
        darkColorScheme(
            primary = palette.emerald,
            onPrimary = palette.inkInverse,
            secondary = palette.inkSecondary,
            background = palette.canvas,
            onBackground = palette.inkPrimary,
            surface = palette.surface,
            onSurface = palette.inkPrimary,
            surfaceVariant = palette.muted,
            onSurfaceVariant = palette.inkSecondary,
            outline = palette.hairline,
            error = palette.dangerRed,
        )
    } else {
        lightColorScheme(
            primary = palette.emerald,
            onPrimary = palette.inkInverse,
            secondary = palette.inkSecondary,
            background = palette.canvas,
            onBackground = palette.inkPrimary,
            surface = palette.surface,
            onSurface = palette.inkPrimary,
            surfaceVariant = palette.muted,
            onSurfaceVariant = palette.inkSecondary,
            outline = palette.hairline,
            error = palette.dangerRed,
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !darkTheme
            insetsController.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    CompositionLocalProvider(
        LocalAgyPocketColors provides colors,
        LocalWorkBuddyPalette provides palette,
    ) {
        MaterialTheme(
            colorScheme = materialScheme,
            typography = AgyPocketTypography,
            content = content,
        )
    }
}
