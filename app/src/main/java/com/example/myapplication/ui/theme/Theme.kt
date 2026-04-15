package com.example.myapplication.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = BrandBlue,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = BrandBlueLight,
    onPrimaryContainer = BrandBlueDark,
    secondary = AccentGreen,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = AccentGreenLight,
    onSecondaryContainer = AccentGreen,
    tertiary = BrandBlueDark,
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = BrandBlueLight,
    onTertiaryContainer = BrandBlueDark,
    background = UiBg,
    onBackground = UiOnSurface,
    surface = UiSurface,
    onSurface = UiOnSurface,
    surfaceVariant = UiDivider,
    onSurfaceVariant = UiOnSurfaceVariant,
    error = ErrorLight,
    outline = UiOutline,
    outlineVariant = UiDivider
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8AB1E3),
    onPrimary = Color(0xFF0F2F57),
    primaryContainer = Color(0xFF1A4371),
    onPrimaryContainer = Color(0xFFDCE7F6),
    secondary = Color(0xFF8BC4A4),
    onSecondary = Color(0xFF143925),
    secondaryContainer = Color(0xFF2F5E44),
    onSecondaryContainer = Color(0xFFD8EDE0),
    tertiary = Color(0xFFAAC6EA),
    onTertiary = Color(0xFF1A4371),
    tertiaryContainer = Color(0xFF22334E),
    onTertiaryContainer = Color(0xFFDCE7F6),
    background = DarkBg,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    error = ErrorDark,
    outline = DarkOutline
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}
