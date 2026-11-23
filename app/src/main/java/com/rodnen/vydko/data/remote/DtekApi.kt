package com.rodnen.vydko.data.remote

import android.content.Context
import com.rodnen.vydko.R
import com.rodnen.vydko.config.Constants
import com.rodnen.vydko.core.ApiException
import com.rodnen.vydko.core.TimeUtils
import com.rodnen.vydko.core.UiText
import kotlinx.serialization.json.JsonObject

/**
 * DTEK API (сайти dnem / kem). Запити йдуть через прихований WebView,
 * бо сайт захищений Incapsula, яка потребує виконання JS.
 */
class DtekApi(val type: String, context: Context) {
    data class Urls(val origin: String, val referer: String, val ajax: String)

    val urls: Urls = when (type) {
        "dnem" -> Urls(Constants.DTEK_DNEM_ORIGIN, "${Constants.DTEK_DNEM_ORIGIN}/shutdowns", "${Constants.DTEK_DNEM_ORIGIN}/ajax")
        "kem" -> Urls(Constants.DTEK_KEM_ORIGIN, "${Constants.DTEK_KEM_ORIGIN}/shutdowns", "${Constants.DTEK_KEM_ORIGIN}/ajax")
        else -> throw ApiException(UiText.res(R.string.api_dtek_unknown_type, type))
    }

    private val csrfParam = when (type) {
        "dnem" -> "_csrf-dtek-dnem"
        else -> "_csrf-dtek-kem"
    }

    private val session = DtekWebSession(context)

    private suspend fun request(method: String, fields: List<Pair<String, String>>): JsonObject {
        val referer = urls.referer

        val params = LinkedHashMap<String, String>()
        params["method"] = method
        fields.forEachIndexed { i, (name, value) ->
            params["data[$i][name]"] = name
            params["data[$i][value]"] = value
        }

        var lastError: ApiException? = null
        repeat(MAX_ATTEMPTS) {
            val res = session.post(referer, urls.ajax, csrfParam, params)

            when {
                res.status == DtekWebSession.NO_TOKEN -> {
                    lastError = ApiException(UiText.res(R.string.api_dtek_csrf_missing), referer)
                    session.invalidate()
                }

                res.status in 200..299 -> {
                    try {
                        return Http.parseJson(res.body, referer) as? JsonObject
                            ?: throw ApiException(UiText.res(R.string.api_dtek_invalid_data), referer)
                    } catch (e: ApiException) {
                        // Швидше за все, замість JSON прийшла заглушка Incapsula
                        lastError = e
                        session.invalidate()
                    }
                }

                else -> {
                    lastError = ApiException(
                        UiText.res(
                            R.string.api_dtek_http_error,
                            res.status.toString(),
                            res.body.take(MAX_ERROR_BODY)
                        ),
                        referer
                    )
                    session.invalidate()
                }
            }
        }
        throw lastError ?: ApiException(UiText.res(R.string.api_dtek_page_load_error), referer)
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

    /** Звільняє WebView. Викликай, коли API більше не потрібне. */
    fun close() = session.close()

    private companion object {
        const val MAX_ERROR_BODY = 200
        const val MAX_ATTEMPTS = 2
    }
}