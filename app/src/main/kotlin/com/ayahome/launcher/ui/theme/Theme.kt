package com.ayahome.launcher.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val AyaDarkColorScheme = darkColorScheme(
    primary = AyaAccentCyan,
    onPrimary = AyaObsidian,
    secondary = AyaAccentGlow,
    onSecondary = AyaObsidian,
    tertiary = AyaAccentAmber,
    background = AyaObsidian,
    onBackground = AyaTextPrimary,
    surface = AyaSurfaceDark,
    onSurface = AyaTextPrimary,
    surfaceVariant = AyaSurfaceElevated,
    onSurfaceVariant = AyaTextSecondary,
    error = AyaDangerRed,
    outline = AyaBorderSubtle
)

@Composable
fun AyaHomeTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = AyaDarkColorScheme,
        typography = AyaTypography,
        content = content
    )
}
