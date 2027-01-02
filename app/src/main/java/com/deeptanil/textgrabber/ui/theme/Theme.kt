package com.deeptanil.textgrabber.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.deeptanil.textgrabber.data.ThemePreference

object GoogleBrandColors {
    val Blue = Color(0xFF4285F4)
    val Red = Color(0xFFEA4335)
    val Yellow = Color(0xFFFBBC05)
    val Green = Color(0xFF34A853)
}

@Immutable
data class MonoPalette(
    val bg: Color,
    val fg: Color,
    val muted: Color,
    val border: Color,
    val surface: Color
)

private val LightMonoPalette = MonoPalette(
    bg = Color(0xFFFFFFFF),
    fg = Color(0xFF0A0A0A),
    muted = Color(0xFF666666),
    border = Color(0xFFE0E0E0),
    surface = Color(0xFFF2F2F2)
)

private val DarkMonoPalette = MonoPalette(
    bg = Color(0xFF0A0A0A),
    fg = Color(0xFFF0F0F0),
    muted = Color(0xFF999999),
    border = Color(0xFF222222),
    surface = Color(0xFF161616)
)

val LocalMonoPalette = staticCompositionLocalOf { LightMonoPalette }

private val LightColors = lightColorScheme(
    primary = LightMonoPalette.fg,
    onPrimary = LightMonoPalette.bg,
    primaryContainer = LightMonoPalette.surface,
    onPrimaryContainer = LightMonoPalette.fg,
    secondary = LightMonoPalette.muted,
    onSecondary = LightMonoPalette.bg,
    background = LightMonoPalette.bg,
    onBackground = LightMonoPalette.fg,
    surface = LightMonoPalette.bg,
    onSurface = LightMonoPalette.fg,
    surfaceVariant = LightMonoPalette.surface,
    onSurfaceVariant = LightMonoPalette.muted,
    outline = LightMonoPalette.border,
    outlineVariant = LightMonoPalette.border
)

private val DarkColors = darkColorScheme(
    primary = DarkMonoPalette.fg,
    onPrimary = DarkMonoPalette.bg,
    primaryContainer = DarkMonoPalette.surface,
    onPrimaryContainer = DarkMonoPalette.fg,
    secondary = DarkMonoPalette.muted,
    onSecondary = DarkMonoPalette.bg,
    background = DarkMonoPalette.bg,
    onBackground = DarkMonoPalette.fg,
    surface = DarkMonoPalette.bg,
    onSurface = DarkMonoPalette.fg,
    surfaceVariant = DarkMonoPalette.surface,
    onSurfaceVariant = DarkMonoPalette.muted,
    outline = DarkMonoPalette.border,
    outlineVariant = DarkMonoPalette.border
)

@Composable
fun resolveDarkTheme(preference: ThemePreference): Boolean {
    return when (preference) {
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
        ThemePreference.DARK -> true
        ThemePreference.LIGHT -> false
    }
}

@Composable
fun TextGrabberTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val palette = if (darkTheme) DarkMonoPalette else LightMonoPalette
    val colorScheme = if (darkTheme) DarkColors else LightColors

    CompositionLocalProvider(LocalMonoPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}
