package com.rodnen.vydko.ui.common

import android.annotation.SuppressLint
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rodnen.vydko.R
import com.rodnen.vydko.ui.main.NavActionBar
import com.rodnen.vydko.ui.main.NavButton
import com.rodnen.vydko.ui.preview.ThemePreviews
import com.rodnen.vydko.ui.preview.VydkoPreview
import com.rodnen.vydko.ui.theme.AppIcon
import com.rodnen.vydko.ui.theme.GlassIconButton
import com.rodnen.vydko.ui.theme.Vydko
import com.rodnen.vydko.ui.theme.glass
import kotlinx.coroutines.launch

/** Загальний каркас підекрана: кнопка «назад», заголовок, прокручуваний вміст. */
@Composable
fun SubScreen(
    title: String,
    onBack: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    scroll: Boolean = true,
    bottomBar: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val c = Vydko.colors
    val scrollState = rememberScrollState()

    var barHeight by remember { mutableStateOf(0.dp) }
    val fadeHeight = 40.dp

    Box(Modifier.fillMaxSize()) {
        Column(
            modifier
                .fillMaxSize()
                .then(if (scroll) Modifier.verticalScroll(scrollState) else Modifier)
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Spacer(Modifier.height(60.dp))
            content()
            if (bottomBar == null) {
                Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
            }
        }

        Box(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(barHeight + fadeHeight)
                .background(
                    Brush.verticalGradient(
                        0f to c.darkScene,
                        0.35f to c.darkScene.copy(alpha = 0.85f),
                        1f to c.darkScene.copy(alpha = 0f)
                    )
                )
        )

        Column(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp, horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassIconButton(
                    R.drawable.ic_arrow_back,
                    stringResource(R.string.back),
                    onBack
                )

                Spacer(Modifier.width(8.dp))

                Box(
                    Modifier
                        .weight(1f)
                        .glass(RoundedCornerShape(50))
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        title,
                        color = c.text,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(Modifier.width(8.dp))

                GlassIconButton(
                    R.drawable.ic_cross,
                    stringResource(R.string.close),
                    onClose
                )
            }
        }
        bottomBar?.let {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(barHeight + fadeHeight)
                    .background(
                        Brush.verticalGradient(
                            0f to c.darkScene.copy(alpha = 0f),
                            0.65f to c.darkScene.copy(alpha = 0.85f),
                            1f to c.darkScene
                        )
                    )
            )

            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
            ) { it() }
        }
    }
}

@Composable
fun SectionTitle(text: String, enabled: Boolean = true) {
    Text(
        text, color = Vydko.colors.textSecondary, fontSize = 14.sp,
        modifier = Modifier
            .padding(start = 20.dp, top = 10.dp)
            .alpha(if (enabled) 1f else 0.38f)
    )
}

@Composable
fun SectionDescription(text: String, enabled: Boolean = true) {
    Text(
        text, color = Vydko.colors.textSecondary, fontSize = 12.sp,
        modifier = Modifier
            .padding(start = 20.dp, top = 5.dp)
            .alpha(if (enabled) 1f else 0.38f)
    )
}


@Composable
fun GlassCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .glass(RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) { content() }
}

/** Спільна розмітка рядка. Різниця між типами лише в [modifier] (скло чи без). */
@Composable
private fun SettingsRowContent(
    modifier: Modifier,
    @DrawableRes icon: Int,
    title: String,
    value: String?,
    danger: Boolean,
    showDot: Boolean,
    trailing: RowTrailing,
    originalIconColor: Boolean,
    onClick: () -> Unit
) {
    val c = Vydko.colors
    val iconTint = when {
        originalIconColor -> Color.Unspecified
        danger -> c.statusBadgeDanger
        else -> c.textSecondary
    }
    Row(
        modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIcon(icon, tint = iconTint, size = 22.dp)
        Spacer(Modifier.width(14.dp))
        Text(title, color = c.text, fontSize = 16.sp, modifier = Modifier.weight(1f))
        if (value != null)
            Text(
                value,
                color = c.textSecondary,
                fontSize = 14.sp,
            )
        if (showDot) {
            Box(
                Modifier
                    .padding(start = 8.dp)
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(c.accent)
            )
        }

        RowTrailingContent(trailing)

    }
}

