package dev.uem.em.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import coil.compose.AsyncImage
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Optional AI pictures for fictional content (characters, items, runes / emblems / arcana / talents / facets,
 * spells, neutral objectives, guns) that have no official art: an image model the player pays for with their own
 * key — OpenAI (gpt-image) or Google (Gemini image) — draws each one once from a description built from the game's
 * data; the picture is shrunk to 256 px and kept on the phone for good, so each costs once. Off by default; with no
 * key the game uses its own generated art (GenIcon, GenChampion, GenWeapon). The key stays on this phone and is sent
 * only to the provider chosen; the prompt carries only the fictional entity's name and game details.
 */
object AiArt {
    /** Kinds of pictures, in the order they are generated. */
    val KINDS = listOf("char" to "Characters", "item" to "Items", "rune" to "Runes, emblems, talents", "spell" to "Spells", "obj" to "Neutral objectives", "weapon" to "Guns")

    /** Bumped after pictures are drawn or removed, so screens show them. */
    var revision by androidx.compose.runtime.mutableIntStateOf(0)

    /** Where generated pictures are kept: pictures/ai/<kind>/<id>.webp (set by the app). */
    @Volatile var dir: File? = null

    private fun safe(id: String) = id.replace(Regex("[^A-Za-z0-9_.-]"), "_").take(80)
    fun target(kind: String, id: String): File? = dir?.let { File(it, "$kind/${safe(id)}.webp") }
    fun file(kind: String, id: String): File? = target(kind, id)?.takeIf { it.exists() && it.length() > 0 }

    /** One picture to draw. */
    class Job(val kind: String, val id: String, val name: String, val prompt: String)

    /** Rough cost per picture in US dollars (shown before generating; the provider's price list decides). */
    fun costPer(provider: String, model: String, quality: String): Double = when {
        provider == "gemini" -> 0.04
        model.contains("mini") -> if (quality == "low") 0.006 else 0.015
        else -> when (quality) { "low" -> 0.011; "high" -> 0.17; else -> 0.042 }
    }

    // ------------------------------------------------------------------ what to draw

    private const val RULES = "An original design, not based on any existing game, film or character. No text, letters, numbers, logos or watermark. Square image, subject centered."

    fun prompt(kind: String, name: String, game: String, details: String): String = when (kind) {
        "char" -> "Head-and-shoulders portrait icon of $name, a $details in the video game $game: painted digital game art, expressive face, outfit and weapon that fit the role, dramatic rim lighting, rich colours, dark plain background. $RULES"
        "item" -> "Item icon for the video game $game: $name, $details. A single object, painted fantasy game-icon style, glowing details, dark vignette background. $RULES"
        "rune" -> "Ability emblem icon for the video game $game: $name, $details. A single symbolic glyph, metallic and glowing, painted game-icon style, dark background. $RULES"
        "spell" -> "Spell icon for the video game $game: $name, $details. A single dynamic magical effect, painted game-icon style, dark background. $RULES"
        "obj" -> "Portrait icon of $name, $details in the video game $game: a fearsome creature, painted fantasy game art, dramatic lighting, dark background. $RULES"
        else -> "Side view of $name, $details for the video game $game: clean stylised concept art of the weapon, metallic and painted details, dark plain background. $RULES"
    }

    /** Every fictional entity of the chosen kinds without official art and not yet drawn (characters first). */
    fun missing(w: World?, kinds: Set<String>): List<Job> {
        val out = ArrayList<Job>()
        val titles = w?.titles ?: Catalogue.IDS
        fun add(kind: String, id: String, name: String, game: String, details: String) {
            if (kind in kinds && file(kind, id) == null) out.add(Job(kind, id, name, prompt(kind, name, game, details)))
        }
        for (tid in titles) {
            val t = Catalogue.get(tid)
            val game = t.name
            val hero = if (t.isMoba) "champion" else "agent"
            for (c in t.characters) if (Pics.char(c.id) == null) add("char", c.id, c.name, game, "${c.cls.lowercase().ifBlank { "versatile" }} $hero")
            for (it in dev.uem.em.titles.Items.of(w, tid)) if (it.img == null) add("item", it.id, it.name, game, "a ${it.type} item")
            for (r in dev.uem.em.titles.Runes.of(w, tid)) if (r.img == null && !r.slot.startsWith("level")) add("rune", r.id, r.name, game, "${r.group}: ${r.desc.take(140)}")
            for (s in dev.uem.em.titles.Spells.of(w, tid)) if (s.img == null) add("spell", s.id, s.name, game, s.desc.take(140))
            for (k in dev.uem.em.titles.Neutrals.of(w, tid)) {
                val key = objKey(t, k.id, k.objId)
                if (key == null || dev.uem.em.titles.Spells.objImage(key) == null) add("obj", key ?: k.name, k.name, game, "a neutral monster that teams fight for")
            }
            if (!t.isMoba) for (wp in dev.uem.em.mgmt.Release.weaponsOf(w, tid)) if (Pics.weapon(wp.id) == null) add("weapon", wp.id, wp.name, game, "a ${wp.category.lowercase()}")
        }
        return out.sortedBy { j -> KINDS.indexOfFirst { it.first == j.kind } }
    }

    // ------------------------------------------------------------------ providers

