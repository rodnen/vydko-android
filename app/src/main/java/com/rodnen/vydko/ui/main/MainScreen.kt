package com.rodnen.vydko.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rodnen.vydko.R
import com.rodnen.vydko.config.Constants
import com.rodnen.vydko.config.DayType
import com.rodnen.vydko.config.DsoOption
import com.rodnen.vydko.config.SelectorSheet
import com.rodnen.vydko.config.SelectorType
import com.rodnen.vydko.core.Formatters
import com.rodnen.vydko.core.TimeUtils
import com.rodnen.vydko.core.UiText
import com.rodnen.vydko.data.local.NotificationSettings
import com.rodnen.vydko.domain.HouseInfo
import com.rodnen.vydko.domain.ScheduleData
import com.rodnen.vydko.domain.Selection
import com.rodnen.vydko.domain.SlotRow
import com.rodnen.vydko.domain.StatusType
import com.rodnen.vydko.ui.common.OptionsBottomSheet
import com.rodnen.vydko.ui.preview.PreviewData
import com.rodnen.vydko.ui.preview.ScreenPreviews
import com.rodnen.vydko.ui.preview.ThemePreviews
import com.rodnen.vydko.ui.preview.VydkoPreview
import com.rodnen.vydko.ui.theme.AppIcon
import com.rodnen.vydko.ui.theme.Vydko
import com.rodnen.vydko.ui.theme.glass
import kotlinx.coroutines.delay

/** Блок «стан електропостачання за адресою» (лише DTEK). */
data class HouseStatus(val info: HouseInfo?, val loading: Boolean)

/** Знімок усього, що потрібно головному екрану для відображення (без ViewModel). */
data class MainScreenState(
    val selection: Selection,
    val queueOptions: List<String>,
    val dsoOptions: List<DsoOption>,
    val content: ContentState,
    val dayType: DayType,
    val clock: Long,
    val refreshing: Boolean,
    val update: UpdateBanner?,
    /** Час найближчого сповіщення; null — сповіщення вимкнені або їх немає. */
    val nextNotification: Long?,
    val showAddressSection: Boolean,
    val showHousesStatusSection: Boolean,
    /** null — кнопку стану будинку не показуємо. */
    val house: HouseStatus?
)

class MainScreenActions(
    val onSelectGroup: (String) -> Unit = {},
    val onSelectDso: (DsoOption) -> Unit = {},
    val onRetry: () -> Unit = {},
    val onSelectDay: (DayType) -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onOpenSettings: () -> Unit = {}
)

