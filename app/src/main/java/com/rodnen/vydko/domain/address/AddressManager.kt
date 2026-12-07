package com.rodnen.vydko.domain.address

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.rodnen.vydko.config.Constants
import com.rodnen.vydko.config.Provider
import com.rodnen.vydko.core.ApiException
import com.rodnen.vydko.core.UiText
import com.rodnen.vydko.data.local.AppCache
import com.rodnen.vydko.data.local.LocationCache
import com.rodnen.vydko.data.local.SettingsStore
import com.rodnen.vydko.data.remote.AddressService
import com.rodnen.vydko.domain.AddressItem
import com.rodnen.vydko.domain.HouseInfo
import com.rodnen.vydko.domain.Selection
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.min
import kotlin.math.pow
import kotlin.time.Duration.Companion.milliseconds

enum class AddressField { CITY, STREET, HOUSE }

/** Порт InputManager: три поля адреси з підказками, збереження адреси й стан електропостачання. */
class AddressManager(
    private val scope: CoroutineScope,
    private val cache: AppCache,
    private val settings: SettingsStore,
    private val service: AddressService,
    private val selectedGroup: () -> String,
    private val onGroupSelected: suspend (String) -> Unit,
    private val onError: (UiText) -> Unit,
    private val searchDebounceMillis: Long = 500L
) {
    // --- стан для UI (Compose snapshot state) ---
    var visible by mutableStateOf(false); private set
    var extended by mutableStateOf(false); private set
    var cityLocked by mutableStateOf(false); private set
    var cityText by mutableStateOf("")
    var streetText by mutableStateOf("")
    var houseText by mutableStateOf("")
    var suggestFor by mutableStateOf<AddressField?>(null); private set
    var suggestions by mutableStateOf<List<AddressItem>>(emptyList()); private set
    var houseInfo by mutableStateOf<HouseInfo?>(null); private set
    var houseLoading by mutableStateOf(false); private set

    private var city: AddressItem? = null
    private var street: AddressItem? = null
    private var house: AddressItem? = null

    private var repo: AddressRepository? = null
    private var sel: Selection? = null
    private var searchJob: Job? = null
    private var initJob: Job? = null
    private val tokens = IntArray(3)

    val isDtek get() = sel?.provider == Provider.DTEK
    val summary: String
        get() = listOf(cityText, streetText, houseText).filter { it.isNotBlank() }.joinToString(", ")

    // --- ініціалізація / зміна ОСР ---

    fun onSelectionChanged(selection: Selection) {
        val same = sel?.provider == selection.provider && sel?.dsoId == selection.dsoId
        sel = selection
        if (selection.dso.value == Constants.NONE) { remove(); return }
        if (same && visible) return
        render(selection)
    }

    private fun remove() {
        initJob?.cancel(); searchJob?.cancel()
        visible = false; repo = null
        city = null; street = null; house = null
        cityText = ""; streetText = ""; houseText = ""
        suggestions = emptyList(); suggestFor = null; houseInfo = null
    }

    private fun render(s: Selection) {
        remove()
        val r = AddressRepository(s.provider, s.dsoId, s.regionId, service, cache)
        repo = r
        visible = true
        cityLocked = r.isKyiv
        if (r.isKyiv) { city = AddressItem(null, Constants.KYIV_CITY); cityText = Constants.KYIV_CITY }

        val loc = cache.getLocation(r.provider, r.dsoId)
        if (!r.isKyiv && loc.city != null) assign(AddressField.CITY, loc.city)
        if (loc.street != null) assign(AddressField.STREET, loc.street)
        if (loc.house != null) assign(AddressField.HOUSE, loc.house)
        houseInfo = if (r.provider == Provider.DTEK) r.cachedHouseInfo() else null

        initJob = scope.launch {
            extended = settings.extended()
            loadSaved(r, loc)
        }
    }

    /** Відновлює збережену адресу. Якщо мережа недоступна — довіряємо кешу. */
    private suspend fun loadSaved(r: AddressRepository, loc: LocationCache) {
        suspend fun valid(block: suspend () -> Boolean) =
            try { block() } catch (e: CancellationException) { throw e } catch (e: Exception) { true }

        if (!r.isKyiv) {
            val c = loc.city ?: return
            if (!valid { r.isValidCity(c) }) {
                clear(AddressField.CITY)
                return
            }
        }
        val st = loc.street ?: return
        if (!r.isKyiv && !valid { r.isValidStreet(city, st) }) {
            clear(AddressField.STREET)
            return
        }
        try { r.loadHouses(city, st) } catch (e: CancellationException) { throw e } catch (ignored: Exception) {}

        if (loc.house == null) return
        if (loc.group != null && loc.group != selectedGroup()) onGroupSelected(loc.group!!)
        if (r.provider == Provider.DTEK && !cache.isHouseDataFresh(r.provider, r.dsoId)) refreshHouseInfo()
    }

    private fun assign(field: AddressField, item: AddressItem?) {
        when (field) {
            AddressField.CITY -> { city = item; cityText = item?.label.orEmpty() }
            AddressField.STREET -> { street = item; streetText = item?.label.orEmpty() }
            AddressField.HOUSE -> { house = item; houseText = item?.label.orEmpty() }
        }
    }

    fun toggleExtended() {
        extended = !extended
        scope.launch { settings.setExtended(extended) }
        if (!extended) closeSuggestions()
    }

    // --- введення ---

    fun onTextChange(field: AddressField, text: String) {
        when (field) {
            AddressField.CITY -> cityText = text
            AddressField.STREET -> streetText = text
            AddressField.HOUSE -> houseText = text
        }
        val dependsOk = when (field) {
            AddressField.CITY -> true
            AddressField.STREET -> city != null
            AddressField.HOUSE -> street != null
        }
        val token = ++tokens[field.ordinal]
        searchJob?.cancel()
        if (!dependsOk || text.trim().isEmpty() && field != AddressField.HOUSE) { closeSuggestions(); return }
        val r = repo ?: return
        searchJob = scope.launch {
            delay(searchDebounceMillis.milliseconds)
            val matches = try {
                when (field) {
                    AddressField.CITY -> r.searchCities(text.trim())
                    AddressField.STREET -> r.searchStreets(text.trim(), city)
                    AddressField.HOUSE -> r.searchHouses(text.trim(), city, street)
                }
            } catch (e: CancellationException) { throw e } catch (ignored: Exception) { emptyList() }
            if (tokens[field.ordinal] != token) return@launch
            suggestions = matches
            suggestFor = if (matches.isEmpty()) null else field
        }
    }

    fun closeSuggestions() { suggestFor = null; suggestions = emptyList() }

    /** Втрата фокуса: точний збіг обираємо, невалідне значення очищуємо. */
    fun onFocusLost(field: AddressField) {
        if (field == AddressField.HOUSE) return
        val r = repo ?: return
        val text = (if (field == AddressField.CITY) cityText else streetText).trim()
        val current = if (field == AddressField.CITY) city else street
        if (current != null && text == current.label) return
        val token = ++tokens[field.ordinal]
        scope.launch {
            val match = try {
                if (text.isEmpty()) null else when (field) {
                    AddressField.CITY -> r.searchCities(text).firstOrNull { it.label.equals(text, true) }
                    else -> r.searchStreets(text, city).firstOrNull { it.label.equals(text, true) }
                }
            } catch (e: CancellationException) { throw e } catch (ignored: Exception) { null }
            if (tokens[field.ordinal] != token) return@launch
            if (match != null) select(field, match) else clear(field)
        }
    }

    fun clear(field: AddressField) {
        val p = sel ?: return
        when (field) {
            AddressField.CITY -> { if (cityLocked) return; assign(field, null); clear(AddressField.STREET) }
            AddressField.STREET -> { assign(field, null); clear(AddressField.HOUSE) }
            AddressField.HOUSE -> { assign(field, null); houseInfo = null; repo?.let { } }
        }
        cache.updateLocation(p.provider, p.dsoId) {
            when (field) {
                AddressField.CITY -> city = null
                AddressField.STREET -> street = null
                AddressField.HOUSE -> house = null
            }
        }
        closeSuggestions()
    }

    fun select(field: AddressField, item: AddressItem) {
        val p = sel ?: return
        val r = repo ?: return
        tokens[field.ordinal]++
        closeSuggestions()
        assign(field, item)
        cache.updateLocation(p.provider, p.dsoId) {
            when (field) {
                AddressField.CITY -> city = item
                AddressField.STREET -> street = item
                AddressField.HOUSE -> house = item
            }
        }
        when (field) {
            AddressField.CITY -> clear(AddressField.STREET)
            AddressField.STREET -> {
                clear(AddressField.HOUSE)
                scope.launch {
                    try { r.loadHouses(city, item) } catch (e: CancellationException) { throw e }
                    catch (e: ApiException) { onError(e.text) } catch (ignored: Exception) {}
                }
            }
            AddressField.HOUSE -> scope.launch { applyHouse(r, p, item) }
        }
    }

    private suspend fun applyHouse(r: AddressRepository, p: Selection, item: AddressItem) {
        houseLoading = true
        try {
            val info = r.fetchHouseInfo(city, street, item) ?: return
            val group = info.group ?: Constants.DEFAULT_QUEUE
            cache.updateLocation(p.provider, p.dsoId) { this.group = group }
            if (group != selectedGroup()) onGroupSelected(group)
            houseInfo = if (p.provider == Provider.DTEK) info else null
        } catch (e: CancellationException) {
            throw e
        } catch (e: ApiException) {
            onError(e.text)
        } catch (ignored: Exception) {
        } finally {
            houseLoading = false
        }
    }

    /** Оновлює стан електропостачання (DTEK). Повертає true при успіху. */
    suspend fun refreshHouseInfo(): Boolean {
        val r = repo ?: return false
        val s = street ?: return false
        val h = house ?: return false
        if (r.provider != Provider.DTEK) return true
        return try {
            houseLoading = true
            val info = r.fetchHouseInfo(city, s, h)
            if (info != null) houseInfo = info
            info != null
        } catch (e: CancellationException) {
            throw e
        } catch (ignored: Exception) {
            false
        } finally {
            houseLoading = false
        }
    }

    /** Цикл автооновлення (DTEK, TTL 30 хв). Запускати, поки екран видимий. */
    suspend fun autoRefreshLoop() {
        var retry = 0
        while (true) {
            val ready = isDtek && repo != null && street != null && house != null
            if (!ready) { delay(3_000); continue }
            if (cache.isHouseDataFresh(repo!!.provider, repo!!.dsoId)) {
                retry = 0
                val ts = cache.getHouseData(repo!!.provider, repo!!.dsoId)!!.fetchedAt
                delay(maxOf(1_000L, ts + Constants.CACHE_TTL_HOUSE_DATA_MS - System.currentTimeMillis()))
            } else {
                val ok = refreshHouseInfo()
                retry = if (ok) 0 else retry + 1
                delay(if (ok) 1_000L else min(5_000.0 * 1.5.pow(retry), 120_000.0).toLong())
            }
        }
    }
}
