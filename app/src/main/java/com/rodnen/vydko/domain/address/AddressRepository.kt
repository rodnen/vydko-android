package com.rodnen.vydko.domain.address

import com.rodnen.vydko.config.Constants
import com.rodnen.vydko.config.Provider
import com.rodnen.vydko.data.local.AppCache
import com.rodnen.vydko.data.remote.AddressService
import com.rodnen.vydko.data.remote.primitiveContent
import com.rodnen.vydko.core.TimeUtils
import com.rodnen.vydko.domain.AddressItem
import com.rodnen.vydko.domain.HouseInfo
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull

private val LABEL_KEYS = listOf("city", "street", "house", "name", "value", "title")

fun JsonElement.toAddressItem(): AddressItem? = when (this) {
    is JsonNull -> null
    is JsonPrimitive -> if (isString) AddressItem(null, content) else null
    is JsonObject -> {
        val label = LABEL_KEYS.firstNotNullOfOrNull { (this[it] as? JsonPrimitive)?.takeIf { p -> p !is JsonNull }?.content }
        label?.let { AddressItem(this["id"].primitiveContent(), it) }
    }
    else -> null
}

private fun JsonElement?.itemList(): List<AddressItem> = when (this) {
    is JsonArray -> mapNotNull { it.toAddressItem() }
    is JsonObject -> values.mapNotNull { it.toAddressItem() }
    else -> emptyList()
}

