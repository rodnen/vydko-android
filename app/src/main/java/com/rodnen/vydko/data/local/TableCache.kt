package com.rodnen.vydko.data.local

import com.rodnen.vydko.config.Constants
import com.rodnen.vydko.domain.ScheduleData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import java.util.concurrent.ConcurrentHashMap

/** Кеш готових графіків (TTL 20 хв) + об'єднання паралельних однакових запитів. */
class TableCache {
    private class Entry(val ts: Long, val value: ScheduleData)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val entries = ConcurrentHashMap<String, Entry>()
    private val pending = ConcurrentHashMap<String, Deferred<*>>()

    private class RawEntry(val ts: Long, val value: Any)
    private val raws = ConcurrentHashMap<String, RawEntry>()

    fun get(key: String): ScheduleData? {
        val e = entries[key] ?: return null
        if (System.currentTimeMillis() - e.ts >= Constants.CACHE_TTL_TABLE_MS) {
            entries.remove(key)
            return null
        }
        return e.value
    }

    fun set(key: String, value: ScheduleData) {
        entries[key] = Entry(System.currentTimeMillis(), value)
    }

    fun setRaw(key: String, value: Any) {
        raws[key] = RawEntry(System.currentTimeMillis(), value)
    }

    fun clear() {
        entries.clear()
        raws.clear()
    }

    @Suppress("UNCHECKED_CAST")
    suspend fun <T> dedupe(key: String, factory: suspend () -> T): T {
        val deferred = synchronized(pending) {
            (pending[key] as? Deferred<T>) ?: run {
                lateinit var d: Deferred<T>
                d = scope.async(start = CoroutineStart.LAZY) {
                    try { factory() } finally { pending.remove(key, d) }
                }
                pending[key] = d
                d.start()
                d
            }
        }
        return deferred.await()
    }

    @Suppress("UNCHECKED_CAST")
    fun <T : Any> getRaw(key: String): T? {
        val e = raws[key] ?: return null
        if (System.currentTimeMillis() - e.ts >= Constants.CACHE_TTL_TABLE_MS) {
            raws.remove(key, e)
            return null
        }
        return e.value as T
    }
}
