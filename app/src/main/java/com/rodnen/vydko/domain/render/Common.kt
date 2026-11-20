package com.rodnen.vydko.domain.render

data class Slot(val start: Int, val end: Int, val outage: Boolean)

/** Порівняння груп чисельно: "2.1" < "10.1". */
val groupComparator = Comparator<String> { a, b ->
    val left = Regex("\\d+").findAll(a).map { it.value.toInt() }.toList()
    val right = Regex("\\d+").findAll(b).map { it.value.toInt() }.toList()
    val n = minOf(left.size, right.size)
    for (i in 0 until n) if (left[i] != right[i]) return@Comparator left[i] - right[i]
    if (left.size != right.size) left.size - right.size else a.compareTo(b)
}

data class Interval(var start: Long, var end: Long)

/** Об'єднує інтервали (19:00–00:00 + 00:00–02:00 → 19:00–02:00). */
fun mergeOutageIntervals(intervals: List<Interval>): List<Interval> {
    val sorted = intervals.filter { it.end > it.start }.sortedBy { it.start }
    val result = mutableListOf<Interval>()
    for (next in sorted) {
        val cur = result.lastOrNull()
        if (cur != null && next.start <= cur.end) cur.end = maxOf(cur.end, next.end)
        else result.add(Interval(next.start, next.end))
    }
    return result
}

fun collectFutureStarts(intervals: List<Interval>, now: Long): List<Long> =
    mergeOutageIntervals(intervals).map { it.start }.filter { it > now }
