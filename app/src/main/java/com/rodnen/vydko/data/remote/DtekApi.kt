package com.rodnen.vydko.data.remote

import com.rodnen.vydko.R
import com.rodnen.vydko.config.Constants
import com.rodnen.vydko.core.ApiException
import com.rodnen.vydko.core.TimeUtils
import com.rodnen.vydko.core.UiText
import kotlinx.serialization.json.JsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder

/**
 * DTEK API (сайти dnem / kem): спершу GET головної сторінки за CSRF-токеном,
 * потім POST на /ajax (так само, як у розширенні).
 */
class DtekApi(val type: String) {
    data class Urls(val origin: String, val referer: String, val ajax: String)

    val urls: Urls = when (type) {
        "dnem" -> Urls(Constants.DTEK_DNEM_ORIGIN, "${Constants.DTEK_DNEM_ORIGIN}/shutdowns", "${Constants.DTEK_DNEM_ORIGIN}/ajax")
        "kem" -> Urls(Constants.DTEK_KEM_ORIGIN, "${Constants.DTEK_KEM_ORIGIN}/shutdowns", "${Constants.DTEK_KEM_ORIGIN}/ajax")
        else -> throw ApiException(UiText.res(R.string.api_dtek_unknown_type, type))
    }

    private data class Csrf(val token: String, val param: String)

    private suspend fun fetchCsrf(): Csrf {
        val referer = urls.referer
        val html = Http.execute(
            Request.Builder().url(referer).get().build(), referer
        ) { ApiException(UiText.res(R.string.api_dtek_page_load_error), referer) }

        val token = Regex("<meta name=\"csrf-token\" content=\"(.*?)\">").find(html)?.groupValues?.get(1)
        val param = Regex("<meta name=\"csrf-param\" content=\"(.*?)\">").find(html)?.groupValues?.get(1)
            ?: "_csrf"
        if (token.isNullOrEmpty()) {
            throw ApiException(UiText.res(R.string.api_dtek_csrf_missing), referer)
        }
        return Csrf(token, param)
    }

    private fun encode(value: String) = URLEncoder.encode(value, "UTF-8")

    private suspend fun request(method: String, fields: List<Pair<String, String>>): JsonObject {
        val csrf = fetchCsrf()

        val params = LinkedHashMap<String, String>()
        params[csrf.param] = csrf.token
        params["method"] = method
        fields.forEachIndexed { i, (name, value) ->
            params["data[$i][name]"] = name
            params["data[$i][value]"] = value
        }
        val body = params.entries.joinToString("&") { "${encode(it.key)}=${encode(it.value)}" }
            .toRequestBody("application/x-www-form-urlencoded; charset=UTF-8".toMediaType())

        val referer = urls.referer
        val text = Http.execute(
            Request.Builder()
                .url(urls.ajax)
                .post(body)
                .header("X-Requested-With", "XMLHttpRequest")
                .header("Accept", "application/json, text/javascript, */*; q=0.01")
                .header("Referer", referer)
                .header("Origin", urls.origin.substringBefore("/ua"))
                .build(),
            referer
        ) { response ->
            val errorText = runCatching { response.body?.string().orEmpty() }.getOrDefault("").take(MAX_ERROR_BODY)
            ApiException(
                UiText.res(R.string.api_dtek_http_error, response.code.toString(), errorText),
                referer
            )
        }
        return Http.parseJson(text, referer) as? JsonObject
            ?: throw ApiException(UiText.res(R.string.api_dtek_invalid_data), referer)
    }

    /** Список вулиць. Для dnem потрібне місто; без нього, як і в розширенні, шлемо "undefined". */
    suspend fun getStreets(city: String? = null): JsonObject {
        val fields = if (type == "dnem") listOf("city" to (city ?: "undefined")) else emptyList()
        return request("getStreets", fields)
    }

    /** Будинки вулиці + «факт» (графіки). Для kem місто не потрібне. */
    suspend fun getHomeNum(city: String?, street: String): JsonObject {
        val dateStr = TimeUtils.dtekNow()
        val fields = if (type == "dnem") {
            listOf("city" to (city ?: "undefined"), "street" to street, "updateFact" to dateStr)
        } else {
            listOf("street" to street, "updateFact" to dateStr)
        }
        return request("getHomeNum", fields)
    }

    private companion object {
        const val MAX_ERROR_BODY = 200
    }
}