    private val json = Json { ignoreUnknownKeys = true }

    /** OpenAI Images API request body (gpt-image models answer with base64 PNG data). */
    fun openAiBody(model: String, prompt: String, quality: String): String = buildJsonObject {
        put("model", JsonPrimitive(model)); put("prompt", JsonPrimitive(prompt)); put("size", JsonPrimitive("1024x1024"))
        put("quality", JsonPrimitive(quality)); put("n", JsonPrimitive(1))
    }.toString()

    /** Gemini generateContent request body (the image model answers with inline image data). */
    fun geminiBody(prompt: String): String = buildJsonObject {
        put("contents", buildJsonArray { add(buildJsonObject { put("parts", buildJsonArray { add(buildJsonObject { put("text", JsonPrimitive(prompt)) }) }) }) })
    }.toString()

    /** The image bytes in an OpenAI answer: data[0].b64_json. */
    fun parseOpenAi(body: String): ByteArray {
        val o = json.parseToJsonElement(body).jsonObject
        val b64 = o["data"]?.jsonArray?.firstOrNull()?.jsonObject?.get("b64_json")?.jsonPrimitive?.content ?: error(errorText(o) ?: "no image in the answer")
        return java.util.Base64.getDecoder().decode(b64)
    }

    /** The image bytes in a Gemini answer: the first part with inline data (camelCase or snake_case). */
    fun parseGemini(body: String): ByteArray {
        val o = json.parseToJsonElement(body).jsonObject
        val parts = o["candidates"]?.jsonArray?.firstOrNull()?.jsonObject?.get("content")?.jsonObject?.get("parts")?.jsonArray ?: JsonArray(emptyList())
        for (p in parts) {
            val d = (p.jsonObject["inlineData"] ?: p.jsonObject["inline_data"])?.jsonObject?.get("data")?.jsonPrimitive?.content
            if (d != null) return java.util.Base64.getDecoder().decode(d)
        }
        error(errorText(o) ?: "the model answered without an image (it may have declined the description)")
    }

    private fun errorText(o: JsonObject): String? = (o["error"] as? JsonObject)?.get("message")?.jsonPrimitive?.content

    private fun post(url: String, headers: Map<String, String>, body: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.requestMethod = "POST"; c.doOutput = true; c.connectTimeout = 20_000; c.readTimeout = 180_000
            c.setRequestProperty("Content-Type", "application/json")
            for ((k, v) in headers) c.setRequestProperty(k, v)
            c.outputStream.use { it.write(body.toByteArray()) }
            val code = c.responseCode
            val text = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
            if (code !in 200..299) {
                val msg = runCatching { errorText(json.parseToJsonElement(text).jsonObject) }.getOrNull()
                error("HTTP $code${msg?.let { ": $it" } ?: ""}")
            }
            return text
        } finally { c.disconnect() }
    }

    /** Draw one picture with the chosen provider and keep it (256 px WebP). Throws with the provider's message on failure. */
    fun generate(job: Job, provider: String, key: String, model: String, quality: String) {
        require(key.isNotBlank()) { "no API key" }
        val bytes = if (provider == "gemini") {
            val m = model.ifBlank { "gemini-2.5-flash-image" }
            parseGemini(post("https://generativelanguage.googleapis.com/v1beta/models/$m:generateContent", mapOf("x-goog-api-key" to key), geminiBody(job.prompt)))
        } else {
            parseOpenAi(post("https://api.openai.com/v1/images/generations", mapOf("Authorization" to "Bearer $key"), openAiBody(model.ifBlank { "gpt-image-1" }, job.prompt, quality)))
        }
        save(job.kind, job.id, bytes)
    }

    /** Shrink to 256 px and write it (small: a few dozen KB per picture). */
    fun save(kind: String, id: String, bytes: ByteArray) {
        val src = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: error("the answer was not an image")
        val scaled = Bitmap.createScaledBitmap(src, 256, 256, true)
        val f = target(kind, id) ?: error("no picture folder")
        f.parentFile?.mkdirs()
        val tmp = File(f.parentFile, f.name + ".tmp")
        tmp.outputStream().use { out -> @Suppress("DEPRECATION") scaled.compress(Bitmap.CompressFormat.WEBP, 85, out) }
        if (!tmp.renameTo(f)) { tmp.copyTo(f, overwrite = true); tmp.delete() }
    }

    /** Number of AI pictures kept and their size in bytes. */
    fun stored(): Pair<Int, Long> {
        val files = dir?.walkTopDown()?.filter { it.isFile && it.name.endsWith(".webp") }?.toList().orEmpty()
        return files.size to files.sumOf { it.length() }
    }

    /** Remove every AI picture (the game's own art comes back). */
    fun clear() { dir?.deleteRecursively() }
}

/** A generated AI picture when there is one for this entity, else the game's own art. */
@Composable
fun AiOr(kind: String, id: String?, size: Dp, own: @Composable () -> Unit) {
    val f = remember(kind, id, AiArt.revision) { id?.let { AiArt.file(kind, it) } }
    if (f == null) own() else Box(Modifier.size(size)) { AsyncImage(model = f, contentDescription = id, contentScale = ContentScale.Crop, modifier = Modifier.size(size)) }
}
