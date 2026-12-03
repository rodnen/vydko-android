package com.rodnen.vydko.data.local

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.rodnen.vydko.config.BuildType
import com.rodnen.vydko.config.Constants
import com.rodnen.vydko.config.Provider
import com.rodnen.vydko.core.TimeUtils
import com.rodnen.vydko.domain.AddressItem
import com.rodnen.vydko.domain.UpdateResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

@Serializable
class SelectCache(
    var group: String? = null,
    var dsoId: String? = null,
    var regionId: String? = null
)

@Serializable
class LocationCache(
    var city: AddressItem? = null,
    var street: AddressItem? = null,
    var house: AddressItem? = null,
    var group: String? = null
)

@Serializable
class HousesCache(
    val city: AddressItem?, val street: AddressItem?,
    val data: JsonElement, val updateTimestamp: Long?, val cachedAt: Long
)

@Serializable
class HouseDataCache(val data: JsonElement, val updateTimestamp: Long?, val fetchedAt: Long)

@Serializable
class DsoCache(
    var location: LocationCache = LocationCache(),
    var houses: HousesCache? = null,
    var houseData: HouseDataCache? = null
)

@Serializable
class ProviderCache(
    var select: SelectCache = SelectCache(),
    val byDso: MutableMap<String, DsoCache> = mutableMapOf()
)

@Serializable
class CacheRoot(
    val providers: MutableMap<String, ProviderCache> = mutableMapOf(),
    val groups: MutableMap<String, List<String>> = mutableMapOf()
)

/**
 * Порт CacheManager: вибір черги/ОСР та збережена адреса окремо для кожного постачальника,
 * плюс кеш списку будинків і стану електропостачання. Живе в пам'яті, запис — з debounce 300 мс.
 * Викликати з головного потоку (scope має бути Main).
 */
class AppCache(
    private val settings: SettingsStore,
    private val scope: CoroutineScope,
    private val currentVersion: String = "0.0.0"
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private var root = CacheRoot()
    private var saveJob: Job? = null
    private var loaded = false

    var activeProvider: Provider = Provider.YASNO
        private set

    var updateCheck by mutableStateOf<UpdateResult?>(null)
        private set

    suspend fun ensureLoaded() {
        if (!loaded) load()
    }

    suspend fun load() {
        saveJob?.cancel()
        activeProvider = Provider.fromId(settings.provider())
        root = settings.appCache()
            ?.let { runCatching { json.decodeFromString<CacheRoot>(it) }.getOrNull() }
            ?: CacheRoot()
        loadUpdateCheck()
        loaded = true
    }

    suspend fun loadUpdateCheck() {
        val meta = settings.updateMeta()
        updateCheck = when {
            meta.rateLimitUntil > System.currentTimeMillis() ->
                UpdateResult.RateLimited(meta.rateLimitUntil)

            meta.lastCheck > 0L && meta.latestVer != null -> {
                val buildType = BuildType.fromVersion(currentVersion)
                val actual = TimeUtils.semverCompare(currentVersion, meta.latestVer, buildType)
                UpdateResult.Success(actual, meta.latestVer, meta.pendingUrl)
            }

            else -> null
        }
    }

    @JvmName("setUpdateCheckResult")
    fun setUpdateCheck(result: UpdateResult) {
        if (result is UpdateResult.Success || result is UpdateResult.RateLimited) {
            updateCheck = result
        }
    }

    private fun scheduleSave() {
        saveJob?.cancel()
        saveJob = scope.launch {
            delay(300)
            settings.setAppCache(json.encodeToString(root))
        }
    }

    suspend fun setActiveProvider(provider: Provider) {
        settings.setProvider(provider.id)
        activeProvider = provider
    }

    private fun provider(p: Provider) = root.providers.getOrPut(p.id) { ProviderCache() }
    private fun dso(p: Provider, dsoId: String) = provider(p).byDso.getOrPut(dsoId) { DsoCache() }

    // --- select ---
    fun getSelect(p: Provider = activeProvider): SelectCache = provider(p).select

    fun updateSelect(p: Provider = activeProvider, block: SelectCache.() -> Unit) {
        provider(p).select.block()
        scheduleSave()
    }

    // --- групи за ОСР (dnem / kem / cek) ---
    fun getGroups(dsoKey: String): List<String> = root.groups[dsoKey].orEmpty()

    fun setGroups(dsoKey: String, groups: List<String>) {
        if (dsoKey.isEmpty() || dsoKey == Constants.NONE) return
        root.groups[dsoKey] = groups.toList()
        scheduleSave()
    }

    // --- location ---
    fun getLocation(p: Provider, dsoId: String): LocationCache = dso(p, dsoId).location

    fun updateLocation(p: Provider, dsoId: String, block: LocationCache.() -> Unit) {
        dso(p, dsoId).location.block()
        scheduleSave()
    }

    // --- houses (TTL 24 год) ---
    fun getHouses(
        p: Provider,
        dsoId: String,
        city: AddressItem?,
        street: AddressItem?
    ): HousesCache? {
        val e = dso(p, dsoId).houses ?: return null
        if (e.city != city || e.street != street) return null
        if (System.currentTimeMillis() - e.cachedAt > Constants.CACHE_TTL_HOUSES_MS) return null
        return e
    }

    fun setHouses(
        p: Provider,
        dsoId: String,
        city: AddressItem?,
        street: AddressItem?,
        data: JsonElement,
        ts: Long?
    ) {
        dso(p, dsoId).houses = HousesCache(city, street, data, ts, System.currentTimeMillis())
        scheduleSave()
    }

    // --- house data (TTL 30 хв від моменту завантаження) ---
    fun getHouseData(p: Provider, dsoId: String): HouseDataCache? = dso(p, dsoId).houseData

    fun isHouseDataFresh(p: Provider, dsoId: String): Boolean {
        val e = dso(p, dsoId).houseData ?: return false
        return System.currentTimeMillis() - e.fetchedAt < Constants.CACHE_TTL_HOUSE_DATA_MS
    }

    fun setHouseData(p: Provider, dsoId: String, data: JsonElement, ts: Long?) {
        dso(p, dsoId).houseData = HouseDataCache(data, ts, System.currentTimeMillis())
        scheduleSave()
    }

    fun clearHouseData(p: Provider, dsoId: String) {
        dso(p, dsoId).houseData = null
        scheduleSave()
    }

    /** Force-refresh: прибирає кешовані дані, лишає вибір і адресу. */
    fun clearProviderData(p: Provider) {
        provider(p).byDso.values.forEach { it.houses = null; it.houseData = null }
        scheduleSave()
    }

    fun clearAddressCaches() {
        root.providers.values.forEach { pc ->
            pc.byDso.values.forEach {
                it.houses = null; it.houseData = null
            }
        }
        root.groups.clear()
        scheduleSave()
    }
}