/** Stateful-обгортка: збирає стан із [MainViewModel] і малює [MainScreenContent]. */
@Composable
fun MainScreen(vm: MainViewModel, onOpenSettings: () -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val fmt = remember(locale) { Formatters(locale) }
    val selection by vm.selection.collectAsState()
    val groups by vm.select.groups.collectAsState()

    val queueOptions = remember(groups, selection.group) {
        vm.select.queueOptions(selection.group)
    }

    // «Годинник» для підсвічування поточного слота та зворотного відліку
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis(); delay(30_000)
        }
    }

    val notif by vm.notificationSettings.collectAsState(NotificationSettings())
    val dates by vm.notificationDates.collectAsState(emptyList())
    val next = if (notif.enabled) dates.firstOrNull { it > now } else null

    val address = vm.address
    val showHouse = address.isDtek && address.visible && address.summary.isNotBlank()
    android.util.Log.d("AddressDebug", "address summary = ${address.cityText}")
    val state = MainScreenState(
        selection = selection,
        queueOptions = queueOptions,
        dsoOptions = vm.select.options(selection.provider),
        content = vm.content,
        dayType = vm.dayType,
        clock = vm.clock,
        refreshing = vm.refreshing,
        update = vm.update,
        nextNotification = next,
        showAddressSection = address.visible,
        showHousesStatusSection = showHouse,
        house = if (showHouse) HouseStatus(address.houseInfo, address.houseLoading) else null
    )
    val actions = remember(vm, onOpenSettings) {
        MainScreenActions(
            onSelectGroup = { vm.selectGroup(it) },
            onSelectDso = { vm.selectDso(it) },
            onRetry = { vm.loadData() },
            onSelectDay = { vm.selectDay(it) },
            onRefresh = { vm.refresh() },
            onOpenSettings = onOpenSettings
        )
    }

    MainScreenContent(state, actions, fmt, now) {
        AddressSection(
            address,
            notif,
            fmt,
            now,
            next,
            Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

/**
 * Весь UI головного екрана без залежності від ViewModel — саме його показують @Preview.
 * [addressSection] — слот для блоку адреси (у застосунку це [AddressSection], у прев'ю — [AddressSectionContent]).
 */
@Composable
fun MainScreenContent(
    state: MainScreenState,
    actions: MainScreenActions,
    fmt: Formatters,
    now: Long,
    addressSection: @Composable () -> Unit
) {

    val c = Vydko.colors
    val density = LocalDensity.current
    val updatedOn = (state.content as? ContentState.Data)?.data?.updatedOn
    val offlineSince = (state.content as? ContentState.Data)?.data?.staleSince
    var barHeight by remember { mutableStateOf(0.dp) }
    val fadeHeight = 40.dp

    Box(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .imePadding()
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .background(Vydko.colors.scene)
                .padding(vertical = 8.dp)
        ) {
            state.update?.let { UpdateBannerRow(it) }

            if (state.showAddressSection) addressSection()
            if (state.showHousesStatusSection) {
                HouseStatusButton(state.house?.info, state.house?.loading ?: true, fmt)
            }

            SelectorsRow(state, actions)

            offlineSince?.let { ts ->
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    OfflineChip(fmt, ts)
                }
            }

            updatedOn?.let { ts ->
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    UpdatedChip(fmt, ts)
                }
            }

            HorizontalDivider(color = c.glassBorderSubtle)

            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                ContentArea(state, actions, now, bottomInset = barHeight)
            }
        }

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

        BottomBar(
            clock = state.clock,
            dayType = state.dayType,
            hasUpdate = state.update != null,
            refreshing = state.refreshing,
            fmt = fmt,
            onSelectDay = actions.onSelectDay,
            onOpenSettings = actions.onOpenSettings,
            onRefresh = actions.onRefresh,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .onSizeChanged { barHeight = with(density) { it.height.toDp() } }
                .navigationBarsPadding()
        )
    }
}

@Composable
private fun UpdateBannerRow(banner: UpdateBanner) {
    val c = Vydko.colors
    val uri = LocalUriHandler.current
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .glass(RoundedCornerShape(50), highlighted = true)
                .clickable(enabled = banner.url != null) {
                    banner.url?.let {
                        runCatching {
                            uri.openUri(
                                it
                            )
                        }
                    }
                }
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppIcon(R.drawable.ic_arrows_reload, tint = c.accentText, size = 14.dp)
            Spacer(Modifier.width(8.dp))
            Text(
                stringResource(R.string.version_available_message).trim() + " " + banner.version,
                color = c.accentText,
                fontSize = 12.sp
            )
        }
    }
}

// --- Селектори черги та ОСР ---
@Composable
private fun SelectorsRow(state: MainScreenState, actions: MainScreenActions) {
    val sel = state.selection
    var sheet by rememberSaveable { mutableStateOf(SelectorSheet.NONE) }
    val allLabel = stringResource(R.string.all)

    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SelectBox(
            type = SelectorType.QUEUE,
            label = stringResource(R.string.queue),
            value = if (sel.group == Constants.DEFAULT_QUEUE) "" else sel.group,
            enabled = sel.dsoId != Constants.NONE,
            modifier = Modifier.weight(1f),
            onClick = { sheet = SelectorSheet.QUEUE },
        )
        SelectBox(
            type = SelectorType.DSO,
            label = stringResource(R.string.dso),
            value = if (sel.dsoId == Constants.NONE) "" else stringResource(sel.dso.labelRes),
            enabled = true,
            modifier = Modifier.weight(1f),
            onClick = { sheet = SelectorSheet.DSO }
        )
    }

    when (sheet) {
        SelectorSheet.QUEUE -> OptionsBottomSheet(
            options = state.queueOptions.map { q ->
                q to if (q == Constants.DEFAULT_QUEUE) allLabel else q
            },
            selected = sel.group,
            onSelect = actions.onSelectGroup,
            onDismiss = { sheet = SelectorSheet.NONE },
            columns = 2,
            fullWidthIndices = setOf(0)
        )

        SelectorSheet.DSO -> OptionsBottomSheet(
            options = state.dsoOptions.map { it to stringResource(it.labelRes) },
            selected = sel.dso,
            onSelect = actions.onSelectDso,
            onDismiss = { sheet = SelectorSheet.NONE }
        )

        else -> Unit
    }
}

