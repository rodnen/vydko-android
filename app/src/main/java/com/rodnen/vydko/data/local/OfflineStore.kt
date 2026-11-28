package com.rodnen.vydko.data.local

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put
import java.io.File

class StoredRaw(val savedAt: Long, val data: JsonObject)

/** Остання успішна відповідь API на диску - для перегляду без інтернету. */
class OfflineStore(context: Context) {
    private val dir = File(context.filesDir, "offline")
    private val json = Json { ignoreUnknownKeys = true }

    private fun file(key: String) =
        File(dir, key.replace(Regex("[^A-Za-z0-9._-]"), "_") + ".json")

    suspend fun save(key: String, data: JsonObject) = withContext(Dispatchers.IO) {
        runCatching {
            dir.mkdirs()
            val text = buildJsonObject {
                put("savedAt", System.currentTimeMillis())
                put("data", data)
            }.toString()
            val target = file(key)
            val tmp = File(dir, target.name + ".tmp")
            tmp.writeText(text)
            tmp.renameTo(target)   // запис через тимчасовий файл, щоб не залишити обірваний JSON
        }
        Unit
    }

    suspend fun load(key: String): StoredRaw? = withContext(Dispatchers.IO) {
        runCatching {
            val f = file(key)
            if (!f.exists()) return@runCatching null
            val obj = json.parseToJsonElement(f.readText()) as JsonObject
            StoredRaw(obj.getValue("savedAt").jsonPrimitive.long, obj.getValue("data") as JsonObject)
        }.getOrNull()
    }

    fun clear() { dir.deleteRecursively() }

    fun sizeBytes(): Long =
        dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
}