/** Порт InputDataService: пошук міст/вулиць/будинків і дані по будинку. Кидає ApiException при збої мережі. */
class AddressRepository(
    val provider: Provider,
    val dsoId: String,
    val regionId: String,
    private val service: AddressService,
    private val cache: AppCache
) {
    private val isYasno get() = provider == Provider.YASNO
    private val dtekType get() = Constants.dtekTypeOf(dsoId)
    val isKyiv get() = dsoId == Constants.DSO_KEM

    private var dtekMap: JsonElement? = null
    var houses: List<AddressItem> = emptyList()
        private set

    private fun norm(s: String) = s.replace(Regex("[\u2018'\u2032\u00B4`]"), "’").lowercase()

    // --- DTEK: мапа «місто -> вулиці» ---
    private suspend fun dtekStreetMap(): JsonElement {
        dtekMap?.let { return it }
        val resp = service.dtek(dtekType).getStreets(null)
        val map = resp["streets"] ?: resp
        dtekMap = map
        return map
    }

    private suspend fun loadCities(query: String): List<AddressItem> {
        if (isYasno) return service.yasno.getCities(regionId, dsoId, query).itemList()
        val map = dtekStreetMap()
        return (map as? JsonObject)?.keys?.map { AddressItem(null, it) }.orEmpty()
    }

    private suspend fun loadStreets(query: String, city: AddressItem?): List<AddressItem> {
        if (isYasno) return service.yasno.getStreets(regionId, dsoId, city?.id, query).itemList()
        val map = dtekStreetMap()
        val byCity = (map as? JsonObject)?.get(city?.label ?: "")
        return (byCity ?: map).itemList()
    }

    suspend fun searchCities(query: String): List<AddressItem> {
        val q = norm(query)
        return loadCities(q).filter { norm(it.label).contains(q) }.take(20)
    }

    suspend fun searchStreets(query: String, city: AddressItem?): List<AddressItem> {
        val q = norm(query)
        return loadStreets(q, city).filter { norm(it.label).contains(q) }.take(20)
    }

    suspend fun searchHouses(query: String, city: AddressItem?, street: AddressItem?): List<AddressItem> {
        val q = query.trim()
        if (!isYasno) return houses.filter { norm(it.label).contains(norm(q)) }.take(20)
        if (q.isEmpty()) return houses.take(20)
        if (!isKyiv && (city?.id == null || street?.id == null)) return emptyList()
        return yasnoHouses(city, street, q).take(20)
    }

    private suspend fun yasnoHouses(city: AddressItem?, street: AddressItem?, query: String): List<AddressItem> {
        val raw = service.yasno.getHouses(regionId, dsoId, city?.id, street?.id, query)
        val data = (raw as? JsonObject)?.get("data") ?: raw
        return data.itemList()
    }

    suspend fun isValidCity(city: AddressItem?): Boolean {
        if (city == null) return false
        if (!isYasno && dtekType == "kem") return false
        val label = city.label
        return loadCities(norm(label)).any { it.label.equals(label, ignoreCase = true) }
    }

    suspend fun isValidStreet(city: AddressItem?, street: AddressItem?): Boolean {
        if (street == null) return false
        if (isYasno && city == null) return false
        if (!isYasno && dtekType == "dnem" && city == null) return false
        val label = street.label
        return loadStreets(norm(label), city).any { it.label.equals(label, ignoreCase = true) }
    }

    /** Завантажує список будинків вулиці (для підказок). */
    suspend fun loadHouses(city: AddressItem?, street: AddressItem?) {
        houses = emptyList()
        if (street == null) return
        if (isYasno) {
            houses = yasnoHouses(city, street, "")
            return
        }
        cache.getHouses(provider, dsoId, city, street)?.let { entry ->
            houses = (entry.data as? JsonObject)?.keys?.map { AddressItem(null, it) }.orEmpty()
            return
        }
        val resp = service.dtek(dtekType).getHomeNum(city?.label, street.label)
        val data = (resp["data"] as? JsonObject) ?: resp
        val ts = parseTs(resp["updateTimestamp"])
        houses = data.keys.map { AddressItem(null, it) }
        cache.setHouses(provider, dsoId, city, street, data, ts)
    }

    private fun parseTs(el: JsonElement?): Long? {
        val p = el as? JsonPrimitive ?: return null
        if (p is JsonNull) return null
        return if (p.isString) TimeUtils.parseTimeDate(p.content) else p.longOrNull
    }

    /** Стан електропостачання/група для будинку. */
    suspend fun fetchHouseInfo(city: AddressItem?, street: AddressItem?, house: AddressItem): HouseInfo? {
        if (isYasno) {
            val raw = service.yasno.getGroup(regionId, dsoId, city?.id, street?.id, house.id) as? JsonObject ?: return null
            cache.setHouseData(provider, dsoId, raw, null)
            return parse(raw, null)
        }
        val resp = service.dtek(dtekType).getHomeNum(city?.label, street?.label ?: return null)
        val data = resp["data"] as? JsonObject
        val info = (data?.get(house.label) ?: (data?.get("data") as? JsonObject)?.get(house.label)) as? JsonObject
            ?: JsonObject(emptyMap())
        val ts = parseTs(resp["updateTimestamp"])
        cache.setHouseData(provider, dsoId, info, ts)
        return parse(info, ts)
    }

    fun cachedHouseInfo(): HouseInfo? {
        val e = cache.getHouseData(provider, dsoId) ?: return null
        return parse(e.data as? JsonObject, e.updateTimestamp)
    }

    fun parse(json: JsonObject?, ts: Long?): HouseInfo {
        if (json == null) return HouseInfo(null, null, null, null, ts)
        val group = if (provider == Provider.DTEK) {
            val reason = (json["sub_type_reason"] as? JsonArray)
                ?.firstNotNullOfOrNull { it.primitiveContent()?.trim()?.takeIf { s -> s.isNotEmpty() } }
            Regex("^(?:GPV)?(\\d+\\.\\d+)$", RegexOption.IGNORE_CASE).find(reason ?: "")?.groupValues?.get(1)
        } else {
            val g = json["group"].primitiveContent()?.takeIf { it != "null" }
            val s = json["subgroup"].primitiveContent()?.takeIf { it != "null" }
            if (g != null && s != null) "$g.$s" else null
        }
        return HouseInfo(
            group, json["sub_type"].primitiveContent()?.takeIf { it != "null" },
            json["start_date"].primitiveContent(), json["end_date"].primitiveContent(), ts
        )
    }
}