@Composable
private fun SelectBox(
    type: SelectorType,
    label: String,
    value: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val c = Vydko.colors
    Box(modifier) {
        Column(
            Modifier
                .fillMaxWidth()
                .glass(RoundedCornerShape(13.dp))
                .clickable(enabled = enabled, onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Text(
                label,
                color = c.textSecondary,
                fontSize = 12.sp
            )
            Text(
                value.ifEmpty {
                    when (type) {
                        SelectorType.QUEUE -> stringResource(R.string.all)
                        SelectorType.DSO -> stringResource(R.string.dso_not_selected)
                    }
                },
                color = c.text,
                fontSize = 17.sp,
                maxLines = 1,
                fontWeight = FontWeight.Medium,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
            )
        }
    }
}

// --- Контент ---

@Composable
private fun ContentArea(
    screen: MainScreenState,
    actions: MainScreenActions,
    now: Long,
    bottomInset: Dp
) {
    val c = Vydko.colors
    when (val state = screen.content) {
        ContentState.Loading -> Column(
            Modifier
                .fillMaxSize()
                .padding(bottom = bottomInset),
            Arrangement.Center, Alignment.CenterHorizontally
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                    Modifier.size(24.dp),
                    color = c.accent,
                    strokeWidth = 3.dp
                )
                Spacer(Modifier.width(12.dp))
                Text(stringResource(R.string.loading), color = c.textSecondary)
            }
        }

        is ContentState.Error -> ErrorBox(state, onRetry = actions.onRetry)

        is ContentState.Data -> ScheduleList(state.data, now, bottomInset)
    }
}

@Composable
private fun ErrorBox(error: ContentState.Error, onRetry: () -> Unit) {
    val c = Vydko.colors
    val uri = LocalUriHandler.current
    Column(
        Modifier
            .fillMaxSize()
            .padding(24.dp),
        Arrangement.Center, Alignment.CenterHorizontally
    ) {
        Text(
            stringResource(R.string.load_error_title),
            color = c.text,
            fontSize = 16.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.load_error_reason) + " " + error.text.asString(),
            color = c.textSecondary, fontSize = 13.sp, textAlign = TextAlign.Center
        )
        error.url?.let { url ->
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.load_error_open_site),
                color = c.accentText,
                fontSize = 13.sp,
                modifier = Modifier
                    .clickable { runCatching { uri.openUri(url) } }
                    .padding(8.dp)
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.load_error_connection_help), color = c.textSecondary,
            fontSize = 12.sp, textAlign = TextAlign.Center
        )
        Text(
            stringResource(R.string.load_error_cache_before) + " " +
                    stringResource(R.string.load_error_clear_cache) + " " +
                    stringResource(R.string.load_error_cache_after),
            color = c.textSecondary, fontSize = 12.sp, textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(12.dp))
        Text(
            stringResource(R.string.retry), color = c.accentText, fontSize = 14.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(13.dp))
                .clickable(onClick = onRetry)
                .glass(RoundedCornerShape(13.dp), highlighted = true)
                .padding(horizontal = 12.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun ScheduleList(
    data: ScheduleData,
    now: Long,
    bottomInset: Dp
) {
    val state = rememberLazyListState()
    val nowMin = TimeUtils.minuteOfDay(now)
    val headerCount = (if (data.updatedOn != null) 1 else 0)

    // Прокрутка до поточного слота, якщо він далеко від початку
    LaunchedEffect(data) {
        val idx = data.rows.indexOfFirst { data.isToday && it.start <= nowMin && nowMin < it.end }
        if (idx >= 0 && data.rows[idx].index >= 4) state.animateScrollToItem(idx + headerCount)
        else state.scrollToItem(0)
    }

    LazyColumn(
        state = state,
        contentPadding = PaddingValues(
            start = 12.dp, end = 12.dp, top = 6.dp,
            bottom = 6.dp + bottomInset
        ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(data.rows, key = { "${it.turn}-${it.index}-${it.start}" }) { row ->
            SlotCard(row, selected = data.isToday && row.start <= nowMin && nowMin < row.end)
        }
        data.status?.let { st ->
            item("status") {
                Box(
                    Modifier
                        .fillParentMaxHeight()
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    StatusIndicator(st)
                }
            }
        }

    }
}

@Composable
private fun OfflineChip(fmt: Formatters, savedAt: Long) {
    val c = Vydko.colors
    Column(
        Modifier
            .fillMaxWidth()
            .glass(RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppIcon(R.drawable.ic_warning, tint = c.accentText, size = 16.dp)
            Spacer(Modifier.width(8.dp))
            Text(
                stringResource(R.string.offline_data_title),
                color = c.accentText,
                fontSize = 13.sp
            )
        }
        Text(
            stringResource(R.string.offline_data_saved_at, fmt.formatFullDate(savedAt)),
            color = c.textSecondary,
            fontSize = 12.sp
        )
    }
}

@Composable
private fun UpdatedChip(fmt: Formatters, ts: Long) {
    val c = Vydko.colors
    val u = fmt.updatedOn(ts) ?: return
    val prefix = when (u.kind) {
        Formatters.UpdatedKind.YESTERDAY -> stringResource(R.string.updated_yesterday_at)
        else -> stringResource(R.string.updated_at)
    }
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(8.dp)
                .glass(CircleShape)
                .background(c.statusBadgeOk)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            "${prefix.trim()} ${u.time}", color = c.textSecondary, fontSize = 12.sp,
        )
    }
}

