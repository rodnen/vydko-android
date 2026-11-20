package com.rodnen.vydko.ui.main

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rodnen.vydko.R
import com.rodnen.vydko.ui.preview.ThemePreviews
import com.rodnen.vydko.ui.preview.VydkoPreview
import com.rodnen.vydko.ui.theme.Vydko
import com.rodnen.vydko.ui.theme.glass
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.rememberHazeState

/** З якого боку тексту стоїть іконка. */
enum class IconSide { START, END }

/** Опис однієї кнопки панелі. */
data class NavButton(
    val text: String,
    @DrawableRes val icon: Int? = null,
    val iconSide: IconSide = IconSide.START,
    /** Акцентна кнопка (залита кольором). Інакше звичайне скло. */
    val primary: Boolean = false,
    val enabled: Boolean = true,
    val onClick: () -> Unit
)

/**
 * Нижня панель навігації з двома кнопками («Назад» / «Далі», «Скасувати» / «Продовжити» тощо).
 * Stateless, тож зручна для @Preview. Ефекти ті самі, що в [BottomBar].
 */
@Composable
fun NavActionBar(
    first: NavButton,
    second: NavButton,
    hazeState: HazeState = rememberHazeState(),
    modifier: Modifier = Modifier
) {
    val c = Vydko.colors
    val shape = RoundedCornerShape(50)

    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 9.dp)
            .clip(shape)
            .hazeEffect(state = hazeState) {
                blurRadius = 24.dp
                tints = listOf(HazeTint(c.bottomBarBg))
                noiseFactor = 0.03f
                fallbackTint = HazeTint(c.bottomBarBg.copy(alpha = 0.92f))
            }
            .border(BorderStroke(1.dp, c.glassBorder), shape)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        NavBarButton(first)
        NavBarButton(second)
    }
}

@Composable
private fun RowScope.NavBarButton(button: NavButton) {
    val c = Vydko.colors
    val shape = RoundedCornerShape(50)
    val contentColor = if (button.primary) c.onAccent else c.text

    Row(
        Modifier
            .weight(1f)
            .height(40.dp)
            .alpha(if (button.enabled) 1f else 0.5f)
            .clip(shape)
            .then(
                if (button.primary) Modifier.background(c.accent, shape)
                else Modifier.glass(shape)
            )
            .clickable(enabled = button.enabled, onClick = button.onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (button.icon != null && button.iconSide == IconSide.START) {
            NavButtonIcon(button.icon, contentColor)
            Spacer(Modifier.width(8.dp))
        }
        Text(
            button.text,
            color = contentColor,
            fontSize = 14.sp,
            fontWeight = if (button.primary) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        if (button.icon != null && button.iconSide == IconSide.END) {
            Spacer(Modifier.width(8.dp))
            NavButtonIcon(button.icon, contentColor)
        }
    }
}

@Composable
private fun NavButtonIcon(@DrawableRes icon: Int, tint: androidx.compose.ui.graphics.Color) {
    Icon(
        painterResource(icon),
        contentDescription = null, // підпис уже є в тексті кнопки
        tint = tint,
        modifier = Modifier.size(16.dp)
    )
}

// --- Preview ---

@ThemePreviews
@Composable
private fun NavActionBarPreview() = VydkoPreview {
    NavActionBar(
        first = NavButton("Назад", icon = R.drawable.ic_arrow_back, onClick = {}),
        second = NavButton(
            "Далі", icon = R.drawable.ic_arrow_next, iconSide = IconSide.END,
            primary = true, onClick = {}
        )
    )
}

@ThemePreviews
@Composable
private fun NavActionBarNoIconsPreview() = VydkoPreview {
    NavActionBar(
        first = NavButton("Скасувати", onClick = {}),
        second = NavButton("Продовжити", primary = true, enabled = false, onClick = {})
    )
}