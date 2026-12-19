package com.airmic.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val AirMicDarkColorScheme = darkColorScheme(
    primary = LiveRed,
    onPrimary = TextPrimary,
    secondary = ChimeCyan,
    onSecondary = BackgroundDark,
    tertiary = SafeGreen,
    background = BackgroundDark,
    onBackground = TextPrimary,
    surface = SurfaceDark,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevatedDark,
    onSurfaceVariant = TextSecondary,
    outline = SurfaceBorderDark,
    error = LiveRed,
    onError = TextPrimary
)

@Composable
fun AirMicTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AirMicDarkColorScheme,
        typography = AirMicTypography,
        content = content
    )
}
