package com.rodnen.vydko.data.remote

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.webkit.JavascriptInterface
import android.webkit.WebView
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume

/**
 * Прихований WebView, який проходить перевірку Incapsula (виконує її JS) і
 * виконує POST-запити зсередини сторінки: cookie та відбиток браузера підставляються автоматично.
 */
class DtekWebSession(context: Context) {

    class Response(val status: Int, val body: String)

    private val appCtx = context.applicationContext
    private val mutex = Mutex()
    private val pending = ConcurrentHashMap<String, CompletableDeferred<Response>>()
    private var webView: WebView? = null
    @Volatile private var readyAt = 0L

    private inner class Bridge {
        @JavascriptInterface
        fun onResult(id: String, status: Int, body: String) {
            pending.remove(id)?.complete(Response(status, body))
        }
    }

    /** POST x-www-form-urlencoded на [ajaxUrl]; CSRF-токен береться зі сторінки [pageUrl]. */
    suspend fun post(
        pageUrl: String,
        ajaxUrl: String,
        csrfParam: String,
        params: Map<String, String>
    ): Response = mutex.withLock {
        withContext(Dispatchers.Main) {
            val wv = ensureReady(pageUrl) ?: return@withContext Response(NO_TOKEN, "")

            val id = UUID.randomUUID().toString()
            val deferred = CompletableDeferred<Response>()
            pending[id] = deferred

            wv.evaluateJavascript(buildScript(id, ajaxUrl, csrfParam, params), null)

            try {
                withTimeout(REQUEST_TIMEOUT_MS) { deferred.await() }
            } catch (e: TimeoutCancellationException) {
                Response(TIMEOUT, "")
            } finally {
                pending.remove(id)
            }
        }
    }

    /** Наступний запит заново завантажить сторінку й візьме свіжий токен. */
    fun invalidate() {
        readyAt = 0L
    }

    fun close() {
        Handler(Looper.getMainLooper()).post {
            webView?.apply { stopLoading(); destroy() }
            webView = null
            readyAt = 0L
        }
    }

    // --- internals (усе на Main) ---

    @SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
    private fun createWebView(): WebView = WebView(appCtx).apply {
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        addJavascriptInterface(Bridge(), "VydkoBridge")
    }

    private suspend fun ensureReady(url: String): WebView? {
        val start = SystemClock.elapsedRealtime()
        val existing = webView
        if (existing != null && start - readyAt < SESSION_TTL_MS) return existing

        val wv = existing ?: createWebView().also { webView = it }
        wv.loadUrl(url)

        // Incapsula виконує свій скрипт і перезавантажує сторінку, тому опитуємо DOM
        val deadline = start + LOAD_TIMEOUT_MS
        while (SystemClock.elapsedRealtime() < deadline) {
            delay(500)
            if (hasToken(wv)) {
                readyAt = SystemClock.elapsedRealtime()
                return wv
            }
        }
        return null
    }

    private suspend fun hasToken(wv: WebView): Boolean = suspendCancellableCoroutine { c ->
        wv.evaluateJavascript(
            "!!document.querySelector('meta[name=\"csrf-token\"]')"
        ) { if (c.isActive) c.resume(it == "true") }
    }

    private fun buildScript(
        id: String,
        ajaxUrl: String,
        csrfParam: String,
        params: Map<String, String>
    ): String = """
        (function(id, url, csrfParam, params) {
          var t = document.querySelector('meta[name="csrf-token"]');
          if (!t) { VydkoBridge.onResult(id, $NO_TOKEN, ''); return; }
          var body = new URLSearchParams();
          body.append(csrfParam, t.content);
          Object.keys(params).forEach(function(k) { body.append(k, params[k]); });
          fetch(url, {
            method: 'POST',
            credentials: 'include',
            headers: {
              'X-Requested-With': 'XMLHttpRequest',
              'Accept': 'application/json, text/javascript, */*; q=0.01',
              'Content-Type': 'application/x-www-form-urlencoded; charset=UTF-8'
            },
            body: body.toString()
          }).then(function(r) {
            return r.text().then(function(txt) { VydkoBridge.onResult(id, r.status, txt); });
          }).catch(function(e) { VydkoBridge.onResult(id, $NETWORK_ERROR, String(e)); });
        })(${JSONObject.quote(id)}, ${JSONObject.quote(ajaxUrl)}, ${JSONObject.quote(csrfParam)}, ${JSONObject(params)});
    """.trimIndent()

    companion object {
        const val NO_TOKEN = 0
        const val NETWORK_ERROR = -1
        const val TIMEOUT = -2

        private const val SESSION_TTL_MS = 10 * 60_000L
        private const val LOAD_TIMEOUT_MS = 20_000L
        private const val REQUEST_TIMEOUT_MS = 20_000L
    }
}