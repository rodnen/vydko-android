package com.rodnen.vydko.domain

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import com.rodnen.vydko.R
import com.rodnen.vydko.config.Constants
import com.rodnen.vydko.core.ApiException
import com.rodnen.vydko.core.UiText
import com.rodnen.vydko.data.remote.Http
import com.rodnen.vydko.data.remote.primitiveContent
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import okhttp3.Request

data class ApkInfo(val version: String, val url: String, val size: Long)

/**
 * Завантаження APK з GitHub-релізу БЕЗ встановлення.
 * Файл потрапляє в «Завантаження», а встановлює його сам користувач через систему.
 * Тому дозвіл REQUEST_INSTALL_PACKAGES не потрібен.
 */
class UpdateInstaller(private val context: Context) {

    /** Знаходить APK у найновішому релізі. */
    suspend fun resolveLatestApk(): ApkInfo {
        val url = "https://api.github.com/repos/${Constants.OWNER}/${Constants.REPO}/releases/latest"
        val text = Http.execute(
            Request.Builder().url(url).header("Accept", "application/vnd.github+json").build(), url
        ) { r -> ApiException(UiText.res(R.string.update_github_unavailable, r.code.toString()), url) }

        val obj = runCatching { Http.json.parseToJsonElement(text) as? JsonObject }.getOrNull()
            ?: throw ApiException(UiText.res(R.string.update_github_invalid_response), url)
        val tag = obj["tag_name"].primitiveContent()
            ?: throw ApiException(UiText.res(R.string.update_github_no_releases), url)

        val asset = (obj["assets"] as? JsonArray).orEmpty()
            .mapNotNull { it as? JsonObject }
            .firstOrNull { it["name"].primitiveContent()?.endsWith(".apk", ignoreCase = true) == true }
            ?: throw ApiException(UiText.res(R.string.update_no_apk), url)

        val download = asset["browser_download_url"].primitiveContent()
            ?: throw ApiException(UiText.res(R.string.update_no_apk), url)
        val size = asset["size"].primitiveContent()?.toLongOrNull() ?: 0L
        return ApkInfo(tag, download, size)
    }

    /**
     * Запускає завантаження APK. Встановлення НЕ запускається.
     * Android 10+: системний DownloadManager кладе файл у «Завантаження» і показує сповіщення.
     * Android 8–9 (або збій DownloadManager): відкриваємо посилання в браузері, він завантажить файл сам.
     */
    fun download(ctx: Context, apk: ApkInfo) {
        if (!enqueueSystemDownload(apk)) {
            val i = Intent(Intent.ACTION_VIEW, Uri.parse(apk.url))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(i)
        }
    }

    private fun enqueueSystemDownload(apk: ApkInfo): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        return runCatching {
            val safeVersion = apk.version.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val fileName = "vydko-$safeVersion.apk"
            val request = DownloadManager.Request(Uri.parse(apk.url))
                .setTitle(fileName)
                .setMimeType("application/vnd.android.package-archive")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            dm.enqueue(request)
        }.isSuccess
    }

    /** Відкриває системний екран «Завантаження», звідки користувач запускає встановлення. */
    fun openDownloads(ctx: Context) {
        val i = Intent(DownloadManager.ACTION_VIEW_DOWNLOADS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { ctx.startActivity(i) }
    }
}
