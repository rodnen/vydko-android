package com.rodnen.vydko.ui.main

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.rodnen.vydko.AppContainer
import com.rodnen.vydko.R
import com.rodnen.vydko.VydkoApp
import com.rodnen.vydko.config.Constants
import com.rodnen.vydko.config.DayType
import com.rodnen.vydko.config.DsoOption
import com.rodnen.vydko.config.Provider
import com.rodnen.vydko.core.ApiException
import com.rodnen.vydko.core.UiText
import com.rodnen.vydko.data.local.NotificationSettings
import com.rodnen.vydko.data.local.ThemeMode
import com.rodnen.vydko.domain.ScheduleData
import com.rodnen.vydko.domain.SelectManager
import com.rodnen.vydko.domain.Selection
import com.rodnen.vydko.domain.UpdateResult
import com.rodnen.vydko.domain.address.AddressManager
import com.rodnen.vydko.ui.common.ToastKind
import com.rodnen.vydko.ui.common.ToastMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

sealed interface ContentState {
    data object Loading : ContentState
    data class Error(val text: UiText, val url: String?) : ContentState
    data class Data(val data: ScheduleData) : ContentState
}

data class UpdateBanner(val version: String, val url: String?)

/** Стан перевірки оновлення в «Про застосунок». */
sealed interface VersionState {
    data object Idle : VersionState
    data object Checking : VersionState
    data class Done(val result: UpdateResult) : VersionState
}

/** Стан завантаження й встановлення оновлення. */
sealed interface InstallState {
    data object Idle : InstallState
    data object Started : InstallState          // завантаження запущено, далі користувач встановлює сам
    data class Failed(val text: UiText) : InstallState
}

class MainViewModel(private val c: AppContainer) : ViewModel() {
    private val cache = c.appCache
    val select = SelectManager(cache)

    var ready by mutableStateOf(false); private set
    var dayType by mutableStateOf(DayType.TODAY); private set

    /** Завантажені дні: обидва вантажаться разом, тому перемикання між ними миттєве. */
    private var days by mutableStateOf<Map<DayType, ContentState>>(emptyMap())

    /** Стан поточного (вибраного) дня. */
    val content: ContentState get() = days[dayType] ?: ContentState.Loading
    var refreshing by mutableStateOf(false); private set
    var update by mutableStateOf<UpdateBanner?>(null); private set
    var versionState by mutableStateOf<VersionState>(VersionState.Idle); private set
    var install by mutableStateOf<InstallState>(InstallState.Idle); private set
    var cacheBytes by mutableLongStateOf(0L); private set
    /** Початок сьогоднішньої доби — для підписів дат; оновлюється при поверненні в застосунок. */
    var clock by mutableLongStateOf(System.currentTimeMillis()); private set

    private val _toasts = MutableSharedFlow<ToastMessage>(extraBufferCapacity = 8)
    val toasts: SharedFlow<ToastMessage> = _toasts

    val selection: StateFlow<Selection> get() = select.state
    val notificationSettings = c.settings.notificationSettingsFlow
    val notificationDates = c.settings.notificationDatesFlow
    val theme = c.uiPrefs.theme
    val language = c.uiPrefs.language

    val address = AddressManager(
        scope = viewModelScope,
        cache = cache,
        settings = c.settings,
        service = c.addressService,
        selectedGroup = { select.state.value.group },
        onGroupSelected = { g -> select.setGroup(g); loadData() },
        onError = { toast(it, ToastKind.ERROR) }
    )

    private var loadJob: Job? = null

    init {
        c.scheduleService.onNetworkAvailable = {
            if (ready) loadData(showLoading = false)
        }
        viewModelScope.launch {
            cache.ensureLoaded()
            select.reload()
            ready = true
            address.onSelectionChanged(select.state.value)
            loadData()
        }
        viewModelScope.launch {
            update = c.updateService.autoCheck()?.let { UpdateBanner(it.first, it.second) }
        }
    }

    // --- дані ---

