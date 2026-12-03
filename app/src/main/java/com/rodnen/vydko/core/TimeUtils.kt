package com.rodnen.vydko.core

import com.rodnen.vydko.config.BuildType
import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Утиліти часу. Усі «локальні» обчислення — у часовому поясі пристрою, як і в розширенні. */
object TimeUtils {
    private val zone: ZoneId get() = ZoneId.systemDefault()

    /** Хвилини доби (0..1440) -> "HH:MM". 1440 -> "00:00". */
    fun minutesToTime(min: Int): String {
        val h = (min % 1440) / 60
        val m = min % 60
        return "%02d:%02d".format(h, m)
    }

    /** unix-секунди початку доби + хвилини -> мілісекунди. */
    fun minutesToMillis(baseTimestampSec: Long, minutes: Int): Long =
        (baseTimestampSec + minutes * 60L) * 1000L

    /** ISO-8601 (з офсетом або без) -> мілісекунди. */
    fun parseIso(value: String?): Long? {
        if (value.isNullOrBlank()) return null
        val v = value.trim()
        return runCatching { OffsetDateTime.parse(v).toInstant().toEpochMilli() }.getOrNull()
            ?: runCatching { Instant.parse(v).toEpochMilli() }.getOrNull()
            ?: runCatching {
                LocalDateTime.parse(v).atZone(zone).toInstant().toEpochMilli()
            }.getOrNull()
    }

    private val DTEK_DATE_TIME = DateTimeFormatter.ofPattern("dd.MM.uuuu HH:mm")
    private val DTEK_TIME_DATE = DateTimeFormatter.ofPattern("HH:mm dd.MM.uuuu")

    /** Час оновлення DTEK ("24.07.2026 08:30" — локальний час) або ISO -> мілісекунди. */
    fun toMillis(value: String?): Long? {
        if (value.isNullOrBlank()) return null
        val v = value.trim()
        if (Regex("^\\d{4}-\\d{2}-\\d{2}T").containsMatchIn(v)) return parseIso(v)
        return runCatching {
            LocalDateTime.parse(v, DTEK_DATE_TIME).atZone(zone).toInstant().toEpochMilli()
        }
            .getOrNull()
    }

    /** "HH:MM DD.MM.YYYY" -> мілісекунди. */
    fun parseTimeDate(value: String?): Long? {
        if (value.isNullOrBlank()) return null
        return runCatching {
            LocalDateTime.parse(value.trim(), DTEK_TIME_DATE).atZone(zone).toInstant()
                .toEpochMilli()
        }
            .getOrNull()
    }

    /** Формат, який DTEK очікує в полі updateFact: "14.11.2026 21:05". */
    fun dtekNow(): String = DTEK_DATE_TIME.format(LocalDateTime.now())

    fun dayOfMonth(millis: Long): Int = Instant.ofEpochMilli(millis).atZone(zone).dayOfMonth

    fun startOfDay(millis: Long): Long =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate().atStartOfDay(zone).toInstant()
            .toEpochMilli()

    fun minuteOfDay(millis: Long = System.currentTimeMillis()): Int {
        val t = Instant.ofEpochMilli(millis).atZone(zone)
        return t.hour * 60 + t.minute
    }

    /** Порівняння версій: -1 (a < b), 0, 1 або null, якщо порівняти неможливо. */
    fun semverCompare(a: String?, b: String?, buildType: BuildType): Int? {
        if (buildType != BuildType.PRODUCTION) return buildType.code
        if (a.isNullOrBlank() || b.isNullOrBlank()) return null
        if (a == b) return 0
        fun parts(version: String) =
            version
                .substringBefore("-")
                .replace(Regex("^[^0-9]*"), "")
                .split(".")
                .map { it.toIntOrNull() ?: 0 }

        val pa = parts(a)
        val pb = parts(b)
        for (i in 0 until 3) {
            val x = pa.getOrElse(i) { 0 }
            val y = pb.getOrElse(i) { 0 }
            if (x > y) return 1
            if (x < y) return -1
        }
        return 0
    }
}
