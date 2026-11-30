package com.rodnen.vydko.domain

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.rodnen.vydko.config.Constants
import com.rodnen.vydko.config.DayType
import com.rodnen.vydko.data.local.OfflineStore
import com.rodnen.vydko.data.local.TableCache
import com.rodnen.vydko.data.remote.AddressService
import com.rodnen.vydko.data.remote.YasnoApi
import com.rodnen.vydko.domain.render.DtekRenderer
import com.rodnen.vydko.domain.render.YasnoRenderer
import com.rodnen.vydko.notifications.NotificationScheduler
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonObject
import com.rodnen.vydko.domain.render.extractDtekGroups
import com.rodnen.vydko.domain.render.extractYasnoGroups

class ScheduleService(
    context: Context,
    private val yasno: YasnoApi,
    private val address: AddressService,
    private val cache: TableCache,
    private val notifications: NotificationScheduler,
    private val offline: OfflineStore
) {
    private class Raw(val data: JsonObject, val staleSince: Long?)

    var onNetworkAvailable: (() -> Unit)? = null

    private val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    init {
        try {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            connectivityManager?.registerNetworkCallback(request, object : ConnectivityManager.NetworkCallback() {
                private var firstCheck = true
                override fun onAvailable(network: Network) {
                    if (firstCheck) {
                        firstCheck = false
                        return
                    }
                    cache.clear()
                    onNetworkAvailable?.invoke()
                }
            })
        } catch (_: Exception) {}
    }

    private fun isNetworkAvailable(): Boolean {
        val cm = connectivityManager ?: return true
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private suspend fun <T : Any> cachedRaw(key: String, load: suspend () -> T): T {
        cache.getRaw<T>(key)?.let { return it }
        return cache.dedupe("rawreq:$key") {
            cache.getRaw<T>(key) ?: load().also { cache.setRaw(key, it) }
        }
    }

    /**
     * Сира відповідь API: з мережі (і запис на диск) або, якщо мережа недоступна,
     * остання збережена копія. Помилку повертаємо лише коли копії немає.
     */
    private suspend fun loadRaw(key: String, load: suspend () -> JsonObject): Raw {
        if (!isNetworkAvailable()) {
            val saved = offline.load(key) ?: throw IllegalStateException("No internet connection")
            return Raw(saved.data, saved.savedAt)
        }
        return try {
            Raw(cachedRaw(key) { load().also { offline.save(key, it) } }, null)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val saved = offline.load(key) ?: throw e
            Raw(saved.data, saved.savedAt)
        }
    }

    suspend fun buildYasno(
        group: String, regionId: String, dsoId: String, currentDay: Int, dayType: DayType
    ): ScheduleData {
        if (Constants.isInvalid(regionId, dsoId)) return ScheduleData.CHOOSE
        val key = "yasno:$group:$regionId:$dsoId:${dayType.id}"
        cache.get(key)?.let { return it }
        return cache.dedupe("req:$key") {
            cache.get(key) ?: run {
                val raw = loadRaw("yasno-raw:$regionId:$dsoId") {
                    yasno.getPlannedOutages(
                        regionId, dsoId
                    )
                }
                val result = YasnoRenderer.render(raw.data, group, currentDay, dayType).copy(
                        groups = extractYasnoGroups(raw.data),
                        dsoKey = Constants.dtekTypeOf(dsoId),
                        staleSince = raw.staleSince
                    )
                // Збережену копію не кладемо в кеш пам'яті, щоб після повернення
                // інтернету не показувати її як свіжу.
                if (raw.staleSince == null) cache.set(key, result)
                result
            }
        }
    }

    suspend fun buildDtek(type: String, group: String, dayType: DayType): ScheduleData {
        if (!Constants.isDtekApiType(type)) return ScheduleData.CHOOSE
        val key = "dtek:$type:$group:${dayType.id}"
        cache.get(key)?.let { return it }
        return cache.dedupe("req:$key") {
            cache.get(key) ?: run {
                val raw = loadRaw("dtek-raw:$type") { address.fetchDtekFact(type) }
                val result = DtekRenderer.render(raw.data, group, dayType).copy(
                        groups = extractDtekGroups(raw.data),
                        dsoKey = type,
                        staleSince = raw.staleSince
                    )
                if (raw.staleSince == null) cache.set(key, result)
                result
            }
        }
    }

    private suspend fun buildFor(
        provider: com.rodnen.vydko.config.Provider,
        group: String,
        regionId: String,
        dsoId: String,
        dayType: DayType
    ): ScheduleData = when (provider) {
        com.rodnen.vydko.config.Provider.YASNO -> buildYasno(
            group,
            regionId,
            dsoId,
            java.time.LocalDate.now().dayOfMonth,
            dayType
        )

        com.rodnen.vydko.config.Provider.DTEK -> buildDtek(
            Constants.dtekTypeOf(dsoId), group, dayType
        )
    }

    suspend fun build(
        provider: com.rodnen.vydko.config.Provider,
        group: String,
        regionId: String,
        dsoId: String,
        dayType: DayType
    ): ScheduleData {
        if (Constants.isInvalid(group, regionId, dsoId)) return ScheduleData.CHOOSE
        val data = buildFor(provider, group, regionId, dsoId, dayType)
        if (data.status != StatusType.CHOOSE && data.staleSince == null) {
            val other = if (dayType == DayType.TODAY) DayType.TOMORROW else DayType.TODAY
            val otherDates = try {
                buildFor(provider, group, regionId, dsoId, other).outageDates
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                emptyList()
            }
            notifications.saveOutageSchedule(data.outageDates + otherDates)
        }
        return data
    }

    fun clearCache() = cache.clear()
}