/** Окремий рядок зі склом. */
@Composable
fun SettingsRow(
    @DrawableRes icon: Int,
    title: String,
    value: String? = null,
    danger: Boolean = false,
    showDot: Boolean = false,
    trailing: RowTrailing = RowTrailing.None,
    originalIconColor: Boolean = false,
    onClick: () -> Unit
) {
    SettingsRowContent(
        modifier = Modifier.glass(RoundedCornerShape(16.dp)), // скло є лише в окремому рядку
        icon = icon, title = title, value = value, danger = danger,
        showDot = showDot, trailing = trailing,
        originalIconColor = originalIconColor, onClick = onClick
    )
}

/** Рядок для групи: та сама розмітка, але БЕЗ .glass (скло дає [SettingsGroup]). */
@Composable
fun GroupedSettingsRow(
    @DrawableRes icon: Int,
    title: String,
    value: String? = null,
    danger: Boolean = false,
    showDot: Boolean = false,
    trailing: RowTrailing,
    originalIconColor: Boolean = false,
    onClick: () -> Unit
) {
    SettingsRowContent(
        modifier = Modifier, // без .glass
        icon = icon, title = title, value = value, danger = danger,
        showDot = showDot, trailing = trailing,
        originalIconColor = originalIconColor, onClick = onClick
    )
}

/** Що показувати в кінці рядка. */
sealed interface RowTrailing {
    data object None : RowTrailing
    data object Arrow : RowTrailing
    data object Chevron : RowTrailing
    data object External : RowTrailing
    data class Icon(@DrawableRes val res: Int) : RowTrailing
    data class Custom(val content: @Composable () -> Unit) : RowTrailing
}

/** Дані одного рядка групи (ті самі параметри, що й у SettingsRow). */
data class SettingsItem(
    @DrawableRes val icon: Int,
    val title: String,
    val value: String? = null,
    val danger: Boolean = false,
    val showDot: Boolean = false,
    val trailing: RowTrailing = RowTrailing.None,
    val originalIconColor: Boolean = false,
    val onClick: () -> Unit
)

@Composable
private fun RowTrailingContent(trailing: RowTrailing) {
    val c = Vydko.colors
    when (trailing) {
        RowTrailing.None -> Unit
        RowTrailing.Arrow -> TrailingIcon(R.drawable.ic_arrow_next)
        RowTrailing.Chevron -> TrailingIcon(R.drawable.ic_chevron_up_down)
        RowTrailing.External -> TrailingIcon(R.drawable.ic_open_external)
        is RowTrailing.Icon -> TrailingIcon(trailing.res)
        is RowTrailing.Custom -> trailing.content()
    }
}

@Composable
private fun TrailingIcon(@DrawableRes res: Int) {
    AppIcon(
        res,
        tint = Vydko.colors.textSecondary,
        size = 16.dp,
        modifier = Modifier.padding(start = 8.dp)
    )
}

/** Згрупований блок: одна скляна капсула, між рядками горизонтальні роздільники. */
@Composable
fun SettingsGroup(items: List<SettingsItem>, modifier: Modifier = Modifier) {
    val c = Vydko.colors
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier
            .fillMaxWidth()
            .glass(shape)
            .clip(shape) // щоб ripple не вилазив за заокруглення крайніх рядків
    ) {
        items.forEachIndexed { i, item ->
            if (i > 0) {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    thickness = 1.dp,
                    color = c.glassBorderSubtle
                )
            }
            GroupedSettingsRow(
                icon = item.icon,
                title = item.title,
                value = item.value,
                danger = item.danger,
                showDot = item.showDot,
                trailing = item.trailing,
                originalIconColor = item.originalIconColor,
                onClick = item.onClick
            )
        }
    }
}

@Composable
private fun SetSheetTitle(title: String?) {
    val c = Vydko.colors
    if (title != null) {
        if (title.isNotEmpty()) {
            Box(Modifier.fillMaxWidth()) {
                Text(
                    title,
                    color = c.text,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .padding(vertical = 12.dp)
                        .fillMaxWidth()
                )
            }
        }
    }
}

