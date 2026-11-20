package com.rodnen.vydko.ui.preview

import com.rodnen.vydko.config.Constants
import com.rodnen.vydko.config.Provider
import com.rodnen.vydko.core.Formatters
import com.rodnen.vydko.domain.AddressItem
import com.rodnen.vydko.domain.HouseInfo
import com.rodnen.vydko.domain.ScheduleData
import com.rodnen.vydko.domain.Selection
import com.rodnen.vydko.domain.SlotRow
import com.rodnen.vydko.domain.StatusType
import java.util.Locale

/** Тестові дані лише для @Preview. У робочому коді не використовуються. */
internal object PreviewData {
    val fmt = Formatters(Locale("uk"))

    /** Умовне «зараз»: 14 листопада 2026, 12:00 за місцевим часом. */
    val nowMillis: Long = java.time.LocalDateTime.of(2026, 11, 14, 12, 0)
        .atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()

    val yasnoSelection = Selection(
        provider = Provider.YASNO,
        dso = Constants.DSO_OPTIONS.getValue(Provider.YASNO)[1], // ДніпроОЕ
        group = "3.1"
    )

    val dtekSelection = Selection(
        provider = Provider.DTEK,
        dso = Constants.DSO_OPTIONS.getValue(Provider.DTEK)[1],
        group = "3.1"
    )

    val notChosenSelection = Selection(
        provider = Provider.YASNO,
        dso = Constants.DSO_OPTIONS.getValue(Provider.YASNO)[0],
        group = Constants.DEFAULT_QUEUE
    )

    val queueOptions = listOf(Constants.DEFAULT_QUEUE) + (1..6).flatMap { g -> (1..2).map { "$g.$it" } }

    /** Слоти: 00:00–04:00 світло, 04:00–08:00 відключення, 08:00–… (index/start/end у хвилинах). */
    val schedule = ScheduleData(
        rows = listOf(
            SlotRow(index = 0, turn = "1", start = 0, end = 240, isOutage = false),
            SlotRow(index = 1, turn = "2", start = 240, end = 480, isOutage = true),
            SlotRow(index = 2, turn = "3", start = 480, end = 720, isOutage = false),
            SlotRow(index = 3, turn = "4", start = 720, end = 960, isOutage = true), // «зараз» о 12:00
            SlotRow(index = 4, turn = "5", start = 960, end = 1200, isOutage = false),
            SlotRow(index = 5, turn = "6", start = 1200, end = 1440, isOutage = true)
        ),
        status = StatusType.WARNING,
        // Formatters.updatedOn порівнює з реальним «зараз», тому тут теж реальний час.
        updatedOn = System.currentTimeMillis() - 20 * 60 * 1000L,
        outageDates = emptyList(),
        isToday = true
    )

    val houseWithOutage = HouseInfo(
        group = "3.1",
        subType = "Аварійне відключення",
        startDate = "12:00 14.11.2026",
        endDate = "16:00 14.11.2026",
        updateTimestamp = nowMillis - 5 * 60 * 1000L
    )

    val houseNoOutage = HouseInfo(
        group = "3.1", subType = null, startDate = null, endDate = null,
        updateTimestamp = nowMillis - 5 * 60 * 1000L
    )

    val suggestions = listOf(
        AddressItem(id = "1", label = "Верхньодніпровськ"),
        AddressItem(id = "2", label = "Верхівцеве"),
        AddressItem(id = "3", label = "Верхня Хортиця")
    )
}
