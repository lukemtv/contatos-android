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

@Composable
fun OrionTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    val colorScheme = when {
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
