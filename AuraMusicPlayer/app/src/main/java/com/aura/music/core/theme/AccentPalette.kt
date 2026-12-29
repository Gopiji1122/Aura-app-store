package com.aura.music.core.theme

import androidx.compose.ui.graphics.Color

enum class AccentTheme(
    val id: String,
    val displayName: String,
    val primary: Color,
    val onPrimary: Color,
    val bright: Color,
    val darkContainer: Color,
    val lightContainer: Color,
    val previewDot: Color
) {
    ORANGE(
        id = "orange",
        displayName = "Orange",
        primary = Color(0xFFFF9100),
        onPrimary = Color(0xFF000000),
        bright = Color(0xFFFFB347),
        darkContainer = Color(0xFF2E1D07),
        lightContainer = Color(0xFFFFE7C7),
        previewDot = Color(0xFFFF9100)
    ),
    PURPLE(
        id = "purple",
        displayName = "Purple",
        primary = Color(0xFFA855F7),
        onPrimary = Color(0xFFFFFFFF),
        bright = Color(0xFFC084FC),
        darkContainer = Color(0xFF26133B),
        lightContainer = Color(0xFFEDE0FF),
        previewDot = Color(0xFFA855F7)
    ),
    ELECTRIC_BLUE(
        id = "electric_blue",
        displayName = "Electric Blue",
        primary = Color(0xFF2979FF),
        onPrimary = Color(0xFFFFFFFF),
        bright = Color(0xFF64B5F6),
        darkContainer = Color(0xFF0B1F42),
        lightContainer = Color(0xFFD8E8FF),
        previewDot = Color(0xFF2979FF)
    ),
    EMERALD_GREEN(
        id = "emerald_green",
        displayName = "Emerald Green",
        primary = Color(0xFF10B981),
        onPrimary = Color(0xFF000000),
        bright = Color(0xFF34D399),
        darkContainer = Color(0xFF072B1F),
        lightContainer = Color(0xFFD0F6E8),
        previewDot = Color(0xFF10B981)
    ),
    PINK(
        id = "pink",
        displayName = "Pink",
        primary = Color(0xFFEC4899),
        onPrimary = Color(0xFFFFFFFF),
        bright = Color(0xFFF472B6),
        darkContainer = Color(0xFF361026),
        lightContainer = Color(0xFFFFDCEB),
        previewDot = Color(0xFFEC4899)
    ),
    CYAN(
        id = "cyan",
        displayName = "Cyan",
        primary = Color(0xFF06B6D4),
        onPrimary = Color(0xFF000000),
        bright = Color(0xFF22D3EE),
        darkContainer = Color(0xFF082830),
        lightContainer = Color(0xFFD1F4FA),
        previewDot = Color(0xFF06B6D4)
    );

    companion object {
        val DEFAULT = ORANGE
        fun fromId(id: String?): AccentTheme = entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

enum class AppearanceMode(val id: String, val displayName: String) {
    DARK("dark", "Dark"),
    LIGHT("light", "Light"),
    SYSTEM("system", "System");

    companion object {
        val DEFAULT = DARK
        fun fromId(id: String?): AppearanceMode = entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}
