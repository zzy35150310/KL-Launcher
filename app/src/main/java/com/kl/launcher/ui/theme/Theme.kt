package com.kl.launcher.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColors = darkColorScheme(
    primary = CreeperGreen,
    onPrimary = DeepBg,
    primaryContainer = CreeperGreenDark,
    onPrimaryContainer = TextPrimary,
    secondary = GrassGreen,
    onSecondary = DeepBg,
    tertiary = Diamond,
    background = DeepBg,
    onBackground = TextPrimary,
    surface = Surface1,
    onSurface = TextPrimary,
    surfaceVariant = Surface2,
    onSurfaceVariant = TextSecondary,
    outline = OutlineDim,
    error = Redstone
)

private val LightColors = lightColorScheme(
    primary = CreeperGreenDark,
    onPrimary = LightSurface,
    primaryContainer = Color(0xFFC8E6C9),
    onPrimaryContainer = Color(0xFF10331A),
    secondary = Color(0xFF2F6B3A),
    background = LightBg,
    onBackground = Color(0xFF141A15),
    surface = LightSurface,
    onSurface = Color(0xFF141A15),
    surfaceVariant = Color(0xFFE4ECE4),
    onSurfaceVariant = Color(0xFF44544A),
    outline = Color(0xFFB9C7BB),
    error = Color(0xFFB3261E)
)

@Composable
fun KLLauncherTheme(
    themeMode: String = "dark",
    content: @Composable () -> Unit
) {
    val dark = when (themeMode) {
        "light" -> false
        "auto" -> isSystemInDarkTheme()
        else -> true
    }
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        typography = KLTypography,
        content = content
    )
}
