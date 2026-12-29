package com.studytracker.app.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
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
import com.studytracker.app.domain.model.ThemeMode

@Immutable
data class StudyTrackerColors(
    val isDark: Boolean,
    val background: Color,
    val secondaryBackground: Color,
    val card: Color,
    val cardElevated: Color,
    val cardBorder: Color,
    val orangePrimary: Color,
    val orangeBright: Color,
    val amberSoft: Color,
    val orangeDeep: Color,
    val orangeGlowTint: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val success: Color,
    val successBg: Color,
    val warning: Color,
    val warningBg: Color,
    val danger: Color,
    val dangerBg: Color,
    val trackBackground: Color,
    val navBarBg: Color
)

private val DarkExtendedColors = StudyTrackerColors(
    isDark = true,
    background = AmoledBackground,
    secondaryBackground = AmoledSecondaryBg,
    card = AmoledCard,
    cardElevated = AmoledCardElevated,
    cardBorder = AmoledCardBorder,
    orangePrimary = OrangePrimary,
    orangeBright = OrangeBright,
    amberSoft = AmberSoft,
    orangeDeep = OrangeDeep,
    orangeGlowTint = OrangeGlowTint,
    textPrimary = TextPrimaryDark,
    textSecondary = TextSecondaryDark,
    textMuted = TextMutedDark,
    success = SuccessGreen,
    successBg = SuccessGreenBg,
    warning = WarningAmber,
    warningBg = WarningAmberBg,
    danger = DangerRed,
    dangerBg = DangerRedBg,
    trackBackground = Color(0xFF282B33),
    navBarBg = Color(0xFF0C0E12)
)

private val LightExtendedColors = StudyTrackerColors(
    isDark = false,
    background = LightBackground,
    secondaryBackground = LightSecondaryBg,
    card = LightCard,
    cardElevated = LightCardElevated,
    cardBorder = LightCardBorder,
    orangePrimary = OrangePrimaryLight,
    orangeBright = OrangePrimary,
    amberSoft = OrangeBright,
    orangeDeep = Color(0xFFB8510B),
    orangeGlowTint = Color(0x1FFF8A32),
    textPrimary = TextPrimaryLight,
    textSecondary = TextSecondaryLight,
    textMuted = TextMutedLight,
    success = Color(0xFF1D9E68),
    successBg = Color(0x1C1D9E68),
    warning = Color(0xFFD98B14),
    warningBg = Color(0x1CD98B14),
    danger = Color(0xFFD64545),
    dangerBg = Color(0x1CD64545),
    trackBackground = Color(0xFFE3E6EC),
    navBarBg = Color(0xFFFFFFFF)
)

private val DarkMaterialScheme = darkColorScheme(
    primary = OrangePrimary,
    onPrimary = Color(0xFF140B02),
    primaryContainer = Color(0xFF3D220D),
    onPrimaryContainer = AmberSoft,
    secondary = OrangeBright,
    onSecondary = Color(0xFF140B02),
    tertiary = AmberSoft,
    background = AmoledBackground,
    onBackground = TextPrimaryDark,
    surface = AmoledCard,
    onSurface = TextPrimaryDark,
    surfaceVariant = AmoledCardElevated,
    onSurfaceVariant = TextSecondaryDark,
    outline = AmoledCardBorder,
    error = DangerRed,
    onError = Color.White
)

private val LightMaterialScheme = lightColorScheme(
    primary = OrangePrimaryLight,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE5D0),
    onPrimaryContainer = Color(0xFF4A2000),
    secondary = OrangePrimary,
    onSecondary = Color.White,
    tertiary = OrangeBright,
    background = LightBackground,
    onBackground = TextPrimaryLight,
    surface = LightCard,
    onSurface = TextPrimaryLight,
    surfaceVariant = LightSecondaryBg,
    onSurfaceVariant = TextSecondaryLight,
    outline = LightCardBorder,
    error = Color(0xFFD64545),
    onError = Color.White
)

val LocalStudyColors = staticCompositionLocalOf { DarkExtendedColors }

object StudyTheme {
    val colors: StudyTrackerColors
        @Composable get() = LocalStudyColors.current
}

@Composable
fun StudyTrackerTheme(
    themeMode: ThemeMode = ThemeMode.DARK_AMOLED,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.DARK_AMOLED -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val extendedColors = if (useDark) DarkExtendedColors else LightExtendedColors
    val materialScheme = if (useDark) DarkMaterialScheme else LightMaterialScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !useDark
                    isAppearanceLightNavigationBars = !useDark
                }
            }
        }
    }

    CompositionLocalProvider(LocalStudyColors provides extendedColors) {
        MaterialTheme(
            colorScheme = materialScheme,
            typography = StudyTrackerTypography,
            content = content
        )
    }
}
