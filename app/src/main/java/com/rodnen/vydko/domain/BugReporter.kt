package com.rodnen.vydko.domain

import android.content.Context
import android.os.Build
import com.rodnen.vydko.R
import com.rodnen.vydko.config.Constants
import com.rodnen.vydko.core.ApiException
import com.rodnen.vydko.core.UiText
import com.rodnen.vydko.data.remote.Http
import okhttp3.FormBody
import okhttp3.Request
import java.util.Locale

/** Відправка звіту про помилку в Google Forms (як у розширенні). */
class BugReporter(private val context: Context) {
    suspend fun submit(problem: String, steps: String, provider: String) {
        val dm = context.resources.displayMetrics
        val version = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: ""
        val values = mapOf(
            "error" to problem,
            "stack" to steps,
            "mode" to provider,
            "userAgent" to "Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT}), ${Build.MANUFACTURER} ${Build.MODEL}",
            "platform" to "Android",
            "language" to Locale.getDefault().toLanguageTag(),
            "screen" to "${dm.widthPixels}x${dm.heightPixels}",
            "version" to version
        )
        val body = FormBody.Builder().apply {
            Constants.BUG_FIELDS.forEach { (k, entry) -> values[k]?.let { add(entry, it) } }
            add("entry.APP_ID", "vydko-android")
        }.build()
        Http.execute(Request.Builder().url(Constants.BUG_ENDPOINT).post(body).build(), null) {
            ApiException(UiText.res(R.string.dialog_bug_send_error))
        }
    }
}
