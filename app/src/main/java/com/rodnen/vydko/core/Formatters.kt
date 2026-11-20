package com.rodnen.vydko.core

import android.icu.text.MeasureFormat
import android.icu.util.Measure
import android.icu.util.MeasureUnit
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.ln
import kotlin.math.pow

/** Форматування дат/часу/розмірів за локаллю застосунку (аналог I18n.format* у розширенні). */
class Formatters(private val locale: Locale) {
    private val zone: ZoneId get() = ZoneId.systemDefault()

    private val isUk get() = locale.language == "uk"
    private val yearSuffix get() = if (isUk) " р." else ""

    private fun month(date: java.time.ZonedDateTime) =
        date.month.getDisplayName(TextStyle.SHORT, locale)

    /** "14 лист." */
    fun formatDate(millis: Long): String {
        val d = Instant.ofEpochMilli(millis).atZone(zone)
        return "${d.dayOfMonth} ${month(d)}"
    }

    /** "14 лист. 2026 р." */
    fun formatDateOnly(millis: Long): String {
        val d = Instant.ofEpochMilli(millis).atZone(zone)
        return "${d.dayOfMonth} ${month(d)} ${d.year}$yearSuffix"
    }

    private val timeFormatter by lazy { DateTimeFormatter.ofPattern("HH:mm", locale) }

    fun formatTime(millis: Long): String =
        timeFormatter.format(Instant.ofEpochMilli(millis).atZone(zone))

    /** "12:41 4 бер. 2026 р." */
    fun formatFullDate(millis: Long?): String {
        if (millis == null) return "—"
        val d = Instant.ofEpochMilli(millis).atZone(zone)
        return "${timeFormatter.format(d)} ${d.dayOfMonth} ${month(d)} ${d.year}$yearSuffix"
    }

    /** Приймає "HH:mm dd.MM.yyyy" (формат DTEK для початку/кінця відключення) або ISO. */
    fun formatFullDateTime(raw: String?): String {
        if (raw.isNullOrBlank()) return "—"
        val millis = TimeUtils.parseTimeDate(raw) ?: TimeUtils.toMillis(raw) ?: TimeUtils.parseIso(raw)
        return if (millis == null) "—" else formatFullDate(millis)
    }

    fun formatBytes(bytes: Long, decimals: Int = 2): String {
        if (bytes < 0) return ""
        val units = if (isUk) listOf("Б", "Кб", "Мб", "Гб", "Тб") else listOf("B", "Kb", "Mb", "Gb", "Tb")
        val index = if (bytes == 0L) 0 else minOf((ln(bytes.toDouble()) / ln(1024.0)).toInt(), units.lastIndex)
        val value = bytes / 1024.0.pow(index)
        val digits = if (index == 0) 0 else decimals
        return "%.${digits}f %s".format(locale, value, units[index])
    }

    enum class UpdatedKind { TODAY, YESTERDAY, OTHER }

    data class UpdatedOn(val kind: UpdatedKind, val time: String)

    /** Підпис «Оновлено …» для часу останнього оновлення даних. */
    fun updatedOn(millis: Long?): UpdatedOn? {
        if (millis == null) return null
        val date = Instant.ofEpochMilli(millis).atZone(zone)
        val now = Instant.now().atZone(zone)
        val time = timeFormatter.format(date)
        val today = now.toLocalDate()
        val day = date.toLocalDate()
        return when (day) {
            today -> UpdatedOn(UpdatedKind.TODAY, time)
            today.minusDays(1) -> UpdatedOn(UpdatedKind.YESTERDAY, time)
            else -> UpdatedOn(UpdatedKind.OTHER, "${date.dayOfMonth} ${month(date)} $time")
        }
    }

    /**
     * Зворотний відлік: один компонент — повна форма ("2 години"), кілька — коротка ("1 дн. 2 год 30 хв").
     * Повертає null, якщо менше хвилини (викликач підставляє локалізований рядок).
     */
    fun countdown(diffMs: Long): String? {
        val totalMinutes = maxOf(0L, diffMs / 60_000L)
        if (totalMinutes == 0L) return null
        val days = totalMinutes / 1440
        val hours = (totalMinutes % 1440) / 60
        val minutes = totalMinutes % 60

        val measures = buildList {
            if (days > 0) add(Measure(days, MeasureUnit.DAY))
            if (hours > 0) add(Measure(hours, MeasureUnit.HOUR))
            if (minutes > 0) add(Measure(minutes, MeasureUnit.MINUTE))
        }
        val width = if (measures.size == 1) MeasureFormat.FormatWidth.WIDE else MeasureFormat.FormatWidth.SHORT
        return MeasureFormat.getInstance(locale, width).formatMeasures(*measures.toTypedArray())
    }
}
