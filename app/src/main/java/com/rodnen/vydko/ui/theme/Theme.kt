package com.rodnen.vydko.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/** Палітра з css/colors.css розширення («liquid glass», помаранчевий акцент). */
@Immutable
class VydkoColors(
    val dark: Boolean,
    val scene: Color,
    val darkScene: Color,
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

    // Toast
    val toastOk: Color, val toastOkBg: Color,
    val toastInfo: Color, val toastInfoBg: Color,
    val toastWarn: Color, val toastWarnBg: Color,
    val toastDanger: Color, val toastDangerBg: Color,

    // Status badge: badge = текст, border = межа, bg = тло
    val statusBadgeOk: Color, val statusBorderOk: Color, val statusBgOk: Color,
    val statusBadgeWarn: Color, val statusBorderWarn: Color, val statusBgWarn: Color,
    val statusBadgeDanger: Color, val statusBorderDanger: Color, val statusBgDanger: Color,

    val onAccent: Color,
    val bottomBarBg: Color,

    val purple: Color,
    val blue: Color
)

private val DarkColors = VydkoColors(
    dark = true,
    scene = Color(0xFF242424),
    darkScene = Color(0xFF171717),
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

    toastOk = Color(0xFFBFFEB2), toastOkBg = Color(0xFF1A7700),
    toastInfo = Color(0xFFB2E2FE), toastInfoBg = Color(0xFF004A77),
    toastWarn = Color(0xFFFEFBB2), toastWarnBg = Color(0xFF776700),
    toastDanger = Color(0xFFFEB2B2), toastDangerBg = Color(0xFF770000),

    statusBadgeOk = Color(0xFF4ADE80),
    statusBorderOk = Color(0x334ADE80),
    statusBgOk = Color(0x1A4ADE80),

    statusBadgeWarn = Color(0xFFDED44A),
    statusBorderWarn = Color(0x33DED74A),
    statusBgWarn = Color(0x1ADECD4A),

    statusBadgeDanger = Color(0xFFC35A5A),
    statusBorderDanger = Color(0x33DE4A4A),
    statusBgDanger = Color(0x1ADE4A4A),

    onAccent = Color(0xFFF1F1F1),
    bottomBarBg = Color(0x341C1C1C),

    purple = Color(0xFFA78BFA),
    blue = Color(0xFF3B9EFF)
)

private val LightColors = VydkoColors(
    dark = false,
    scene = Color(0xFFD5C6B3),
    darkScene = Color(0xFF9D9284),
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

    toastOk = Color(0xFF1A4904), toastOkBg = Color(0xFFDDFDD4),
    toastInfo = Color(0xFF041E49), toastInfoBg = Color(0xFFDDE3FD),
    toastWarn = Color(0xFF494804), toastWarnBg = Color(0xFFFDFAD4),
    toastDanger = Color(0xFF490404), toastDangerBg = Color(0xFFFDD3D3),

    statusBadgeOk = Color(0xFF33A05B),
    statusBorderOk = Color(0x3336A860),
    statusBgOk = Color(0x1A3BB969),

    statusBadgeWarn = Color(0xFF676742),
    statusBorderWarn = Color(0x50676742),
    statusBgWarn = Color(0x66FBF089),

    statusBadgeDanger = Color(0xFFA03333),
    statusBorderDanger = Color(0x33A83636),
    statusBgDanger = Color(0x1AB93B3B),

    onAccent = Color(0xFFF1F1F1),
    bottomBarBg = Color(0x32F1F1F1),

    purple = Color(0xFF7C4AFF),
    blue = Color(0xFF156AC2)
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
            primary = c.accent,
            onPrimary = c.onAccent,
            background = Color(0xFF242424),
            surface = c.dialogBg,
            onSurface = c.text,
            onBackground = c.text,
            surfaceVariant = c.glassStrong,
            onSurfaceVariant = c.textSecondary,
            outline = c.glassBorder
        )
    } else {
        lightColorScheme(
            primary = c.accent,
            onPrimary = c.onAccent,
            background = Color(0xFFEBDDE0),
            surface = c.dialogBg,
            onSurface = c.text,
            onBackground = c.text,
            surfaceVariant = c.glassStrong,
            onSurfaceVariant = c.textSecondary,
            outline = c.glassBorder
        )
    }
    CompositionLocalProvider(LocalVydko provides c) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
