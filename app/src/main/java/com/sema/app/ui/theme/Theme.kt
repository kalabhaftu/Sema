package com.sema.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.sema.app.domain.model.AppThemeMode
import com.sema.app.domain.model.AppThemeStyle

private val EmeraldLight = lightColorScheme(
    primary = Color(0xFF0A6C56),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD0F0E6),
    onPrimaryContainer = Color(0xFF04382B),
    secondary = Color(0xFF2D6A62),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD4ECE7),
    onSecondaryContainer = Color(0xFF0B3630),
    background = Color(0xFFF6F9F8),
    onBackground = Color(0xFF101D1A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF101D1A),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEEF4F2),
    surfaceContainer = Color(0xFFE7F0ED),
    surfaceVariant = Color(0xFFE4ECE9),
    onSurfaceVariant = Color(0xFF435650),
    outline = Color(0xFFBCCBC6),
    error = WarningRed,
    errorContainer = WarningContainer
)

private val EmeraldDark = darkColorScheme(
    primary = Color(0xFF6CD9BD),
    onPrimary = Color(0xFF00382B),
    primaryContainer = Color(0xFF0E4F40),
    onPrimaryContainer = Color(0xFFD0F0E6),
    secondary = Color(0xFF8ECDC0),
    onSecondary = Color(0xFF06362F),
    secondaryContainer = Color(0xFF16423B),
    onSecondaryContainer = Color(0xFFD4ECE7),
    background = Color(0xFF0B1412),
    onBackground = Color(0xFFEAF2EF),
    surface = Color(0xFF121F1C),
    onSurface = Color(0xFFEAF2EF),
    surfaceContainerLowest = Color(0xFF0A1210),
    surfaceContainerLow = Color(0xFF152421),
    surfaceContainer = Color(0xFF1A2B27),
    surfaceVariant = Color(0xFF1E302C),
    onSurfaceVariant = Color(0xFFA7BCB5),
    outline = Color(0xFF314742),
    error = Color(0xFFF2B8B5),
    errorContainer = Color(0xFF601410)
)

private val OceanLight = lightColorScheme(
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
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFEEF3F8),
    surfaceContainer = Color(0xFFE6EDF4),
    surfaceVariant = Color(0xFFE9EFF5),
    onSurfaceVariant = OnSurfaceMutedLight,
    outline = OutlineLight,
    error = WarningRed,
    errorContainer = WarningContainer
)

private val OceanDark = darkColorScheme(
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
    surfaceContainerLowest = Color(0xFF09111D),
    surfaceContainerLow = Color(0xFF132236),
    surfaceContainer = Color(0xFF182A42),
    surfaceVariant = Color(0xFF1B2C44),
    onSurfaceVariant = OnSurfaceMutedDark,
    outline = OutlineDark,
    error = Color(0xFFF2B8B5),
    errorContainer = Color(0xFF601410)
)

private val AmberLight = lightColorScheme(
    primary = Color(0xFF8C5300),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE6C2),
    onPrimaryContainer = Color(0xFF3E2200),
    secondary = Color(0xFF6E5D3F),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF7E4C6),
    onSecondaryContainer = Color(0xFF2B200E),
    background = Color(0xFFFBF8F3),
    onBackground = Color(0xFF1E1912),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1E1912),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF5EFE6),
    surfaceContainer = Color(0xFFEEE6DA),
    surfaceVariant = Color(0xFFEDE5D8),
    onSurfaceVariant = Color(0xFF5A4E3D),
    outline = Color(0xFFD0C3B0),
    error = WarningRed,
    errorContainer = WarningContainer
)

private val AmberDark = darkColorScheme(
    primary = Color(0xFFFFC168),
    onPrimary = Color(0xFF442600),
    primaryContainer = Color(0xFF643A00),
    onPrimaryContainer = Color(0xFFFFE6C2),
    secondary = Color(0xFFDBC39F),
    onSecondary = Color(0xFF382C16),
    secondaryContainer = Color(0xFF4E3F24),
    onSecondaryContainer = Color(0xFFF7E4C6),
    background = Color(0xFF16120C),
    onBackground = Color(0xFFF4EDE2),
    surface = Color(0xFF201A12),
    onSurface = Color(0xFFF4EDE2),
    surfaceContainerLowest = Color(0xFF120E09),
    surfaceContainerLow = Color(0xFF251E15),
    surfaceContainer = Color(0xFF2D251B),
    surfaceVariant = Color(0xFF33291E),
    onSurfaceVariant = Color(0xFFC2B49F),
    outline = Color(0xFF4E4232),
    error = Color(0xFFF2B8B5),
    errorContainer = Color(0xFF601410)
)

@Composable
fun SemaTheme(
    themeStyle: AppThemeStyle = AppThemeStyle.EMERALD,
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }
    val context = LocalContext.current
    val colorScheme: ColorScheme = when (themeStyle) {
        AppThemeStyle.DYNAMIC -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } else {
                if (darkTheme) EmeraldDark else EmeraldLight
            }
        }
        AppThemeStyle.EMERALD -> if (darkTheme) EmeraldDark else EmeraldLight
        AppThemeStyle.OCEAN -> if (darkTheme) OceanDark else OceanLight
        AppThemeStyle.AMBER -> if (darkTheme) AmberDark else AmberLight
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = SemaTypography,
        content = content
    )
}
