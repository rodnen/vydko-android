package com.rodnen.vydko.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/** Палітра з css/colors.css розширення («liquid glass», помаранчевий акцент). */
@Immutable
class VydkoColors(
    val dark: Boolean,
    val scene: Color,
    val bottomScene: Color,
    val glass: Color,
    val glassStrong: Color,
    val glassBorder: Color,
    val glassBorderSubtle: Color,
    val text: Color,
    val textForAccent: Color,
    val textSecondary: Color,
    val accent: Color,
    val accentText: Color,
    val accentGlass: Color,
    val appIconBg: Color,
    val outage: Color,
    val dialogBg: Color,
    val ok: Color, val okBg: Color,
    val warn: Color, val warnBg: Color,
    val danger: Color, val dangerBg: Color,
    val onAccent: Color,
    val bottomBarBg: Color,
)

private val DarkColors = VydkoColors(
    dark = true,
    scene = Color(0xFF242424),
    bottomScene = Color(0xFF171717),
    glass = Color(0x992C2C2C),
    glassStrong = Color(0xFF343434),
    glassBorder = Color(0x1FFFFFFF),
    glassBorderSubtle = Color(0x1FFFFFFF),
    text = Color(0xE6ABACBB),
    textForAccent = Color(0xFFE1E1E1),
    textSecondary = Color(0x80EBEBF5),
    accent = Color(0xCCFF953D),
    accentText = Color(0xFFF99401),
    accentGlass = Color(0x26EF6C00),
    appIconBg = Color(0xFF004A77),
    outage = Color(0x8C000000),
    dialogBg = Color(0xFF1E1E1E),
    ok = Color(0xFF4ADE80), okBg = Color(0x1A4ADE80),
    warn = Color(0xFFDED44A), warnBg = Color(0x1ADECD4A),
    danger = Color(0xFFC35A5A), dangerBg = Color(0x1ADE4A4A),
    onAccent = Color(0xFFF1F1F1),
    bottomBarBg = Color(0x341C1C1C)
)

private val LightColors = VydkoColors(
    dark = false,
    scene = Color(0xFFD5C6B3),
    bottomScene = Color(0xFF9D9284),
    glass = Color(0x4DFFFFFF),
    glassStrong = Color(0xFFFFFFFF),
    glassBorder = Color(0xB3EEEEEE),
    glassBorderSubtle = Color(0x80969696),
    text = Color(0xEB1C1C1E),
    textForAccent = Color(0xFFFFFFFF),
    textSecondary = Color(0xFF434343),
    accent = Color(0xFFFF9F0A),
    accentText = Color(0xFFCB6003),
    accentGlass = Color(0x2EFF9F0A),
    appIconBg = Color(0xFFA3AFE5),
    outage = Color(0x4D969696),
    dialogBg = Color(0xFFEBEBEB),
    ok = Color(0xFF33A05B), okBg = Color(0x1A3BB969),
    warn = Color(0xFF676742), warnBg = Color(0x66FBF089),
    danger = Color(0xFFA03333), dangerBg = Color(0x74FF5E5E),
    onAccent = Color(0xFFF1F1F1),
    bottomBarBg = Color(0x32F1F1F1)
)

val LocalVydko = staticCompositionLocalOf { DarkColors }

object Vydko {
    val colors: VydkoColors
        @Composable get() = LocalVydko.current
}

@Composable
fun VydkoTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val c = if (dark) DarkColors else LightColors
    val scheme = if (dark) {
        darkColorScheme(
            primary = c.accent, onPrimary = c.onAccent, background = Color(0xFF242424),
            surface = c.dialogBg, onSurface = c.text, onBackground = c.text,
            surfaceVariant = c.glassStrong, onSurfaceVariant = c.textSecondary, outline = c.glassBorder
        )
    } else {
        lightColorScheme(
            primary = c.accent, onPrimary = c.onAccent, background = Color(0xFFEBDDE0),
            surface = c.dialogBg, onSurface = c.text, onBackground = c.text,
            surfaceVariant = c.glassStrong, onSurfaceVariant = c.textSecondary, outline = c.glassBorder
        )
    }
    CompositionLocalProvider(LocalVydko provides c) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
