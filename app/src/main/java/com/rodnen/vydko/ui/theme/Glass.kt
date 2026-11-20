package com.rodnen.vydko.ui.theme

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rodnen.vydko.R
import com.rodnen.vydko.ui.preview.ThemePreviews
import com.rodnen.vydko.ui.preview.VydkoPreview

/** «Скляна» панель: напівпрозорий фон + тонка межа. */
@Composable
fun Modifier.glass(
    shape: Shape = RoundedCornerShape(13.dp),
    highlighted: Boolean = false
): Modifier {
    val c = Vydko.colors
    return this
        .clip(shape)
        .background(if (highlighted) c.accentGlass else c.glass, shape)
        .border(BorderStroke(1.dp, if (highlighted) c.accent else c.glassBorder), shape)
}

@Composable
fun AppIcon(
    @DrawableRes id: Int,
    modifier: Modifier = Modifier,
    tint: Color = Vydko.colors.text,
    size: Dp = 20.dp
) {
    Icon(painterResource(id), contentDescription = null, tint = tint, modifier = modifier.size(size))
}

@Composable
fun GlassIconButton(
    @DrawableRes icon: Int,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    tint: Color = Vydko.colors.text,
    highlighted: Boolean = false
) {
    Box(
        modifier = modifier
            .size(size)
            .glass(RoundedCornerShape(50), highlighted)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painterResource(icon),
            contentDescription, tint = tint,
            modifier = Modifier.size(16.dp)
        )
    }
}

// --- Preview ---

@ThemePreviews
@Composable
private fun GlassPreview() = VydkoPreview {
    Row {
        Box(Modifier.size(64.dp).glass(RoundedCornerShape(16.dp)))
        Spacer(Modifier.width(12.dp))
        Box(Modifier.size(64.dp).glass(RoundedCornerShape(16.dp), highlighted = true))
        Spacer(Modifier.width(12.dp))
        GlassIconButton(R.drawable.ic_settings, "Налаштування", onClick = {})
        Spacer(Modifier.width(12.dp))
        GlassIconButton(R.drawable.ic_refresh, "Оновити", onClick = {}, highlighted = true)
    }
}
