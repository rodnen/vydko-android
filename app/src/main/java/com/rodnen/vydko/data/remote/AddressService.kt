package com.rodnen.vydko.data.remote

import android.content.Context
import com.rodnen.vydko.R
import com.rodnen.vydko.config.Constants
import com.rodnen.vydko.core.ApiException
import com.rodnen.vydko.core.UiText
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonPrimitive

/** Фасад над Yasno/DTEK API (аналог background/addressService.js). */
class AddressService(
    context: Context,
    val yasno: YasnoApi = YasnoApi()
) {
    private val appContext = context.applicationContext
    private val dtekApis = mutableMapOf<String, DtekApi>()

    fun dtek(type: String): DtekApi {
        if (!Constants.isDtekApiType(type)) {
            throw ApiException(UiText.res(R.string.api_dtek_unknown_type, type))
        }
        return synchronized(dtekApis) {
            dtekApis.getOrPut(type) { DtekApi(type, appContext) }
        }
    }


    /** Параметри, за якими завантажуємо «факт» (графіки) DTEK. */
    private data class Default(val city: String?, val street: String)

    private fun defaultFor(type: String) = when (type) {
        "dnem" -> Default("м. Дніпро", "тупик Шкільний")
        else -> Default(null, "бул. Шевченка Тараса")
    }

    /** Завантажує «fact» DTEK. Некоректну відповідь перетворює на помилку. */
    suspend fun fetchDtekFact(type: String): JsonObject {
        val api = dtek(type)
        val d = defaultFor(type)
        val response = api.getHomeNum(d.city, d.street)
        val failed = (response["result"] as? JsonPrimitive)?.booleanOrNull == false ||
                (response["success"] as? JsonPrimitive)?.booleanOrNull == false
        val fact = response["fact"] as? JsonObject
        if (failed || fact == null) {
            throw ApiException(UiText.res(R.string.api_dtek_invalid_data), api.urls.referer)
        }
        return fact
    }

    /** Звільняє WebView усіх DTEK-сесій. */
    fun close() = synchronized(dtekApis) {
        dtekApis.values.forEach { it.close() }
        dtekApis.clear()
    }
}

fun JsonElement?.primitiveContent(): String? =
    runCatching { this?.jsonPrimitive?.content }.getOrNull()