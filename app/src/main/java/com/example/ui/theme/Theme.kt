package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val XemDarkColorScheme = darkColorScheme(
    primary = NemTeal,
    onPrimary = ObsidianBackground,
    primaryContainer = NemTealDark,
    onPrimaryContainer = NemTealSoft,
    secondary = NemGold,
    onSecondary = ObsidianBackground,
    secondaryContainer = NemGoldDark,
    onSecondaryContainer = NemGold,
    tertiary = NemCyan,
    onTertiary = ObsidianBackground,
    tertiaryContainer = NemCyanDark,
    onTertiaryContainer = NemCyan,
    background = ObsidianBackground,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = SlateElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBackground,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = SlateCard,
    surfaceContainerHigh = SlateElevated,
    surfaceContainerHighest = SlateMuted,
    outline = SlateBorder,
    outlineVariant = SlateMuted,
    error = StatusError,
    onError = ObsidianBackground,
    errorContainer = StatusErrorDark,
    onErrorContainer = StatusError,
)

private val XemLightColorScheme = lightColorScheme(
    primary = NemTealLightAccent,
    onPrimary = Color.White,
    primaryContainer = NemTealLightContainer,
    onPrimaryContainer = Color(0xFF003B32),
    secondary = NemGoldLightAccent,
    onSecondary = Color.White,
    secondaryContainer = NemGoldLightContainer,
    onSecondaryContainer = Color(0xFF3E2700),
    tertiary = NemCyanLightAccent,
    onTertiary = Color.White,
    tertiaryContainer = NemCyanLightContainer,
    onTertiaryContainer = Color(0xFF002B5B),
    background = PearlBackground,
    onBackground = LightTextPrimary,
    surface = PearlSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = PearlElevated,
    onSurfaceVariant = LightTextSecondary,
    surfaceContainerLowest = PearlSurface,
    surfaceContainerLow = PearlBackground,
    surfaceContainer = PearlCard,
    surfaceContainerHigh = PearlElevated,
    surfaceContainerHighest = PearlMuted,
    outline = PearlBorder,
    outlineVariant = PearlMuted,
    error = StatusErrorLight,
    onError = Color.White,
    errorContainer = StatusErrorLightContainer,
    onErrorContainer = StatusErrorLight,
)

private val XemShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun XemVaultTheme(
    themeMode: String = "DARK",
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode.uppercase()) {
        "LIGHT" -> false
        "SYSTEM" -> systemDark
        else -> true
    }
    MaterialTheme(
        colorScheme = if (useDark) XemDarkColorScheme else XemLightColorScheme,
        typography = XemTypography,
        shapes = XemShapes,
        content = content,
    )
}