@Composable
private fun SlotCard(row: SlotRow, selected: Boolean) {
    val c = Vydko.colors
    val shape = RoundedCornerShape(13.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .glass(shape)
            .then(if (row.isOutage) Modifier.background(c.outage) else Modifier)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (selected) {
                    Box(
                        Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .glass(CircleShape, highlighted = true)
                            .background(c.accent)
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    "${TimeUtils.minutesToTime(row.start)} - ${TimeUtils.minutesToTime(row.end)}",
                    color = c.text, fontSize = 16.sp, fontWeight = FontWeight.Medium
                )
            }
            Text(
                stringResource(if (row.isOutage) R.string.light_off else R.string.light_on),
                color = c.textSecondary, fontSize = 13.sp
            )
        }
        if (row.isOutage) {
            AppIcon(R.drawable.no_electricity, tint = c.textSecondary, size = 20.dp)
        }
        row.turn?.let {
            Spacer(Modifier.width(12.dp))
            Text(it, color = c.text, fontSize = 14.sp)
        }
    }
}

@Composable
private fun StatusIndicator(type: StatusType) {
    val c = Vydko.colors
    val (title, badge, txt, bg, border) = when (type) {
        StatusType.OK ->
            StatusStyle(
                stringResource(R.string.outages),
                stringResource(R.string.not_applicable),
                c.statusBadgeOk,
                c.statusBgOk,
                c.statusBorderOk
            )

        StatusType.WARNING ->
            StatusStyle(
                "⏳",
                stringResource(R.string.status_badge_warning),
                c.statusBadgeWarn,
                c.statusBgWarn,
                c.statusBorderWarn
            )

        StatusType.DANGER ->
            StatusStyle(
                "🚨",
                stringResource(R.string.status_badge_danger),
                c.statusBadgeDanger,
                c.statusBgDanger,
                c.statusBorderDanger
            )

        StatusType.INFO ->
            StatusStyle(
                "⏳",
                stringResource(R.string.status_badge_info),
                c.statusBadgeWarn,
                c.statusBgWarn,
                c.statusBorderWarn
            )

        StatusType.CHOOSE ->
            StatusStyle(
                "👆",
                stringResource(R.string.status_badge_choose),
                c.statusBadgeWarn,
                c.statusBgWarn,
                c.statusBorderWarn
            )
    }

    val shape = RoundedCornerShape(50)
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            title, color = c.text,
            fontSize = if (type == StatusType.OK) 26.sp else 56.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(12.dp))
        Text(
            badge, color = txt, fontSize = 14.sp, textAlign = TextAlign.Center,
            modifier = Modifier
                .clip(shape)
                .glass(shape)
                .background(bg)
                .border(1.dp, border, shape)
                .padding(horizontal = 16.dp, vertical = 8.dp)
        )
    }
}

private data class StatusStyle(val title: String, val badge: String, val txt: Color, val bg: Color, val border: Color)

// --- Preview ---

