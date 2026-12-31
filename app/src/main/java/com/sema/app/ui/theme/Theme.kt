package com.sema.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = SemaNavy,
    onPrimary = Color.White,
    primaryContainer = SemaNavyContainer,
    onPrimaryContainer = SemaNavy,
    secondary = SemaTeal,
    onSecondary = Color.White,
    secondaryContainer = SemaTealContainer,
    onSecondaryContainer = Color(0xFF003834),
    background = SurfaceLight,
    onBackground = OnSurfaceLight,
    surface = CardLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = Color(0xFFE9EFF5),
    onSurfaceVariant = OnSurfaceMutedLight,
    outline = OutlineLight,
    error = WarningRed,
    errorContainer = WarningContainer
)

private val DarkColors = darkColorScheme(
    primary = SemaTealBright,
    onPrimary = Color(0xFF00201E),
    primaryContainer = Color(0xFF0D3856),
    onPrimaryContainer = Color(0xFFD9E4F5),
    secondary = SemaTealBright,
    onSecondary = Color(0xFF00201E),
    secondaryContainer = Color(0xFF0A3A37),
    onSecondaryContainer = SemaTealContainer,
    background = SurfaceDark,
    onBackground = OnSurfaceDark,
    surface = CardDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = Color(0xFF1B2C44),
    onSurfaceVariant = OnSurfaceMutedDark,
    outline = OutlineDark,
    error = Color(0xFFF2B8B5),
    errorContainer = Color(0xFF601410)
)

@Composable
fun SemaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = SemaTypography,
        content = content
    )
}
