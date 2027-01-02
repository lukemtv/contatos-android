package com.orion.contacts.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.orion.contacts.data.settings.ThemeMode

private val DarkColors = darkColorScheme(
    primary = OrionPrimary,
    onPrimary = OrionOnPrimary,
    primaryContainer = OrionPrimaryContainer,
    onPrimaryContainer = OrionOnPrimaryContainer,
    secondary = OrionSecondary,
    tertiary = OrionTertiary,
    background = OrionBackgroundDark,
    onBackground = OrionOnSurfaceDark,
    surface = OrionSurfaceDark,
    onSurface = OrionOnSurfaceDark,
    surfaceVariant = OrionSurfaceVariantDark,
    onSurfaceVariant = OrionOnSurfaceDark,
    outline = OrionOutlineDark,
    error = OrionErrorDark,
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF4254C8),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDDE1FF),
    onPrimaryContainer = Color(0xFF001258),
    secondary = Color(0xFF3D6A5D),
    tertiary = Color(0xFF8D4960),
    background = OrionBackgroundLight,
    onBackground = OrionOnSurfaceLight,
    surface = OrionSurfaceLight,
    onSurface = OrionOnSurfaceLight,
    surfaceVariant = OrionSurfaceVariantLight,
    onSurfaceVariant = OrionOnSurfaceLight,
    outline = OrionOutlineLight,
    error = OrionErrorLight,
)

private val AmoledColors = darkColorScheme(
    primary = OrionPrimary,
    onPrimary = OrionOnPrimary,
    primaryContainer = Color(0xFF1A2048),
    onPrimaryContainer = OrionOnPrimaryContainer,
    secondary = OrionSecondary,
    tertiary = OrionTertiary,
    background = Color(0xFF000000),
    onBackground = Color(0xFFECECF2),
    surface = Color(0xFF000000),
    onSurface = Color(0xFFECECF2),
    surfaceVariant = Color(0xFF121212),
    onSurfaceVariant = Color(0xFFD8D9E3),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF0A0A0A),
    surfaceContainer = Color(0xFF111111),
    surfaceContainerHigh = Color(0xFF171717),
    surfaceContainerHighest = Color(0xFF1D1D1D),
    outline = Color(0xFF7A7A86),
    outlineVariant = Color(0xFF2A2A2E),
    error = OrionErrorDark,
)

@Composable
fun OrionTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = true,
    amoledDark: Boolean = false,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.DARK, ThemeMode.AMOLED -> true
        ThemeMode.LIGHT -> false
    }
    val useAmoled = dark && (amoledDark || themeMode == ThemeMode.AMOLED)
    val colorScheme = when {
        useAmoled -> AmoledColors
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val ctx = LocalContext.current
            if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        }
        dark -> DarkColors
        else -> LightColors
    }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography(),
        content = content,
    )
}
