package com.rodnen.vydko.data.remote

import com.rodnen.vydko.R
import com.rodnen.vydko.core.ApiException
import com.rodnen.vydko.core.UiText
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request

/** Yasno API: графіки відключень та пошук адрес (міста, вулиці, будинки, група). */
class YasnoApi {
    private val base = "https://app.yasno.ua/api/blackout-service/public/shutdowns"

    private fun addressUrl(path: String, params: Map<String, String?>): String {
        val builder = "$base/addresses/v2/$path".toHttpUrl().newBuilder()
        params.forEach { (key, value) -> if (value != null) builder.addQueryParameter(key, value) }
        return builder.build().toString()
    }

    private suspend fun request(url: String): JsonElement {
        val text = Http.execute(Request.Builder().url(url).get().build(), url) { response ->
            ApiException(
                UiText.res(R.string.api_yasno_http_error, response.code.toString(), response.message),
                url
            )
        }
        return Http.parseJson(text, url)
    }

    suspend fun getPlannedOutages(regionId: String, dsoId: String): JsonObject {
        val url = "$base/regions/$regionId/dsos/$dsoId/planned-outages"
        return request(url) as? JsonObject
            ?: throw ApiException(UiText.res(R.string.error_unknown), url)
    }

    suspend fun getCities(regionId: String, dsoId: String, query: String): JsonElement =
        request(addressUrl("cities", mapOf("regionId" to regionId, "query" to query, "dsoId" to dsoId)))

    suspend fun getStreets(regionId: String, dsoId: String, cityId: String?, query: String): JsonElement =
        request(
            addressUrl(
                "streets",
                mapOf("regionId" to regionId, "cityId" to cityId, "query" to query, "dsoId" to dsoId)
            )
        )

    suspend fun getHouses(
        regionId: String, dsoId: String, cityId: String?, streetId: String?, query: String = ""
    ): JsonElement =
        request(
            addressUrl(
                "houses",
                mapOf(
                    "regionId" to regionId, "cityId" to cityId, "streetId" to streetId,
                    "query" to query, "dsoId" to dsoId
                )
            )
        )

    /** Група та підгрупа для будинку. */
    suspend fun getGroup(
        regionId: String, dsoId: String, cityId: String?, streetId: String?, houseId: String?
    ): JsonElement =
        request(
            addressUrl(
                "group",
                mapOf(
                    "regionId" to regionId, "cityId" to cityId, "streetId" to streetId,
                    "houseId" to houseId, "dsoId" to dsoId
                )
            )
        )
}