@SuppressLint("ConfigurationScreenWidthHeight")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppBottomSheet(
    onDismiss: () -> Unit,
    showDragHandle: Boolean = true,
    content: @Composable (dismiss: () -> Unit) -> Unit
) {
    val c = Vydko.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val maxHeight = LocalConfiguration.current.screenHeightDp.dp * 0.6f

    val dismiss: () -> Unit = {
        scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = c.dialogBg,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = if (showDragHandle) {
            { BottomSheetDefaults.DragHandle() }
        } else {
            null
        }
    ) {
        Box(Modifier.heightIn(max = maxHeight)) {
            content(dismiss)
        }
    }
}


@Composable
private fun <T> OptionsSheetContent(
    title: String? = null,
    options: List<Pair<T, String>>,
    selected: T? = null,
    columns: Int = 1,
    contentAlignment: Alignment = Alignment.Center,
    fullWidthIndices: Set<Int> = emptySet(),
    dividerColor: Color = Vydko.colors.glassBorderSubtle,
    dividerThickness: Dp = 1.dp,
    showHorizontalDivider: Boolean = true,
    showVerticalDivider: Boolean = true,
    onSelect: (T) -> Unit
) {
    val safeColumns = columns.coerceAtLeast(1)
    val c = Vydko.colors

    Column(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
    ) {
        SetSheetTitle(title)

        LazyVerticalGrid(
            columns = GridCells.Fixed(safeColumns),
            horizontalArrangement = Arrangement.spacedBy(0.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp),
            contentPadding = PaddingValues(bottom = 16.dp),
            modifier = Modifier.weight(1f, fill = false)
        ) {
            itemsIndexed(
                items = options,
                span = { index, _ ->
                    GridItemSpan(if (index in fullWidthIndices) maxLineSpan else 1)
                }
            ) { index, (value, label) ->
                val isSelected = selected != null && value == selected
                val isFullWidth = index in fullWidthIndices
                val horizontalDivider =
                    (safeColumns == 1 || isFullWidth) && index < options.lastIndex && showHorizontalDivider

                val nextIndex = index + 1
                val hasNextItem = nextIndex < options.size
                val nextIsFullWidth = nextIndex in fullWidthIndices
                val verticalDivider =
                    safeColumns > 1 && !isFullWidth && hasNextItem && !nextIsFullWidth && showVerticalDivider

                Box(
                    Modifier
                        .fillMaxWidth()
                        .drawWithContent {
                            drawContent()

                            val strokeWidth = dividerThickness.toPx()

                            if (horizontalDivider) {
                                val y = size.height - strokeWidth / 2f
                                drawLine(
                                    color = dividerColor,
                                    start = Offset(0f, y),
                                    end = Offset(size.width, y),
                                    strokeWidth = strokeWidth
                                )
                            }

                            if (verticalDivider) {
                                val x = size.width - strokeWidth / 2f
                                drawLine(
                                    color = dividerColor,
                                    start = Offset(x, 0f),
                                    end = Offset(x, size.height),
                                    strokeWidth = strokeWidth
                                )
                            }
                        }
                        .padding(vertical = 6.dp)
                        .then(
                            if (isSelected) {
                                Modifier.glass(RectangleShape, selected = true)
                            } else {
                                Modifier
                            }
                        )
                        .clickable { onSelect(value) }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    contentAlignment = contentAlignment
                ) {
                    Text(
                        text = label,
                        color = if (isSelected) c.textForAccent else c.text,
                        fontSize = 16.sp
                    )
                }
            }
        }
    }
}

/** Шторка, що виїжджає знизу. [columns] > 1 показує варіанти сіткою (зручно для черг). */
@Composable
fun <T> OptionsBottomSheet(
    title: String? = null,
    options: List<Pair<T, String>>,
    selected: T? = null,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
    columns: Int = 1,
    contentAlignment: Alignment = Alignment.Center,
    fullWidthIndices: Set<Int> = emptySet(),
    showHorizontalDivider: Boolean = true,
    showVerticalDivider: Boolean = true
) = AppBottomSheet(
    onDismiss = onDismiss,
    showDragHandle = title.isNullOrBlank()
) { dismiss ->
    OptionsSheetContent(
        title = title,
        options = options,
        selected = selected,
        columns = columns,
        contentAlignment = contentAlignment,
        fullWidthIndices = fullWidthIndices,
        showVerticalDivider = showVerticalDivider,
        showHorizontalDivider = showHorizontalDivider
    ) { value ->
        onSelect(value)
        dismiss()
    }
}

