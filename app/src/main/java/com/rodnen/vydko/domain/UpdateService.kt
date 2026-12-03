package com.rodnen.vydko.domain

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.rodnen.vydko.R
import com.rodnen.vydko.config.BuildType
import com.rodnen.vydko.config.Constants
import com.rodnen.vydko.core.ApiException
import com.rodnen.vydko.core.TimeUtils
import com.rodnen.vydko.core.UiText
import com.rodnen.vydko.data.local.AppCache
import com.rodnen.vydko.data.local.SettingsStore
import com.rodnen.vydko.data.local.UiPrefs
import com.rodnen.vydko.data.remote.Http
import com.rodnen.vydko.data.remote.primitiveContent
import com.rodnen.vydko.notifications.NotificationScheduler
import kotlinx.serialization.json.JsonObject
import okhttp3.Request

sealed interface UpdateResult {
    data class Success(val cmp: Int?, val latestVer: String, val url: String?) : UpdateResult
    data class RateLimited(val resetAt: Long) : UpdateResult
    data class Failure(val message: UiText) : UpdateResult
}

/** Перевірка релізів на GitHub (порт UpdateService + VersionManager). */
class UpdateService(
    private val context: Context,
    private val settings: SettingsStore,
    private val uiPrefs: UiPrefs,
    private val cache: AppCache
) {
    val currentVersion: String = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    }.getOrNull() ?: "0.0.0"

    val buildType = BuildType.fromVersion(currentVersion)
    suspend fun check(): UpdateResult {
        val url =
            "https://api.github.com/repos/${Constants.OWNER}/${Constants.REPO}/releases/latest"
        val text = try {
            Http.execute(
                Request.Builder().url(url).header("Accept", "application/vnd.github+json").build(),
                url
            ) { r ->
                if (r.code == 429 || (r.code == 403 && r.header("x-ratelimit-remaining") == "0")) {
                    val reset = r.header("x-ratelimit-reset")?.toLongOrNull()?.times(1000)
                        ?: (System.currentTimeMillis() + Constants.RATE_LIMIT_COOLDOWN_MS)
                    throw RateLimit(reset)
                }
                ApiException(UiText.res(R.string.update_github_unavailable, r.code.toString()), url)
            }
        } catch (e: RateLimit) {
            return UpdateResult.RateLimited(e.resetAt)
        } catch (e: ApiException) {
            return UpdateResult.Failure(e.text)
        }
        val obj = runCatching { Http.json.parseToJsonElement(text) as? JsonObject }.getOrNull()
            ?: return UpdateResult.Failure(UiText.res(R.string.update_github_invalid_response))
        val tag = obj["tag_name"].primitiveContent()
            ?: return UpdateResult.Failure(UiText.res(R.string.update_github_no_releases))
        val html = obj["html_url"].primitiveContent()
        val cmp = TimeUtils.semverCompare(currentVersion, tag, buildType)
        if (cmp == -1) {
            notifyUpdate(tag, html)
        }
        return UpdateResult.Success(cmp, tag, html)
    }

    private class RateLimit(val resetAt: Long) : ApiException(UiText.plain("rate limit"))

    private fun notifyUpdate(version: String, url: String?) {
        val granted = Build.VERSION.SDK_INT < 33 ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
        if (!granted || url == null) return
        val ctx = uiPrefs.localized(context)
        val pi = PendingIntent.getActivity(
            context, 2, Intent(Intent.ACTION_VIEW, Uri.parse(url)),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val n = NotificationCompat.Builder(context, Constants.CHANNEL_UPDATES)
            .setSmallIcon(R.drawable.ic_arrows_reload)
            .setContentTitle(ctx.getString(R.string.update_notification_title))
            .setContentText(ctx.getString(R.string.update_notification_message, version))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(NotificationScheduler.UPDATE_NOTIF_ID, n)
        } catch (ignored: SecurityException) {
        }
    }

    /** Результат перевірки з урахуванням cooldown і збереженням стану. */
    suspend fun performCheck(): UpdateResult {
        val meta = settings.updateMeta()
        val left = meta.rateLimitUntil - System.currentTimeMillis()
        if (left > 0) return UpdateResult.RateLimited(meta.rateLimitUntil)

        val result = check()
        when (result) {
            is UpdateResult.RateLimited -> {
                settings.saveUpdateMeta { it.copy(rateLimitUntil = result.resetAt) }
                cache.setUpdateCheck(result)
            }
            is UpdateResult.Success -> {
                settings.saveUpdateMeta {
                    it.copy(
                        state = result.cmp, lastCheck = System.currentTimeMillis(),
                        latestVer = result.latestVer, pendingUrl = result.url, rateLimitUntil = 0
                    )
                }
                cache.setUpdateCheck(result)
            }

            is UpdateResult.Failure -> Unit
        }
        return result
    }

    /** Автоперевірка раз на 6 годин; повертає (версія, url), якщо є оновлення. */
    suspend fun autoCheck(): Pair<String, String?>? {
        val meta = settings.updateMeta()
        val actual = TimeUtils.semverCompare(currentVersion, meta.latestVer, buildType)
        val fresh = System.currentTimeMillis() - meta.lastCheck < Constants.CHECK_INTERVAL_MS
        if (meta.rateLimitUntil > System.currentTimeMillis()) return cached(
            actual,
            meta.latestVer,
            meta.pendingUrl
        )
        if (meta.lastCheck == 0L || !fresh) {
            val r = performCheck()
            return if (r is UpdateResult.Success && r.cmp == -1) r.latestVer to r.url else null
        }
        return cached(actual, meta.latestVer, meta.pendingUrl)
    }

    private fun cached(state: Int?, ver: String?, url: String?) =
        if (state == -1 && ver != null) ver to url else null
}
