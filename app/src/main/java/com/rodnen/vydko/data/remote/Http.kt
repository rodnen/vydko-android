package com.rodnen.vydko.data.remote

import com.rodnen.vydko.R
import com.rodnen.vydko.config.Constants
import com.rodnen.vydko.core.ApiException
import com.rodnen.vydko.core.UiText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.io.InterruptedIOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/** Cookie-jar у пам'яті: DTEK прив'язує CSRF-токен до сесійної cookie (credentials: 'include' у розширенні). */
class MemoryCookieJar : CookieJar {
    private val store = ConcurrentHashMap<String, MutableList<Cookie>>()

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        synchronized(this) {
            val list = store.getOrPut(url.host) { mutableListOf() }
            cookies.forEach { c ->
                list.removeAll { it.name == c.name && it.domain == c.domain && it.path == c.path }
                list.add(c)
            }
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> = synchronized(this) {
        val now = System.currentTimeMillis()
        store[url.host]?.filter { it.expiresAt > now && it.matches(url) }.orEmpty()
    }
}

object Http {
    const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/124.0.0.0 Mobile Safari/537.36"

    val json = Json { ignoreUnknownKeys = true; isLenient = true }

    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .callTimeout(Constants.FETCH_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .connectTimeout(Constants.FETCH_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .cookieJar(MemoryCookieJar())
            .addInterceptor { chain ->
                chain.proceed(
                    chain.request().newBuilder()
                        .header("User-Agent", USER_AGENT)
                        .header("Accept-Language", "uk-UA,uk;q=0.9,en;q=0.8")
                        .build()
                )
            }
            .build()
    }

    /**
     * Виконує запит і повертає тіло відповіді як текст.
     * @param errorUrl сторінка, яку покажемо користувачу в разі помилки
     * @param onHttpError формує помилку для неуспішного HTTP-статусу
     */
    suspend fun execute(
        request: Request,
        errorUrl: String? = request.url.toString(),
        client: OkHttpClient = Http.client,
        onHttpError: (Response) -> ApiException
    ): String = withContext(Dispatchers.IO) {
        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw onHttpError(response)
                response.body?.string().orEmpty()
            }
        } catch (e: ApiException) {
            throw e
        } catch (e: InterruptedIOException) { // SocketTimeoutException та callTimeout
            throw ApiException(
                UiText.res(R.string.api_request_timeout, (Constants.FETCH_TIMEOUT_MS / 1000).toString()),
                errorUrl, e
            )
        } catch (e: IOException) {
            throw ApiException(UiText.plain(e.message ?: e.toString()), errorUrl, e)
        }
    }

    fun parseJson(text: String, errorUrl: String?): JsonElement =
        try {
            json.parseToJsonElement(text)
        } catch (e: Exception) {
            throw ApiException(UiText.res(R.string.api_dtek_invalid_data), errorUrl, e)
        }
}