@Composable
private fun InfoSheetContent(
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        SetSheetTitle(title)

        Column(
            Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp),
            content = content
        )
    }
}

@Composable
fun InfoBottomSheet(
    title: String? = null,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) = AppBottomSheet(
    onDismiss = onDismiss,
    showDragHandle = title.isNullOrBlank()
) {
    InfoSheetContent(title, content)
}
// --- Preview ---

@ThemePreviews
@Composable
private fun SubScreenPreview() = VydkoPreview {
    Box(Modifier.height(360.dp)) {
        SubScreen(
            title = "Налаштування",
            onBack = {},
            onClose = {},
            bottomBar = {
                NavActionBar(
                    first = NavButton(
                        text = stringResource(R.string.dialog_cancel),
                        onClick = {},
                    ),
                    second = NavButton(
                        text = stringResource(R.string.dialog_save),
                        primary = true,
                        onClick = {},
                    )
                )
            }
        ) {
            SectionTitle("Загальні")
            SettingsGroup(
                listOf(

                    SettingsItem(
                        R.drawable.ic_building,
                        "Постачальник",
                        "Yasno",
                        onClick = {},
                        trailing = RowTrailing.Chevron
                    ),
                    SettingsItem(
                        R.drawable.ic_globe,
                        "Мова",
                        "Українська",
                        onClick = {},
                        trailing = RowTrailing.Chevron
                    ),
                )
            )

            SectionTitle("Інше")
            SettingsRow(
                R.drawable.ic_bug,
                "Повідомити про помилку",
                danger = true,
                trailing = RowTrailing.Arrow
            ) {}
            SectionDescription("Опишіть проблему")
        }
    }
}

@ThemePreviews
@Composable
private fun GlassCardPreview() = VydkoPreview {
    GlassCard {
        Text("Заголовок картки", color = Vydko.colors.text, fontSize = 16.sp)
        Text(
            "Другорядний текст усередині скляної картки",
            color = Vydko.colors.textSecondary,
            fontSize = 13.sp
        )
    }
}

@ThemePreviews
@Composable
private fun SettingsRowPreview() = VydkoPreview {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SettingsRow(R.drawable.ic_globe, "Мова", "Українська") {}
        SettingsRow(R.drawable.ic_info, "Про застосунок", showDot = true, trailing = RowTrailing.Arrow) {}
        SettingsRow(R.drawable.ic_bug, "Повідомити про помилку", danger = true) {}
    }
}

/*@ThemePreviews
@Composable
private fun ChoiceDialogPreview() = VydkoPreview {
    ChoiceDialog(
        title = "Тема",
        options = listOf("system" to "Системна", "light" to "Світла", "dark" to "Темна"),
        selected = "system", onSelect = {}, onDismiss = {}
    )
}*/

@ThemePreviews
@Composable
private fun OptionsSheetContentQueuePreview() = VydkoPreview {
    Column(Modifier.background(Vydko.colors.dialogBg)) {
        OptionsSheetContent(
            title = "Черга",
            options = listOf("all" to "Усі") + (1..6).flatMap { g -> (1..2).map { "$g.$it" to "$g.$it" } },
            selected = "3.1", columns = 2, fullWidthIndices = setOf(0), onSelect = {}
        )
    }
}


@ThemePreviews
@Composable
private fun OptionsSheetContentDsoPreview() = VydkoPreview {
    Column(Modifier.background(Vydko.colors.dialogBg)) {
        OptionsSheetContent(
            title = "ОСР",
            options = listOf(
                "not_selected" to "Не обрано",
                "dnem" to "ДнЕМ",
                "cek" to "ЦЕК",
                "kem" to "КЕМ"
            ),
            selected = "not_selected", columns = 1, onSelect = {}
        )
    }
}