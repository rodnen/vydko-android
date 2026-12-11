package com.rodnen.vydko.config

import androidx.annotation.StringRes
import com.rodnen.vydko.R

/** Постачальник графіків (Yasno / DTEK). */
enum class Provider(val id: String, val label: String) {
    YASNO("yasno", "Yasno"),
    DTEK("dtek", "DTEK");

    fun next(): Provider = entries[(ordinal + 1) % entries.size]

    companion object {
        fun fromId(id: String?): Provider = entries.firstOrNull { it.id == id } ?: YASNO
    }
}

enum class DayType(val id: String) {
    TODAY("today"),
    TOMORROW("tomorrow")
}

enum class SelectorSheet { NONE, QUEUE, DSO, PROVIDER, THEME, LANGUAGE }

enum class SelectorType { QUEUE, DSO }

enum class BuildType(val code: Int) {
    PRODUCTION(0),
    DEBUG(2),
    ALPHA(3),
    BETA(4),
    PRE(5);

    companion object {
        fun fromVersion(version: String): BuildType = when {
            version.endsWith("-debug") -> DEBUG
            version.endsWith("-alpha") -> ALPHA
            version.endsWith("-beta") -> BETA
            version.endsWith("-pre") -> PRE
            else -> PRODUCTION
        }
    }
}

enum class VersionMessageType {
    LOADING,
    UPDATE_AVAILABLE,
    CURRENT,
    NEWER,
    DEBUG,
    ALPHA,
    BETA,
    PRE_RELEASE,
    UNKNOWN,
    RATE_LIMITED,
    ERROR
}

/** Варіант вибору ОСР (оператора системи розподілу). */
data class DsoOption(val region: String, val value: String, @StringRes val labelRes: Int)

object Constants {
    // GitHub (перевірка оновлень). Заміни на репозиторій Android-версії, коли він з'явиться.
    const val OWNER = "rodnen"
    const val REPO = "vydko-android"

    // Значення за замовчуванням
    const val NONE = "none"
    const val DEFAULT_QUEUE = "all"
    const val DEFAULT_DSO_ID = NONE
    const val KYIV_CITY = "м. Київ"

    // ОСР
    const val DSO_DNEM = "301"
    const val DSO_CEK = "303"
    const val DSO_KEM = "902"

    // Тайм-аути й інтервали
    const val FETCH_TIMEOUT_MS = 10_000L
    const val REFRESH_MIN_DURATION_MS = 1_500L
    const val CHECK_INTERVAL_MS = 6 * 60 * 60 * 1000L
    const val RATE_LIMIT_COOLDOWN_MS = 15 * 60 * 1000L

    // Кеш
    const val CACHE_TTL_TABLE_MS = 20 * 60 * 1000L
    const val CACHE_TTL_HOUSES_MS = 24 * 60 * 60 * 1000L
    const val CACHE_TTL_HOUSE_DATA_MS = 30 * 60 * 1000L

    // Сповіщення за замовчуванням
    const val DEFAULT_NOTIFY_DELAY_MIN = 30
    const val DEFAULT_NOTIFY_FREQUENCY_MIN = 15
    const val NOTIFY_MIN = 1
    const val NOTIFY_MAX = 180

    val DSO_OPTIONS: Map<Provider, List<DsoOption>> = mapOf(
        Provider.YASNO to listOf(
            DsoOption(NONE, NONE, R.string.dso_not_selected),
            DsoOption("3", DSO_DNEM, R.string.dso_dnem),
            DsoOption("3", DSO_CEK, R.string.dso_cek),
            DsoOption("25", DSO_KEM, R.string.dso_kem)
        ),
        Provider.DTEK to listOf(
            DsoOption(NONE, NONE, R.string.dso_not_selected),
            DsoOption("3", DSO_DNEM, R.string.dso_dnem),
            DsoOption("25", DSO_KEM, R.string.dso_kem)
        )
    )

    /** dsoId -> тип DTEK API. «cek» не має реального ендпоінта. */
    private val DSO_TO_DTEK_TYPE = mapOf(
        NONE to NONE,
        DSO_DNEM to "dnem",
        DSO_CEK to "cek",
        DSO_KEM to "kem"
    )
    val DTEK_API_TYPES = setOf("dnem", "kem")

    fun dtekTypeOf(dsoId: String): String = DSO_TO_DTEK_TYPE[dsoId] ?: NONE
    fun isDtekApiType(type: String?): Boolean = type in DTEK_API_TYPES
    fun isInvalid(vararg values: String?): Boolean = values.any { it.isNullOrEmpty() || it == NONE }

    // DTEK
    const val DTEK_DNEM_ORIGIN = "https://www.dtek-dnem.com.ua/ua"
    const val DTEK_KEM_ORIGIN = "https://www.dtek-kem.com.ua/ua"

    // Підтримка
    const val DONATE_URL = "https://donatello.to/$OWNER"
    const val GITHUB_URL = "https://github.com/$OWNER/$REPO"

    data class Crypto(
        val address: String,
        @androidx.annotation.DrawableRes val qr: Int,
        @androidx.annotation.DrawableRes val icon: Int,
        @StringRes val title: Int,
        @StringRes val titleShort: Int
    )

    val CRYPTO: Map<String, Crypto> = mapOf(
        "btc" to Crypto(
            "159QjydMa73R9qqceoN8hmHWjYNAKjeZ6y",
            R.drawable.ic_btc_qrcode,
            R.drawable.ic_btc,
            R.string.dialog_crypto_title_btc,
            R.string.dialog_crypto_title_short_btc
        ),
        "eth" to Crypto(
            "0xdc6d0754de7d3a02a14ab3ca7f7b5a85db45dbec",
            R.drawable.ic_eth_qrcode,
            R.drawable.ic_eth,
            R.string.dialog_crypto_title_eth,
            R.string.dialog_crypto_title_short_eth
        ),
        "usdt" to Crypto(
            "TK59BTuZUJQiNJ4iQDPFSEx4na3vYqnxE2",
            R.drawable.ic_usdt_qrcode,
            R.drawable.ic_usdt,
            R.string.dialog_crypto_title_usdt,
            R.string.dialog_crypto_title_short_usdt
        )
    )

    // Звіт про помилку (Google Forms, як у розширенні)
    const val BUG_ENDPOINT =
        "https://docs.google.com/forms/d/e/1FAIpQLScSGSLvZoB6t3RG17AS2ueH0vgCaVl5T813QQElPqkIEMXJKQ/formResponse"
    val BUG_FIELDS: Map<String, String> = mapOf(
        "error" to "entry.581983976",
        "stack" to "entry.1526738214",
        "mode" to "entry.1382745580",
        "userAgent" to "entry.1303966238",
        "platform" to "entry.1541979604",
        "language" to "entry.804086390",
        "screen" to "entry.698707174",
        "version" to "entry.1787521461"
    )

    // Сповіщення
    const val CHANNEL_OUTAGES = "outage_alerts"
    const val CHANNEL_UPDATES = "app_updates"
}
