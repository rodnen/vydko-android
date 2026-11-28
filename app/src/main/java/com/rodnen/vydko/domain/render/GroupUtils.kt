package com.rodnen.vydko.domain.render

import kotlinx.serialization.json.JsonObject

private val GROUP_VALUE = Regex("""^\d+(?:\.\d+)?$""")

/** Номери груп із відповіді Yasno (planned-outages): ключі виду "1.1", "2.1", ... */
fun extractYasnoGroups(data: JsonObject): List<String> =
    data.keys.filter { GROUP_VALUE.matches(it) }.sortedWith(groupComparator)

/**
 * Номери груп DTEK. У даних дня групи мають вигляд "GPV1.1", "GPV2.1", ...
 * Беремо об'єднання по всіх днях, щоб не загубити групу, якої немає лише в поточному дні.
 */
fun extractDtekGroups(fact: JsonObject): List<String> {
    val days = fact["data"] as? JsonObject ?: fact
    val keys = linkedSetOf<String>()
    for (day in days.values) {
        val dayData = day as? JsonObject ?: continue
        for (key in dayData.keys) if (key.startsWith("GPV")) keys += key.removePrefix("GPV")
    }
    return keys.filter { GROUP_VALUE.matches(it) }.sortedWith(groupComparator)
}