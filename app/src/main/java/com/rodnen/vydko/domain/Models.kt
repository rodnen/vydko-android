package com.rodnen.vydko.domain

import com.rodnen.vydko.config.Constants
import kotlinx.serialization.Serializable

/** Місто/вулиця/будинок. Для Yasno є id, для DTEK — лише назва. */
@Serializable
data class AddressItem(val id: String? = null, val label: String)

enum class StatusType { OK, WARNING, DANGER, INFO, CHOOSE }

/** Один рядок графіка. «Зараз» обчислюється в UI за start/end. */
data class SlotRow(
    val index: Int,
    val turn: String?,
    val start: Int,
    val end: Int,
    val isOutage: Boolean
)

data class ScheduleData(
    val rows: List<SlotRow>,
    val status: StatusType?,
    val updatedOn: Long?,
    val outageDates: List<Long>,
    /** true, якщо рядки належать сьогоднішньому дню (тоді підсвічуємо поточний слот). */
    val isToday: Boolean,
    /** Актуальний список груп ОСР, що прийшов разом із розкладом. */
    val groups: List<String> = emptyList(),
    /** Ключ ОСР для кешу груп: dnem / kem / cek. */
    val dsoKey: String = Constants.NONE,
    /** Не null, якщо дані взято зі збереженої копії (немає зв'язку): час її збереження. */
    val staleSince: Long? = null
) {
    companion object {
        val CHOOSE = ScheduleData(emptyList(), StatusType.CHOOSE, null, emptyList(), false)
    }
}

/** Стан електропостачання за адресою (DTEK) або група (Yasno). */
data class HouseInfo(
    val group: String?,
    val subType: String?,
    val startDate: String?,
    val endDate: String?,
    val updateTimestamp: Long?
) {
    val hasOutage get() = !subType.isNullOrBlank()
}
