package com.rodnen.vydko.domain

import com.rodnen.vydko.config.Constants
import com.rodnen.vydko.config.DayType
import com.rodnen.vydko.data.local.TableCache
import com.rodnen.vydko.data.remote.AddressService
import com.rodnen.vydko.data.remote.YasnoApi
import com.rodnen.vydko.domain.render.DtekRenderer
import com.rodnen.vydko.domain.render.YasnoRenderer
import com.rodnen.vydko.notifications.NotificationScheduler
import kotlinx.serialization.json.JsonObject

class ScheduleService(
    private val yasno: YasnoApi,
    private val address: AddressService,
    private val cache: TableCache,
    private val notifications: NotificationScheduler
) {
    private suspend fun <T : Any> cachedRaw(key: String, load: suspend () -> T): T {
        cache.getRaw<T>(key)?.let { return it }
        return cache.dedupe("rawreq:$key") {
            cache.getRaw<T>(key) ?: load().also { cache.setRaw(key, it) }
        }
    }

    suspend fun buildYasno(group: String, regionId: String, dsoId: String, currentDay: Int, dayType: DayType): ScheduleData {
        if (Constants.isInvalid(regionId, dsoId)) return ScheduleData.CHOOSE
        val key = "yasno:3:$group:$regionId:$dsoId:${dayType.id}"
        cache.get(key)?.let { return it }
        return cache.dedupe("req:$key") {
            cache.get(key) ?: run {
                val raw = cachedRaw("yasno-raw:$regionId:$dsoId") { yasno.getPlannedOutages(regionId, dsoId) }
                YasnoRenderer.render(raw, group, currentDay, dayType).also { cache.set(key, it) }
            }
        }
    }

    suspend fun buildDtek(type: String, group: String, dayType: DayType): ScheduleData {
        if (!Constants.isDtekApiType(type)) return ScheduleData.CHOOSE
        val key = "dtek:2:$type:$group:${dayType.id}"
        cache.get(key)?.let { return it }
        return cache.dedupe("req:$key") {
            cache.get(key) ?: run {
                val fact: JsonObject = cachedRaw("dtek-raw:$type") { address.fetchDtekFact(type) }
                DtekRenderer.render(fact, group, dayType).also { cache.set(key, it) }
            }
        }
    }

    private suspend fun buildFor(
        provider: com.rodnen.vydko.config.Provider, group: String, regionId: String, dsoId: String, dayType: DayType
    ): ScheduleData = when (provider) {
        com.rodnen.vydko.config.Provider.YASNO ->
            buildYasno(group, regionId, dsoId, java.time.LocalDate.now().dayOfMonth, dayType)
        com.rodnen.vydko.config.Provider.DTEK -> buildDtek(Constants.dtekTypeOf(dsoId), group, dayType)
    }

    suspend fun build(provider: com.rodnen.vydko.config.Provider, group: String, regionId: String, dsoId: String, dayType: DayType): ScheduleData {
        if (Constants.isInvalid(group, regionId, dsoId)) return ScheduleData.CHOOSE
        val data = buildFor(provider, group, regionId, dsoId, dayType)
        if (data.status != com.rodnen.vydko.domain.StatusType.CHOOSE) {
            val other = if (dayType == DayType.TODAY) DayType.TOMORROW else DayType.TODAY
            val otherDates = try {
                buildFor(provider, group, regionId, dsoId, other).outageDates
            } catch (e: kotlinx.coroutines.CancellationException) {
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
