package dev.uem.em.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/**
 * The entries of a large data file, kept as their text and parsed again when one is asked for. A parsed file takes about
 * twelve times the room of its text (the abilities 12.6 MB, the past rosters 11 MB), and only a few entries are ever read
 * at a time.
 */
class JsonShelf(o: JsonObject) {
    private val texts = HashMap<String, ByteArray>(o.size * 4 / 3 + 1)

    init { for ((k, v) in o) texts[k] = v.toString().toByteArray() }

    operator fun contains(key: String): Boolean = key in texts
    operator fun get(key: String): JsonObject? = texts[key]?.let { Json.parseToJsonElement(String(it)).jsonObject }
}
