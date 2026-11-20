package com.rodnen.vydko.domain.render

import com.rodnen.vydko.R
import com.rodnen.vydko.config.DayType
import com.rodnen.vydko.core.ApiException
import com.rodnen.vydko.core.TimeUtils
import com.rodnen.vydko.core.UiText
import com.rodnen.vydko.data.remote.primitiveContent
import com.rodnen.vydko.domain.ScheduleData
import com.rodnen.vydko.domain.SlotRow
import com.rodnen.vydko.domain.StatusType
import kotlinx.serialization.json.JsonObject
import kotlin.math.abs

object DtekRenderer {
    private const val DAY_SECONDS = 86_400L
    private const val DST_TOLERANCE = 3_600L

    /** yes / no / first (перша половина без світла) / second. */
    private fun halves(value: String?): Pair<Boolean, Boolean> = when (value) {
        "no" -> true to true
        "first" -> true to false
        "second" -> false to true
        else -> false to false
    }

    fun halfHourSlots(hours: JsonObject?): List<Slot> {
        if (hours == null) return emptyList()
        return hours.entries
            .mapNotNull { (k, v) -> k.toDoubleOrNull()?.let { it to v.primitiveContent() } }
            .sortedBy { it.first }
            .flatMap { (hour, value) ->
                val base = ((hour.toInt()) - 1) * 60
                val (a, b) = halves(value)
                listOf(Slot(base, base + 30, a), Slot(base + 30, base + 60, b))
            }
    }

    fun mergeSlots(slots: List<Slot>): List<Slot> {
        if (slots.isEmpty()) return emptyList()
        val result = mutableListOf(slots.first())
        for (next in slots.drop(1)) {
            val cur = result.last()
            if (next.outage == cur.outage && next.start == cur.end) result[result.lastIndex] = cur.copy(end = next.end)
            else result += next
        }
        return result
    }

    private fun groupNames(dayData: JsonObject, group: String): List<String> =
        if (group == "all") dayData.keys.filter { it.startsWith("GPV") }.sortedWith(groupComparator)
        else listOf("GPV$group")

    fun render(fact: JsonObject, group: String, dayType: DayType, now: Long = System.currentTimeMillis()): ScheduleData {
        val updatedOn = TimeUtils.toMillis(fact["update"].primitiveContent())
        if (group.isEmpty()) return ScheduleData(emptyList(), null, updatedOn, emptyList(), dayType == DayType.TODAY)

        val today = fact["today"].primitiveContent()?.toDoubleOrNull()?.toLong()
            ?: throw ApiException(UiText.res(R.string.api_dtek_invalid_data))
        val dataObj = fact["data"] as? JsonObject
        fun lookup(key: Long): JsonObject? = (dataObj?.get(key.toString()) ?: fact[key.toString()]) as? JsonObject

        val exact = today + DAY_SECONDS
        val tomorrow = if (lookup(exact) != null) exact else
            dataObj?.keys?.mapNotNull { it.toLongOrNull() }?.firstOrNull { abs(it - exact) <= DST_TOLERANCE } ?: exact

        val outageDates = collectOutageDates(listOf(lookup(today) to today, lookup(tomorrow) to tomorrow), group, now).sorted()

        val isToday = dayType == DayType.TODAY
        val dayData = lookup(if (isToday) today else tomorrow)
            ?: return ScheduleData(emptyList(), StatusType.OK, updatedOn, outageDates, isToday)

        val groups = groupNames(dayData, group)
        val onlyGroup = if (groups.size == 1) mergeSlots(halfHourSlots(dayData[groups[0]] as? JsonObject)) else emptyList()
        val singleNoOutage = onlyGroup.size == 1 && !onlyGroup[0].outage

        val rows = mutableListOf<SlotRow>()
        if (!singleNoOutage) {
            for (g in groups) {
                val hours = dayData[g] as? JsonObject ?: continue
                mergeSlots(halfHourSlots(hours)).forEachIndexed { i, s ->
                    rows += SlotRow(i, if (group == "all") g.removePrefix("GPV") else null, s.start, s.end, s.outage)
                }
            }
        }
        val status = if (singleNoOutage) StatusType.OK else if (rows.isEmpty()) StatusType.INFO else null
        return ScheduleData(rows, status, updatedOn, outageDates, isToday)
    }

    private fun collectOutageDates(days: List<Pair<JsonObject?, Long>>, group: String, now: Long): List<Long> {
        val names = linkedSetOf<String>()
        for ((dayData, _) in days) {
            if (dayData == null) continue
            groupNames(dayData, group).forEach { if (dayData[it] != null) names += it }
        }
        val starts = mutableListOf<Long>()
        for (name in names) {
            val intervals = mutableListOf<Interval>()
            for ((dayData, base) in days) {
                val hours = dayData?.get(name) as? JsonObject ?: continue
                mergeSlots(halfHourSlots(hours)).filter { it.outage }.forEach {
                    intervals += Interval(TimeUtils.minutesToMillis(base, it.start), TimeUtils.minutesToMillis(base, it.end))
                }
            }
            starts += collectFutureStarts(intervals, now)
        }
        return starts
    }
}