    /**
     * [showLoading] = false — тихе оновлення (повернення в застосунок): старі дані лишаються
     * на екрані, поки приходять нові.
     */
    fun loadData(showLoading: Boolean = true) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch { fetch(showLoading) }
    }

    private suspend fun fetch(showLoading: Boolean = true) {
        val sel = select.state.value
        if (!sel.isValid) {
            days = DayType.entries.associateWith { ContentState.Data(ScheduleData.CHOOSE) }
            return
        }
        // Спінер лише при першому завантаженні або після зміни вибору.
        if (showLoading || days.isEmpty()) {
            days = DayType.entries.associateWith { ContentState.Loading }
        }

        val results = coroutineScope {
            DayType.entries.map { day ->
                async {
                    val state = loadDay(sel, day)
                    days = days + (day to state)      // день з'являється, щойно він готовий
                    state
                }
            }.awaitAll()
        }

        // Список груп приходить разом із розкладом. Якщо він змінився і вибрана група
        // зникла (наприклад, збережена стара «5.2»), updateGroups скине її на «Усі»,
        // і розклад треба завантажити заново.
        val loaded = results.firstNotNullOfOrNull { (it as? ContentState.Data)?.data }
        if (loaded != null && select.updateGroups(loaded.dsoKey, loaded.groups)) {
            loadData()
        }
    }

    private suspend fun loadDay(sel: Selection, day: DayType): ContentState = try {
        ContentState.Data(c.scheduleService.build(sel.provider, sel.group, sel.regionId, sel.dsoId, day))
    } catch (e: CancellationException) {
        throw e
    } catch (e: ApiException) {
        ContentState.Error(e.text, e.url)
    } catch (e: Exception) {
        ContentState.Error(UiText.plain(e.message ?: e.toString()), null)
    }

    fun selectDay(type: DayType) {
        if (type == dayType) return
        dayType = type
        // Дані вже завантажені — перемикаємося миттєво. Перезавантажуємо лише якщо день не вдалося отримати.
        if (days[type] !is ContentState.Data) loadData()
    }

    fun onResume() {
        clock = System.currentTimeMillis()
        if (ready) loadData(showLoading = false)    // тихо: без спінера, старі дані лишаються
    }

    // --- вибір ---

    fun selectDso(option: DsoOption) {
        select.setDso(option)
        address.onSelectionChanged(select.state.value)
        loadData()
    }

    fun selectGroup(group: String) {
        select.setGroup(group)
        loadData()
    }

    fun setProvider(provider: Provider) {
        if (provider == select.state.value.provider) return
        viewModelScope.launch {
            c.scheduleService.clearCache()
            cache.setActiveProvider(provider)
            select.setProvider(provider)
            address.onSelectionChanged(select.state.value)
            loadData()
        }
    }

    // --- оновлення ---

    fun refresh() {
        if (refreshing) return
        viewModelScope.launch {
            refreshing = true
            val started = System.currentTimeMillis()
            cache.clearProviderData(cache.activeProvider)
            c.scheduleService.clearCache()
            loadJob?.cancel()
            fetch()
            address.refreshHouseInfo()
            val remaining = Constants.REFRESH_MIN_DURATION_MS - (System.currentTimeMillis() - started)
            if (remaining > 0) delay(remaining)
            refreshing = false
            toast(UiText.res(R.string.updated), ToastKind.INFO)
        }
    }

    // --- налаштування ---

    fun setTheme(mode: ThemeMode) = c.uiPrefs.setTheme(mode)
    fun setLanguage(tag: String) = c.uiPrefs.setLanguage(tag)

    fun saveNotifications(s: NotificationSettings) {
        viewModelScope.launch {
            c.settings.saveNotificationSettings(s)
            c.notificationScheduler.applySettings()
            toast(UiText.res(R.string.dialog_timer_saved), ToastKind.SUCCESS)
        }
    }

    // --- про застосунок ---

    val appVersion get() = c.updateService.currentVersion

    fun loadAboutInfo() { cacheBytes = c.settings.sizeBytes() + c.offlineStore.sizeBytes() }

    fun clearCache() {
        viewModelScope.launch {
            c.scheduleService.clearCache()
            c.offlineStore.clear()
            cache.clearAddressCaches()
            delay(400)
            cacheBytes = c.settings.sizeBytes() + c.offlineStore.sizeBytes()
            toast(UiText.res(R.string.dialog_cache_cleared), ToastKind.SUCCESS)
        }
    }

    fun checkUpdate() {
        if (versionState is VersionState.Checking) return
        viewModelScope.launch {
            versionState = VersionState.Checking
            val r = c.updateService.performCheck()
            versionState = VersionState.Done(r)
            if (r is UpdateResult.Success && r.cmp == -1) update = UpdateBanner(r.latestVer, r.url)
        }
    }

    fun startUpdate(context: Context) {
        viewModelScope.launch {
            try {
                val apk = c.updateInstaller.resolveLatestApk()
                c.updateInstaller.download(context, apk)
                install = InstallState.Started
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiException) {
                install = InstallState.Failed(e.text)
            } catch (e: Exception) {
                install = InstallState.Failed(UiText.plain(e.message ?: e.toString()))
            }
        }
    }

    fun openDownloads(context: Context) = c.updateInstaller.openDownloads(context)

    suspend fun sendBugReport(problem: String, steps: String) =
        c.bugReporter.submit(problem, steps, select.state.value.provider.id)

    fun toast(text: UiText, kind: ToastKind = ToastKind.INFO) {
        _toasts.tryEmit(ToastMessage(text, kind))
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as VydkoApp
                MainViewModel(app.container)
            }
        }
    }
}
