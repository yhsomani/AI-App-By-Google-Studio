package com.aistudio.birthdayautopilot.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class AppPalette(
    val background: Color,
    val surface: Color,
    val surfaceAlt: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val accent: Color,
    val success: Color,
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val danger: Color,
    val dangerContainer: Color,
    val onDangerContainer: Color,
    val info: Color,
    val whatsappGreen: Color,
    val isDark: Boolean,
)

val LightAppPalette = AppPalette(
    background = Color(0xFFF8FAFA),
    surface = Color(0xFFFFFFFF),
    surfaceAlt = Color(0xFFECEEEE),
    border = Color(0xFFBFC8C9),
    textPrimary = Color(0xFF191C1D),
    textSecondary = Color(0xFF3F484A),
    primary = Color(0xFF004349),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD7EDEF),
    onPrimaryContainer = Color(0xFF00363B),
    accent = Color(0xFF477A7F),
    success = Color(0xFF166534),
    warning = Color(0xFF8A4B08),
    warningContainer = Color(0xFFFFF3D9),
    onWarningContainer = Color(0xFF653600),
    danger = Color(0xFFB3261E),
    dangerContainer = Color(0xFFFFDAD6),
    onDangerContainer = Color(0xFF410002),
    info = Color(0xFF1769AA),
    whatsappGreen = Color(0xFF075E54),
    isDark = false,
)

val DarkAppPalette = AppPalette(
    background = Color(0xFF101819),
    surface = Color(0xFF182224),
    surfaceAlt = Color(0xFF253234),
    border = Color(0xFF3B4B4D),
    textPrimary = Color(0xFFE9F0F0),
    textSecondary = Color(0xFFB7C4C5),
    primary = Color(0xFF80C5CA),
    onPrimary = Color(0xFF00363B),
    primaryContainer = Color(0xFF164C51),
    onPrimaryContainer = Color(0xFFB8EAED),
    accent = Color(0xFF9CCED1),
    success = Color(0xFF86D6A0),
    warning = Color(0xFFF5C36D),
    warningContainer = Color(0xFF49300C),
    onWarningContainer = Color(0xFFFFDFA8),
    danger = Color(0xFFFFB4AB),
    dangerContainer = Color(0xFF690005),
    onDangerContainer = Color(0xFFFFDAD6),
    info = Color(0xFF8DC7F1),
    whatsappGreen = Color(0xFF075E54),
    isDark = true,
)

enum class AppTone {
    SUCCESS,
    WARNING,
    DANGER,
    INFO,
    NEUTRAL;

    fun fill(palette: AppPalette): Color = when (this) {
        SUCCESS -> palette.success.copy(alpha = 0.14f)
        WARNING -> palette.warningContainer
        DANGER -> palette.dangerContainer
        INFO -> palette.info.copy(alpha = 0.14f)
        NEUTRAL -> palette.surfaceAlt
    }

    fun label(palette: AppPalette): Color = when (this) {
        SUCCESS -> palette.success
        WARNING -> palette.onWarningContainer
        DANGER -> palette.onDangerContainer
        INFO -> palette.info
        NEUTRAL -> palette.textSecondary
    }
}

val LocalAppPalette = staticCompositionLocalOf { LightAppPalette }
