package dev.uem.em.faces

import dev.uem.em.data.DataSource
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject

/**
 * The face parts of facesjs (assets/faces/parts.json, built by scripts/faces/build-face-parts.mjs from the owner's
 * fork github.com/nkhanhhuyk/facesjs, Apache-2.0): each part's SVG after facesjs's own processing, the genders facesjs
 * gives it and its bounding box, worked out the way facesjs's `faceToSvgString` does. Everything is offline.
 */
object FaceParts {
    class Part(val gender: String, val bbox: DoubleArray?, val svg: String)

    @Volatile private var features: Map<String, Map<String, Part>> = emptyMap()
    @Volatile var source: String = ""
        private set
    private val male = HashMap<String, List<String>>()

    val ready get() = features.isNotEmpty()

    fun init(src: DataSource) {
        if (ready) return
        val text = runCatching { src.read("faces/parts.json") }.getOrNull() ?: return
        load(text)
    }

    @Synchronized
    fun load(json: String) {
        if (ready) return
        val j = Json.parseToJsonElement(json).jsonObject
        val out = LinkedHashMap<String, Map<String, Part>>()
        for ((feature, ids) in (j["features"] as JsonObject)) {
            val m = LinkedHashMap<String, Part>()
            for ((id, v) in (ids as JsonObject)) {
                val o = v as JsonObject
                val b = (o["b"] as? JsonArray)?.map { (it as JsonPrimitive).doubleOrNull ?: 0.0 }?.toDoubleArray()
                m[id] = Part((o["g"] as JsonPrimitive).content, b, (o["s"] as JsonPrimitive).content)
            }
            out[feature] = m
        }
        source = (j["source"] as? JsonPrimitive)?.content ?: ""
        male.clear()
        features = out
    }

    fun part(feature: String, id: String): Part? = features[feature]?.get(id)

    /** Part ids a man can have ("male" or "both" in facesjs), sorted so a seed always picks the same part. */
    fun maleIds(feature: String): List<String> = synchronized(male) {
        male.getOrPut(feature) { features[feature]?.filter { it.value.gender != "female" }?.keys?.sorted() ?: emptyList() }
    }

    fun has(feature: String) = features.containsKey(feature)
}
