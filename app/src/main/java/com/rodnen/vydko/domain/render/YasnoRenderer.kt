package com.rodnen.vydko.domain.render

import com.rodnen.vydko.config.DayType
import com.rodnen.vydko.core.TimeUtils
import com.rodnen.vydko.domain.ScheduleData
import com.rodnen.vydko.domain.SlotRow
import com.rodnen.vydko.domain.StatusType
import com.rodnen.vydko.data.remote.primitiveContent
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull

object YasnoRenderer {
    private fun JsonPrimitive?.minutes(): Int? = this?.doubleOrNull?.toInt()

    fun render(
        data: JsonObject,
        group: String,
        currentDayNumber: Int,
        dayType: DayType,
        now: Long = System.currentTimeMillis()
    ): ScheduleData {
        val groups = if (group == "all") data.keys.sortedWith(groupComparator) else listOf(group)
        val rows = mutableListOf<SlotRow>()
        val outageDates = mutableListOf<Long>()

        var hasAnySlots = false
        var isEmergency = false
        var isNoOutages = false
        var isOutdated = false
        var effective = dayType

        val first = (data[groups.firstOrNull()] as? JsonObject)
        val updatedOn = TimeUtils.parseIso(first?.get("updatedOn").primitiveContent())

        if (effective == DayType.TODAY) {
            val todayIso = ((first?.get("today") as? JsonObject)?.get("date")).primitiveContent()
            val ms = TimeUtils.parseIso(todayIso)
            if (ms != null && TimeUtils.dayOfMonth(ms) != currentDayNumber) effective = DayType.TOMORROW
        }

        for (g in groups) {
            val schedules = data[g] as? JsonObject
            val day = schedules?.get(effective.id) as? JsonObject
            val slots = day?.get("slots") as? JsonArray ?: JsonArray(emptyList())
            val dateMs = TimeUtils.parseIso(day?.get("date").primitiveContent())
            val scheduleDay = dateMs?.let { TimeUtils.dayOfMonth(it) }

            if (effective == DayType.TOMORROW && scheduleDay == currentDayNumber && effective == dayType) continue

            val status = day?.get("status").primitiveContent()
            val groupOutdated = status == "WaitingForSchedule"
            isEmergency = isEmergency || status == "EmergencyShutdowns"
            isNoOutages = isNoOutages || status == "NoOutages"
            isOutdated = isOutdated || groupOutdated

            if (slots.isNotEmpty()) hasAnySlots = true

            if (!groupOutdated) {
                slots.forEachIndexed { index, el ->
                    val o = el as? JsonObject ?: return@forEachIndexed
                    val s = (o["start"] as? JsonPrimitive).minutes() ?: return@forEachIndexed
                    val e = (o["end"] as? JsonPrimitive).minutes() ?: return@forEachIndexed
                    rows += SlotRow(index, if (group == "all") g else null, s, e, o["type"].primitiveContent() == "Definite")
                }
            }

            val intervals = mutableListOf<Interval>()
            for (type in listOf("today", "tomorrow")) {
                val sch = schedules?.get(type) as? JsonObject ?: continue
                val ms = TimeUtils.parseIso(sch["date"].primitiveContent()) ?: continue
                val dayStart = TimeUtils.startOfDay(ms)
                for (el in (sch["slots"] as? JsonArray).orEmpty()) {
                    val o = el as? JsonObject ?: continue
                    if (o["type"].primitiveContent() != "Definite") continue
                    val s = (o["start"] as? JsonPrimitive).minutes() ?: continue
                    val e = (o["end"] as? JsonPrimitive).minutes() ?: continue
                    intervals += Interval(dayStart + s * 60_000L, dayStart + e * 60_000L)
                }
            }
            outageDates += collectFutureStarts(intervals, now)
        }

        val status = when {
            isEmergency -> StatusType.DANGER
            isNoOutages -> StatusType.OK
            !hasAnySlots -> StatusType.INFO
            isOutdated -> StatusType.WARNING
            else -> null
        }
        return ScheduleData(rows, status, updatedOn, outageDates.sorted(), effective == DayType.TODAY)
    }
}
