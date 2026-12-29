package com.aura.music.core.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

@Immutable
data class AuraExtendedColors(
    val accent: AccentTheme,
    val isDark: Boolean,
    val isAmoled: Boolean,
    val screenBackground: Color,
    val cardSurface: Color,
    val elevatedSurface: Color,
    val hairlineBorder: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val accentPrimary: Color,
    val accentBright: Color,
    val accentContainer: Color,
    val onAccent: Color,
    val danger: Color,
    val dangerContainer: Color,
    val navBarSurface: Color
)

val LocalAuraColors = staticCompositionLocalOf {
    buildExtendedColors(AccentTheme.ORANGE, isDark = true, isAmoled = true)
}

fun buildExtendedColors(
    accent: AccentTheme,
    isDark: Boolean,
    isAmoled: Boolean
): AuraExtendedColors {
    return if (isDark) {
        val bg = if (isAmoled) Color(0xFF000000) else Color(0xFF0F1013)
        val card = if (isAmoled) Color(0xFF121215) else Color(0xFF191A1F)
        val elevated = if (isAmoled) Color(0xFF1B1B1F) else Color(0xFF23242B)
        val border = if (isAmoled) Color(0xFF24242A) else Color(0xFF2E3038)
        AuraExtendedColors(
            accent = accent,
            isDark = true,
            isAmoled = isAmoled,
            screenBackground = bg,
            cardSurface = card,
            elevatedSurface = elevated,
            hairlineBorder = border,
            textPrimary = Color(0xFFFFFFFF),
            textSecondary = Color(0xFFA0A0AA),
            textTertiary = Color(0xFF6B6B76),
            accentPrimary = accent.primary,
            accentBright = accent.bright,
            accentContainer = accent.darkContainer,
            onAccent = accent.onPrimary,
            danger = Color(0xFFEF4444),
            dangerContainer = Color(0xFF331114),
            navBarSurface = if (isAmoled) Color(0xFF0A0A0C) else Color(0xFF14151A)
        )
    } else {
        AuraExtendedColors(
            accent = accent,
            isDark = false,
            isAmoled = false,
            screenBackground = Color(0xFFF6F6F9),
            cardSurface = Color(0xFFFFFFFF),
            elevatedSurface = Color(0xFFEDEDF2),
            hairlineBorder = Color(0xFFE0E0E8),
            textPrimary = Color(0xFF111114),
            textSecondary = Color(0xFF5D5D69),
            textTertiary = Color(0xFF8C8C99),
            accentPrimary = accent.primary,
            accentBright = accent.bright,
            accentContainer = accent.lightContainer,
            onAccent = accent.onPrimary,
            danger = Color(0xFFDC2626),
            dangerContainer = Color(0xFFFEE2E2),
            navBarSurface = Color(0xFFFFFFFF)
        )
    }
}

private fun buildMaterialScheme(ext: AuraExtendedColors): ColorScheme {
    return if (ext.isDark) {
        darkColorScheme(
            primary = ext.accentPrimary,
            onPrimary = ext.onAccent,
            primaryContainer = ext.accentContainer,
            onPrimaryContainer = ext.accentBright,
            secondary = ext.accentBright,
            onSecondary = ext.onAccent,
            secondaryContainer = ext.elevatedSurface,
            onSecondaryContainer = ext.textPrimary,
            background = ext.screenBackground,
            onBackground = ext.textPrimary,
            surface = ext.screenBackground,
            onSurface = ext.textPrimary,
            surfaceVariant = ext.cardSurface,
            onSurfaceVariant = ext.textSecondary,
            surfaceContainerLowest = ext.screenBackground,
            surfaceContainerLow = ext.cardSurface,
            surfaceContainer = ext.cardSurface,
            surfaceContainerHigh = ext.elevatedSurface,
            surfaceContainerHighest = ext.elevatedSurface,
            outline = ext.hairlineBorder,
            outlineVariant = ext.hairlineBorder,
            error = ext.danger,
            onError = Color.White,
            errorContainer = ext.dangerContainer,
            onErrorContainer = Color(0xFFFFB4B4)
        )
    } else {
        lightColorScheme(
            primary = ext.accentPrimary,
            onPrimary = ext.onAccent,
            primaryContainer = ext.accentContainer,
            onPrimaryContainer = ext.textPrimary,
            secondary = ext.accentPrimary,
            onSecondary = ext.onAccent,
            secondaryContainer = ext.elevatedSurface,
            onSecondaryContainer = ext.textPrimary,
            background = ext.screenBackground,
            onBackground = ext.textPrimary,
            surface = ext.cardSurface,
            onSurface = ext.textPrimary,
            surfaceVariant = ext.elevatedSurface,
            onSurfaceVariant = ext.textSecondary,
            outline = ext.hairlineBorder,
            outlineVariant = ext.hairlineBorder,
            error = ext.danger,
            onError = Color.White,
            errorContainer = ext.dangerContainer,
            onErrorContainer = ext.danger
        )
    }
}

object AuraTheme {
    val colors: AuraExtendedColors
        @Composable get() = LocalAuraColors.current
}

@Composable
fun AuraMusicTheme(
    accentTheme: AccentTheme = AccentTheme.DEFAULT,
    appearanceMode: AppearanceMode = AppearanceMode.DARK,
    amoledMode: Boolean = true,
    content: @Composable () -> Unit
) {
    val isDark = when (appearanceMode) {
        AppearanceMode.DARK -> true
        AppearanceMode.LIGHT -> false
        AppearanceMode.SYSTEM -> isSystemInDarkTheme()
    }
    val extendedColors = buildExtendedColors(
        accent = accentTheme,
        isDark = isDark,
        isAmoled = isDark && amoledMode
    )
    val colorScheme = buildMaterialScheme(extendedColors)

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !isDark
            insetsController.isAppearanceLightNavigationBars = !isDark
        }
    }

    CompositionLocalProvider(LocalAuraColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AuraTypography,
            shapes = AuraShapes,
            content = content
        )
    }
}