private fun previewState(
    selection: Selection = PreviewData.yasnoSelection,
    content: ContentState = ContentState.Data(PreviewData.schedule),
    dayType: DayType = DayType.TODAY,
    refreshing: Boolean = false,
    update: UpdateBanner? = null,
    nextNotification: Long? = null,
    showAddressSection: Boolean = true,
    showHousesStatusSection: Boolean = true,
    house: HouseStatus? = null
) = MainScreenState(
    selection = selection,
    queueOptions = PreviewData.queueOptions,
    dsoOptions = Constants.DSO_OPTIONS.getValue(selection.provider),
    content = content,
    dayType = dayType,
    clock = PreviewData.nowMillis,
    refreshing = refreshing,
    update = update,
    nextNotification = nextNotification,
    showAddressSection = showAddressSection,
    showHousesStatusSection = showHousesStatusSection,
    house = house
)

@Composable
private fun PreviewMainScreen(state: MainScreenState) = VydkoPreview(fillScreen = true) {
    MainScreenContent(state, MainScreenActions(), PreviewData.fmt, PreviewData.nowMillis) {
        AddressSectionContent(
            AddressUiState(
                cityText = "Верхньодніпровськ",
                streetText = "вул. Соборна",
                houseText = "12"
            ),
            AddressActions(),
            notif = NotificationSettings(enabled = true),
            fmt = PreviewData.fmt,
            now = PreviewData.nowMillis,
            next = PreviewData.nowMillis + 95 * 60_000L,
            Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@ScreenPreviews
@Composable
private fun MainScreenYasnoPreview() = PreviewMainScreen(
    previewState(
        update = UpdateBanner("1.1.0", null),
        nextNotification = PreviewData.nowMillis + 25 * 60_000L
    )
)

@ScreenPreviews
@Composable
private fun MainScreenDtekPreview() = PreviewMainScreen(
    previewState(
        selection = PreviewData.dtekSelection,
        house = HouseStatus(PreviewData.houseWithOutage, loading = false),
        dayType = DayType.TOMORROW
    )
)

@ScreenPreviews
@Composable
private fun MainScreenLoadingPreview() = PreviewMainScreen(
    previewState(content = ContentState.Loading, refreshing = true)
)

@ScreenPreviews
@Composable
private fun MainScreenErrorPreview() = PreviewMainScreen(
    previewState(content = ContentState.Error(UiText.plain("Timeout"), "https://app.yasno.ua"))
)

@ScreenPreviews
@Composable
private fun MainScreenChooseDsoPreview() = PreviewMainScreen(
    previewState(
        selection = PreviewData.notChosenSelection,
        content = ContentState.Data(ScheduleData.CHOOSE),
        showAddressSection = false
    )
)

@ThemePreviews
@Composable
private fun UpdateBannerPreview() = VydkoPreview { UpdateBannerRow(UpdateBanner("1.1.0", null)) }

@ThemePreviews
@Composable
private fun SelectBoxPreview() = VydkoPreview {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SelectBox(SelectorType.QUEUE,"Черга", "4.2", enabled = true, modifier = Modifier.weight(1f)) {}
        SelectBox(SelectorType.DSO, "ОСР", "", enabled = true, modifier = Modifier.weight(1f)) {}
    }
}

@ThemePreviews
@Composable
private fun SlotCardPreview() = VydkoPreview {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SlotCard(SlotRow(0, "1", 0, 240, isOutage = false), selected = false)
        SlotCard(SlotRow(1, "2", 240, 480, isOutage = true), selected = false)
        SlotCard(SlotRow(3, "4", 720, 960, isOutage = true), selected = true)
    }
}

@ThemePreviews
@Composable
private fun UpdatedChipPreview() = VydkoPreview {
    UpdatedChip(PreviewData.fmt, System.currentTimeMillis() - 20 * 60_000L)
}

@ThemePreviews
@Composable
private fun StatusIndicatorPreview() = VydkoPreview {
    Column {
        StatusType.entries.forEach { StatusIndicator(it) }
    }
}

@ThemePreviews
@Composable
private fun ErrorBoxPreview() = VydkoPreview {
    Box(
        Modifier
            .width(360.dp)
            .height(480.dp)
    ) {
        ErrorBox(ContentState.Error(UiText.plain("Timeout"), "https://app.yasno.ua"), onRetry = {})
    }
}
