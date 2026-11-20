package com.rodnen.vydko.ui.main

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.rememberHazeState
import dev.chrisbanes.haze.HazeTint
import com.rodnen.vydko.R
import com.rodnen.vydko.config.DayType
import com.rodnen.vydko.core.Formatters
import com.rodnen.vydko.ui.preview.PreviewData
import com.rodnen.vydko.ui.preview.ThemePreviews
import com.rodnen.vydko.ui.preview.VydkoPreview
import com.rodnen.vydko.ui.theme.Vydko
import com.rodnen.vydko.ui.theme.glass
import java.time.Instant
import java.time.ZoneId
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import kotlinx.coroutines.launch

/**
 * Нижня панель: перемикач дня · налаштування · оновлення.
 * Stateless: усе, що потрібно для відображення, приходить параметрами (зручно для @Preview).
 */
@Composable
fun BottomBar(
    clock: Long,
    dayType: DayType,
    hasUpdate: Boolean,
    refreshing: Boolean,
    fmt: Formatters,
    onSelectDay: (DayType) -> Unit,
    onOpenSettings: () -> Unit,
    onRefresh: () -> Unit,
    hazeState: HazeState = rememberHazeState(),
    modifier: Modifier = Modifier
) {
    val c = Vydko.colors
    val tomorrowMillis = Instant.ofEpochMilli(clock).atZone(ZoneId.systemDefault())
        .plusDays(1).toInstant().toEpochMilli()
    val shape = RoundedCornerShape(50)

    // Підписи та відповідність індексів днях
    val todayLabel = "${stringResource(R.string.today)} ${fmt.formatDate(clock)}"
    val tomorrowLabel = "${stringResource(R.string.tomorrow)} ${fmt.formatDate(tomorrowMillis)}"
    val days = listOf(todayLabel, tomorrowLabel)
    val selectedIndex = if (dayType == DayType.TODAY) 0 else 1


    // Оновлення
    val spin = rememberInfiniteTransition(label = "spin")
    val angle by spin.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(
            tween(900, easing = LinearEasing),
            RepeatMode.Restart
        ),
        label = "angle"
    )

    Column(
        modifier.fillMaxWidth(),               // modifier тепер на зовнішньому Column
        horizontalAlignment = Alignment.End
    ) {
        // Кнопки над селектором, притиснуті вправо
        Column(
            Modifier.padding(end = 14.dp),     // той самий горизонтальний відступ, що й у панелі
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BarIcon(
                R.drawable.ic_refresh, stringResource(R.string.refresh_data),
                onClick = onRefresh,
                rotation = if (refreshing) angle else 0f,
                tint = if (refreshing) c.accentText else c.text
            )

            // Налаштування (крапка, якщо є оновлення)
            Box {
                BarIcon(
                    R.drawable.ic_dots,
                    stringResource(R.string.settings),
                    onClick = onOpenSettings
                )
                if (hasUpdate) {
                    Box(
                        Modifier
                            .align(Alignment.TopEnd)   // без цього крапка опиниться зліва вгорі
                            .padding(4.dp)
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(c.accent)
                    )
                }
            }
        }

        // Панель із селектором (без modifier, він уже на Column)
        Row(
            Modifier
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
            verticalAlignment = Alignment.CenterVertically
        ) {
            DaySelector(
                days = days,
                selectedIndex = selectedIndex,
                onSelect = { i -> onSelectDay(if (i == 0) DayType.TODAY else DayType.TOMORROW) },
                modifier = Modifier
                    .weight(1f)
                    .glass(RoundedCornerShape(50))
                    .padding(4.dp)
            )
        }
    }
}

@Composable
fun DaySelector(
    days: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = Vydko.colors

    val xs = remember { mutableStateMapOf<Int, Float>() }
    val widths = remember { mutableStateMapOf<Int, Float>() }

    val targetX = xs[selectedIndex] ?: 0f
    val targetW = widths[selectedIndex] ?: 0f

    val indicatorX = remember { Animatable(0f) }
    val indicatorW = remember { Animatable(0f) }
    var initialized by remember { mutableStateOf(false) }

    LaunchedEffect(selectedIndex, targetX, targetW) {
        if (targetW <= 0f) return@LaunchedEffect
        if (!initialized) {
            indicatorX.snapTo(targetX)
            indicatorW.snapTo(targetW)
            initialized = true
        } else {
            val spec = spring<Float>(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
            launch { indicatorX.animateTo(targetX, spec) }
            launch { indicatorW.animateTo(targetW, spec) }
        }
    }

    Row(
        modifier = modifier
            .drawBehind {
                val x = if (initialized) indicatorX.value else targetX
                val w = if (initialized) indicatorW.value else targetW
                if (w > 0f) {
                    drawRoundRect(
                        color = c.accent,
                        topLeft = Offset(x, 0f),
                        size = Size(w, size.height),
                        cornerRadius = CornerRadius(size.height / 2)
                    )
                }
            }, horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        days.forEachIndexed { i, text ->
            DayButton(
                text = text,
                selected = i == selectedIndex,
                onClick = { onSelect(i) },
                modifier = Modifier
                    .weight(1f)
                    .onPlaced {
                        xs[i] = it.positionInParent().x
                        widths[i] = it.size.width.toFloat()
                    }
            )
        }
    }
}

@Composable
private fun DayButton(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = Vydko.colors
    val textColor by animateColorAsState(
        if (selected) c.onAccent else c.text,
        label = "dayText"
    )
    Box(
        modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            fontSize = 11.sp,
            maxLines = 1,
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.Normal,
            color = textColor
        )
    }
}


@Composable
private fun BarIcon(
    icon: Int,
    description: String,
    onClick: () -> Unit,
    rotation: Float = 0f,
    tint: Color = Vydko.colors.text
) {
    Box(
        Modifier
            .size(40.dp)
            .glass(RoundedCornerShape(50))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painterResource(icon), description, tint = tint,
            modifier = Modifier
                .size(16.dp)
                .rotate(rotation)
        )
    }
}

// --- Preview ---

@ThemePreviews
@Composable
private fun BottomBarInteractivePreview() = VydkoPreview {
    var day by remember { mutableStateOf(DayType.TODAY) }
    BottomBar(
        clock = PreviewData.nowMillis, dayType = day, hasUpdate = false, refreshing = false,
        fmt = PreviewData.fmt, onSelectDay = { day = it }, onOpenSettings = {}, onRefresh = {}
    )
}

@ThemePreviews
@Composable
private fun BottomBarPreview() = VydkoPreview {
    var day by remember { mutableStateOf(DayType.TODAY) }
    BottomBar(
        clock = PreviewData.nowMillis, dayType = day, hasUpdate = true, refreshing = true,
        fmt = PreviewData.fmt, onSelectDay = { day = it }, onOpenSettings = {}, onRefresh = {}
    )
}

/*
@ThemePreviews
@Composable
private fun BottomBarPreview() = VydkoPreview {
    BottomBar(
        clock = PreviewData.nowMillis, dayType = DayType.TODAY, hasUpdate = false, refreshing = false,
        fmt = PreviewData.fmt, onSelectDay = {}, onOpenSettings = {}, onRefresh = {}
    )
}

@ThemePreviews
@Composable
private fun BottomBarTomorrowWithUpdatePreview() = VydkoPreview {
    BottomBar(
        clock = PreviewData.nowMillis, dayType = DayType.TOMORROW, hasUpdate = true, refreshing = true,
        fmt = PreviewData.fmt, onSelectDay = {}, onOpenSettings = {}, onRefresh = {}
    )
}*/
