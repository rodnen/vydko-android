package com.rodnen.vydko.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.rodnen.vydko.config.Constants
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "vydko_settings")

data class NotificationSettings(
    val enabled: Boolean = false,
    val delay: Int = Constants.DEFAULT_NOTIFY_DELAY_MIN,
    val frequency: Int = Constants.DEFAULT_NOTIFY_FREQUENCY_MIN
)

@Serializable
data class NotificationState(
    val eventKey: String = "",
    val sentCount: Int = 0,
    val lastSentAt: Long = 0,
    val lastCheckedAt: Long = 0
)

data class UpdateMeta(
    val state: Int? = null,
    val lastCheck: Long = 0,
    val latestVer: String? = null,
    val pendingUrl: String? = null,
    val rateLimitUntil: Long = 0
)

class SettingsStore(private val context: Context) {
    private val ds get() = context.dataStore
    private val json = Json { ignoreUnknownKeys = true }

    private object K {
        val PROVIDER = stringPreferencesKey("provider")
        val EXTENDED = booleanPreferencesKey("extended")
        val APP_CACHE = stringPreferencesKey("appCache")
        val NOTIF_ENABLED = booleanPreferencesKey("notificationEnabled")
        val NOTIF_DELAY = intPreferencesKey("notificationDelay")
        val NOTIF_FREQ = intPreferencesKey("notificationFrequency")
        val NOTIF_DATES = stringPreferencesKey("notificationDates")
        val NOTIF_STATE = stringPreferencesKey("notificationState")
        val UPD_STATE = intPreferencesKey("lastUpdateState")
        val UPD_CHECK = longPreferencesKey("lastUpdateCheck")
        val UPD_VER = stringPreferencesKey("latestVersion")
        val UPD_URL = stringPreferencesKey("pendingUpdateUrl")
        val UPD_LIMIT = longPreferencesKey("rateLimitUntil")
    }

    // --- Провайдер / UI ---
    suspend fun provider(): String? = ds.data.first()[K.PROVIDER]
    suspend fun setProvider(id: String) { ds.edit { it[K.PROVIDER] = id } }

    suspend fun extended(): Boolean = ds.data.first()[K.EXTENDED] ?: false
    suspend fun setExtended(value: Boolean) { ds.edit { it[K.EXTENDED] = value } }

    suspend fun appCache(): String? = ds.data.first()[K.APP_CACHE]
    suspend fun setAppCache(raw: String) { ds.edit { it[K.APP_CACHE] = raw } }

    // --- Сповіщення ---
    private fun Preferences.toNotification() = NotificationSettings(
        enabled = this[K.NOTIF_ENABLED] ?: false,
        delay = this[K.NOTIF_DELAY] ?: Constants.DEFAULT_NOTIFY_DELAY_MIN,
        frequency = this[K.NOTIF_FREQ] ?: Constants.DEFAULT_NOTIFY_FREQUENCY_MIN
    )

    val notificationSettingsFlow: Flow<NotificationSettings> =
        ds.data.map { it.toNotification() }.distinctUntilChanged()

    suspend fun notificationSettings(): NotificationSettings = ds.data.first().toNotification()

    /** Зберігає налаштування й скидає стан розсилки (як у розширенні). */
    suspend fun saveNotificationSettings(s: NotificationSettings) {
        ds.edit {
            it[K.NOTIF_ENABLED] = s.enabled
            it[K.NOTIF_DELAY] = s.delay
            it[K.NOTIF_FREQ] = s.frequency
            it.remove(K.NOTIF_STATE)
        }
    }

    val notificationDatesFlow: Flow<List<Long>> =
        ds.data.map { parseDates(it[K.NOTIF_DATES]) }.distinctUntilChanged()

    private fun parseDates(raw: String?): List<Long> =
        raw.orEmpty().split(',').mapNotNull { it.trim().toLongOrNull() }

    suspend fun notificationDates(): List<Long> = parseDates(ds.data.first()[K.NOTIF_DATES])
    suspend fun setNotificationDates(dates: List<Long>) {
        ds.edit { it[K.NOTIF_DATES] = dates.joinToString(",") }
    }

    suspend fun notificationState(): NotificationState? =
        ds.data.first()[K.NOTIF_STATE]?.let { runCatching { json.decodeFromString<NotificationState>(it) }.getOrNull() }

    suspend fun setNotificationState(state: NotificationState) {
        ds.edit { it[K.NOTIF_STATE] = json.encodeToString(state) }
    }

    // --- Оновлення ---
    suspend fun updateMeta(): UpdateMeta {
        val p = ds.data.first()
        return UpdateMeta(p[K.UPD_STATE], p[K.UPD_CHECK] ?: 0, p[K.UPD_VER], p[K.UPD_URL], p[K.UPD_LIMIT] ?: 0)
    }

    suspend fun saveUpdateMeta(block: (UpdateMeta) -> UpdateMeta) {
        val next = block(updateMeta())
        ds.edit {
            if (next.state != null) it[K.UPD_STATE] = next.state else it.remove(K.UPD_STATE)
            it[K.UPD_CHECK] = next.lastCheck
            if (next.latestVer != null) it[K.UPD_VER] = next.latestVer else it.remove(K.UPD_VER)
            if (next.pendingUrl != null) it[K.UPD_URL] = next.pendingUrl else it.remove(K.UPD_URL)
            it[K.UPD_LIMIT] = next.rateLimitUntil
        }
    }

    /** Розмір файлів сховища (аналог getBytesInUse). */
    fun sizeBytes(): Long {
        val dir = File(context.filesDir, "datastore")
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }
}
