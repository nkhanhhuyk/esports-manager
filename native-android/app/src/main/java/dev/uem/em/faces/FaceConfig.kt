package dev.uem.em.faces

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.util.Base64

/**
 * One feature of a face, as in facesjs's `FaceConfig` (github.com/zengm-games/facesjs, the owner's fork
 * github.com/nkhanhhuyk/facesjs): the part id and the settings facesjs uses for that feature. A setting that is
 * null is absent, which matters: facesjs rotates a feature only when it has an `angle`.
 */
class FacePart(
    var id: String,
    var color: String? = null,
    var size: Double? = null,
    var shave: String? = null,
    var angle: Double? = null,
    var flip: Boolean? = null,
) {
    fun copy() = FacePart(id, color, size, shave, angle, flip)
}

/**
 * A face in facesjs's format: the same JSON as the zengm face editor's (zengm.com/facesjs/editor), so a face made in
 * the editor can be brought into the game and any face in the game opened in the editor.
 */
class FaceConfig(
    var fatness: Double,
    var teamColors: List<String>,
    /** Feature name ([FEATURES]) → part. */
    val parts: LinkedHashMap<String, FacePart>,
) {
    operator fun get(feature: String): FacePart? = parts[feature]

    fun copy() = FaceConfig(fatness, teamColors.toList(), LinkedHashMap(parts.mapValues { it.value.copy() }))

    /** The same face in another team's colours. */
    fun withColors(colors: List<String>) = FaceConfig(fatness, colors, parts)

    /** JSON in facesjs's key order. */
    fun toJson(): JsonObject {
        val m = LinkedHashMap<String, kotlinx.serialization.json.JsonElement>()
        m["fatness"] = num(fatness)
        m["teamColors"] = JsonArray(teamColors.map { JsonPrimitive(it) })
        for ((name, p) in parts) {
            val f = LinkedHashMap<String, kotlinx.serialization.json.JsonElement>()
            f["id"] = JsonPrimitive(p.id)
            p.color?.let { f["color"] = JsonPrimitive(it) }
            p.shave?.let { f["shave"] = JsonPrimitive(it) }
            p.angle?.let { f["angle"] = num(it) }
            p.flip?.let { f["flip"] = JsonPrimitive(it) }
            p.size?.let { f["size"] = num(it) }
            m[name] = JsonObject(f)
        }
        return JsonObject(m)
    }

    fun toJsonString(): String = toJson().toString()

    /** A link that opens this face in the zengm face editor. */
    fun editorLink(): String = EDITOR + Base64.getEncoder().encodeToString(toJsonString().toByteArray(Charsets.UTF_8))

    companion object {
        /** The features in facesjs's drawing order. */
        val FEATURES = listOf(
            "hairBg", "body", "jersey", "ear", "head", "eyeLine", "smileLine", "miscLine",
            "facialHair", "eye", "eyebrow", "hair", "mouth", "nose", "glasses", "accessories",
        )
        const val EDITOR = "https://zengm.com/facesjs/editor/#"
        /** facesjs's `defaultTeamColors`. */
        val DEFAULT_COLORS = listOf("#89bfd3", "#7a1319", "#07364f")

        private fun num(x: Double): JsonPrimitive = if (x == Math.rint(x) && kotlin.math.abs(x) < 1e15) JsonPrimitive(x.toLong()) else JsonPrimitive(x)

        /** A face from facesjs JSON; unknown keys are ignored and a missing feature is left out. Null if it is not a face. */
        fun fromJson(j: JsonObject): FaceConfig? {
            val parts = LinkedHashMap<String, FacePart>()
            for (name in FEATURES) {
                val o = (j[name] as? JsonObject) ?: continue
                val id = (o["id"] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: continue
                fun s(k: String) = (o[k] as? JsonPrimitive)?.takeIf { it.isString }?.content
                fun d(k: String) = (o[k] as? JsonPrimitive)?.doubleOrNull
                parts[name] = FacePart(id, s("color"), d("size"), s("shave"), d("angle"), (o["flip"] as? JsonPrimitive)?.booleanOrNull)
            }
            if (parts.isEmpty()) return null
            val fat = (j["fatness"] as? JsonPrimitive)?.doubleOrNull ?: 0.5
            val colors = (j["teamColors"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.takeIf { p -> p.isString }?.content }
            return FaceConfig(fat, if (colors.isNullOrEmpty()) DEFAULT_COLORS else colors, parts)
        }

        fun parse(json: String): FaceConfig? = runCatching { fromJson(Json.parseToJsonElement(json).jsonObject) }.getOrNull()

        /**
         * A face from a zengm face editor link (or just the part after `#`, or the JSON itself). The editor keeps the
         * face as Base64 JSON in the link.
         */
        fun fromEditorLink(link: String): FaceConfig? {
            val t = link.trim()
            if (t.startsWith("{")) return parse(t)
            val code = t.substringAfter('#', t).trim().substringBefore('&')
            if (code.isEmpty()) return null
            val clean = code.replace('-', '+').replace('_', '/').let { it + "=".repeat((4 - it.length % 4) % 4) }
            val bytes = runCatching { Base64.getDecoder().decode(clean) }.getOrNull()
                ?: runCatching { Base64.getDecoder().decode(java.net.URLDecoder.decode(code, "UTF-8")) }.getOrNull()
                ?: return null
            return parse(String(bytes, Charsets.UTF_8))
        }
    }
}

/**
 * A number the way JavaScript prints it (`String(x)`): no ".0" on whole numbers, plain decimals from 1e-6 to 1e21,
 * exponents like "1e-8" outside. The face SVG keeps facesjs's numbers this way.
 */
fun jsNum(x: Double): String {
    if (x.isNaN()) return "NaN"
    if (x.isInfinite()) return if (x > 0) "Infinity" else "-Infinity"
    if (x == 0.0) return "0"
    val ax = kotlin.math.abs(x)
    if (x == Math.rint(x) && ax < 1e21) return BigDecimal(x).toPlainString()
    val s = x.toString()
    if ('E' !in s) return s
    // JDK 17 sometimes prints an extra digit for powers of two (e.g. 2^-44).
    // Only shorten a scientific decimal if the result parses back to the same coordinate.
    var decimal = BigDecimal(s).stripTrailingZeros()
    if (decimal.precision() > 1) {
        val exact = BigDecimal(x)
        while (decimal.precision() > 1) {
            val digits = decimal.precision() - 1
            val nearest = exact.round(MathContext(digits, RoundingMode.HALF_EVEN))
            val shorter = if (nearest.toDouble() == x) nearest else {
                // At a power of two the interval is wider away from zero.
                val upper = exact.round(MathContext(digits, RoundingMode.UP))
                if (upper.toDouble() != x) break
                upper
            }
            decimal = shorter.stripTrailingZeros()
        }
    }
    return if (ax >= 1e-6 && ax < 1e21) decimal.toPlainString() else decimal.toString().replace('E', 'e')
}
