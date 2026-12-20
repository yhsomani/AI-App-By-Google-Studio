package com.aistudio.birthdayautopilot.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = LightAppPalette.primary,
    onPrimary = LightAppPalette.onPrimary,
    primaryContainer = LightAppPalette.primaryContainer,
    onPrimaryContainer = LightAppPalette.onPrimaryContainer,
    secondary = LightAppPalette.accent,
    onSecondary = LightAppPalette.onPrimary,
    secondaryContainer = LightAppPalette.surfaceAlt,
    onSecondaryContainer = LightAppPalette.textPrimary,
    tertiary = LightAppPalette.warning,
    onTertiary = LightAppPalette.surface,
    tertiaryContainer = LightAppPalette.warningContainer,
    onTertiaryContainer = LightAppPalette.onWarningContainer,
    background = LightAppPalette.background,
    onBackground = LightAppPalette.textPrimary,
    surface = LightAppPalette.surface,
    onSurface = LightAppPalette.textPrimary,
    surfaceVariant = LightAppPalette.surfaceAlt,
    onSurfaceVariant = LightAppPalette.textSecondary,
    outline = LightAppPalette.border,
    outlineVariant = LightAppPalette.border.copy(alpha = 0.65f),
    error = LightAppPalette.danger,
    onError = LightAppPalette.surface,
    errorContainer = LightAppPalette.dangerContainer,
    onErrorContainer = LightAppPalette.onDangerContainer,
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkAppPalette.primary,
    onPrimary = DarkAppPalette.onPrimary,
    primaryContainer = DarkAppPalette.primaryContainer,
    onPrimaryContainer = DarkAppPalette.onPrimaryContainer,
    secondary = DarkAppPalette.accent,
    onSecondary = DarkAppPalette.onPrimary,
    secondaryContainer = DarkAppPalette.surfaceAlt,
    onSecondaryContainer = DarkAppPalette.textPrimary,
    tertiary = DarkAppPalette.warning,
    onTertiary = DarkAppPalette.onPrimary,
    tertiaryContainer = DarkAppPalette.warningContainer,
    onTertiaryContainer = DarkAppPalette.onWarningContainer,
    background = DarkAppPalette.background,
    onBackground = DarkAppPalette.textPrimary,
    surface = DarkAppPalette.surface,
    onSurface = DarkAppPalette.textPrimary,
    surfaceVariant = DarkAppPalette.surfaceAlt,
    onSurfaceVariant = DarkAppPalette.textSecondary,
    outline = DarkAppPalette.border,
    outlineVariant = DarkAppPalette.border.copy(alpha = 0.65f),
    error = DarkAppPalette.danger,
    onError = DarkAppPalette.onDangerContainer,
    errorContainer = DarkAppPalette.dangerContainer,
    onErrorContainer = DarkAppPalette.onDangerContainer,
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun BirthdayAutopilotTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val palette = if (darkTheme) DarkAppPalette else LightAppPalette
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    CompositionLocalProvider(LocalAppPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}

val MaterialTheme.appColors: AppPalette
    @Composable
    @ReadOnlyComposable
    get() = LocalAppPalette.current
