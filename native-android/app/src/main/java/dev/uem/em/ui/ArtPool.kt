package dev.uem.em.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import coil.compose.AsyncImage
import dev.uem.em.data.DataSource
import dev.uem.em.data.GameData
import dev.uem.em.data.NameBank
import dev.uem.em.model.Org
import dev.uem.em.model.Player
import dev.uem.em.model.World

/**
 * Painted pictures shipped with the app (assets/art) for fictional content: champions, heroes and agents, items,
 * runes / emblem talents / arcana / facets, spells, elemental drakes and guns that patches create, and fictional
 * players and clubs. They were drawn once with open image models (AI Horde) from descriptions of each game's look,
 * a few per kind — a hero's game and class, an item's object (its name's last word: Cleaver, Codex, Aegis), a gun's
 * name, a player's origin and whether their name is a woman's, a club's mascot (its name: Wolves, Phoenix) — and every
 * entity gets one of its kind by a fixed rule, so it keeps it. Real players, real clubs (and their academies) and real
 * game content never get one: they show their own pictures or the game's drawn badges.
 */
object ArtPool {
    /** Bundled pictures by folder (char/lol, item/fantasy, face/korea...): file names without ".webp", sorted. */
    @Volatile private var dirs: Map<String, List<String>> = emptyMap()

    /** Read the list of bundled pictures (art/index.txt); without one the game keeps its own drawn art. */
    fun init(src: DataSource) {
        if (dirs.isNotEmpty()) return
        val lines = runCatching { src.read("art/index.txt") }.getOrNull()?.lines() ?: return
        load(lines)
    }

    /** Use these picture paths ("char/lol/mage-1.webp"...). */
    fun load(paths: Collection<String>) {
        val out = HashMap<String, MutableList<String>>()
        for (raw in paths) {
            val p = raw.trim()
            if (!p.endsWith(".webp")) continue
            out.getOrPut(p.substringBeforeLast('/', "")) { ArrayList() }.add(p.substringAfterLast('/').removeSuffix(".webp"))
        }
        dirs = out.mapValues { it.value.sorted() }
    }

    val size: Int get() = dirs.values.sumOf { it.size }

    /** A bundled picture's address for the image loader. */
    fun uri(path: String) = "file:///android_asset/art/$path"

    private fun files(dir: String) = dirs[dir].orEmpty()
    private fun path(dir: String, name: String) = "$dir/$name.webp"
    private fun has(dir: String, name: String) = name in files(dir)
    private fun slug(s: String) = s.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')
    private fun word(s: String) = s.trim().split(' ').lastOrNull { it.isNotBlank() }?.lowercase()?.filter { it.isLetter() } ?: ""
    private fun h(s: String) = GenArt.mix(s.hashCode(), 7)

    /** The look of a game's items (and so which item folder it uses). */
    fun itemFamily(titleId: String) = when (titleId) { "mlbb" -> "vivid"; "hok" -> "eastern"; else -> "fantasy" }

    /**
     * A fictional champion / hero / agent: a portrait of its game and class. The game's new characters of one class
     * take the class's portraits in turn (by release order), so two of them look alike only after every portrait of the
     * class is taken; [nth] is its place among them (null: picked by its id).
     */
    fun char(titleId: String, id: String, cls: String, nth: Int? = null): String? {
        val dir = "char/$titleId"
        val all = files(dir)
        if (all.isEmpty()) return null
        val mine = all.filter { it.substringBeforeLast('-') == slug(cls) }.ifEmpty { all }
        return path(dir, mine[((nth ?: h(id)) % mine.size + mine.size) % mine.size])
    }

    /** A world's fictional character (null for the real ones). */
    fun char(w: World?, id: String?): String? {
        if (w == null || id == null) return null
        val c = w.customChars.firstOrNull { it.id == id } ?: return null
        val nth = w.customChars.filter { it.titleId == c.titleId && it.cls == c.cls }.indexOfFirst { it.id == id }
        return char(c.titleId, id, c.cls, nth)
    }

    /** A fictional item: the object its name ends with (Storm Cleaver: a cleaver), else one of its kind (physical...). */
    fun item(titleId: String, id: String, name: String, type: String): String? {
        val dir = "item/${itemFamily(titleId)}"
        val all = files(dir)
        if (all.isEmpty()) return null
        val noun = word(name)
        all.firstOrNull { it.substringAfter('-') == noun && it.substringBefore('-') == type }?.let { return path(dir, it) }
        all.firstOrNull { it.substringAfter('-') == noun }?.let { return path(dir, it) }
        val kind = all.filter { it.substringBefore('-') == type }.ifEmpty { all }
        return path(dir, kind[h(id) % kind.size])
    }

    /** A fictional keystone, core talent, arcana or facet: its name's last word (Astral Covenant: covenant) in its slot's look. */
    fun rune(slot: String, id: String, name: String): String? {
        val dir = "rune/$slot"
        val all = files(dir)
        if (all.isEmpty()) return null
        val noun = word(name)
        return path(dir, if (noun in all) noun else all[h(id) % all.size])
    }

    /** A fictional spell (Rift Step, Hex Lock...). */
    fun spell(id: String, name: String): String? {
        val all = files("spell")
        if (all.isEmpty()) return null
        val s = slug(name)
        return path("spell", if (s in all) s else all[h(id) % all.size])
    }

    /** A fictional elemental drake ("Glacial Drake", its "Glacial Dragon Soul"); null for any other objective. */
    fun drake(name: String): String? {
        val n = name.trim()
        if (!n.endsWith(" Drake") && !n.endsWith(" Dragon Soul")) return null
        val el = n.substringBefore(' ').lowercase()
        return if (has("obj/drake", el)) path("obj/drake", el) else null
    }

    /** A fictional gun: its name (Harrow, Wasp...; "Harrow Mk 7" as Harrow), else one of its category, in its game's look. */
    fun weapon(titleId: String, id: String, name: String, category: String): String? {
        val dir = "weapon/$titleId"
        val all = files(dir)
        if (all.isEmpty()) return null
        val base = slug(name.substringBefore(" Mk ").trim())
        val cat = slug(category)
        all.firstOrNull { it == "$cat-$base" }?.let { return path(dir, it) }
        all.firstOrNull { it.substringAfter('-') == base }?.let { return path(dir, it) }
        val same = all.filter { it.substringBefore('-') == cat }.ifEmpty { all }
        return path(dir, same[h(id) % same.size])
    }

    // ------------------------------------------------------------------------------------------------ players

    /** A face for a fictional player: the picture and whether it is shown mirrored (twice the faces for the same pictures). */
    class Face(val path: String, val mirror: Boolean)

    /** The face pictures by origin: East Asia (Korea, China, Japan), Southeast Asia, South Asia, the Middle East and North Africa, Europe, Latin America, Africa. */
    private val POOL_REGION = mapOf(
        "ko" to "korea", "zh" to "china", "tw" to "china", "hk" to "china", "sg" to "china", "mn" to "china", "kz" to "china", "ja" to "japan",
        "vi" to "sea", "th" to "sea", "id" to "sea", "ph" to "sea", "my" to "sea", "kh" to "sea", "la" to "sea", "mm" to "sea", "pac_poly" to "sea", "pac_mel" to "sea",
        "in" to "south-asia", "pk" to "south-asia", "bd" to "south-asia", "lk" to "south-asia", "np" to "south-asia", "bt" to "south-asia", "mv" to "south-asia",
        "ar_eg" to "mena", "ar_gulf" to "mena", "ar_lev" to "mena", "maghreb" to "mena", "fa" to "mena", "tr_tr" to "mena", "az_az" to "mena", "hy_am" to "mena", "he" to "mena", "afg" to "mena", "uz_uz" to "mena",
        "es_ar" to "latam", "es_cl" to "latam", "es_co" to "latam", "es_mx" to "latam", "pt_br" to "latam", "cw" to "latam",
        "affr" to "africa", "gh" to "africa", "ke" to "africa", "mg" to "africa", "namibia" to "africa", "ng" to "africa", "rw" to "africa", "shona" to "africa", "so" to "africa",
        "sotho" to "africa", "ss" to "africa", "sw" to "africa", "ug" to "africa", "za_zu" to "africa", "zm_mw" to "africa", "pt_af" to "africa", "et" to "africa", "km_com" to "africa", "ht" to "africa")
    /** Pools whose people have many origins: one by the player (Asian Americans: East or Southeast Asia; Americans and Britons: mostly Europe). */
    private val MIXED = mapOf("asam" to listOf("china", "korea", "japan", "sea"), "en_us" to listOf("europe", "europe", "europe", "africa", "europe", "latam"),
        "en_gb" to listOf("europe", "europe", "europe", "europe", "africa", "south-asia"))
    /** By culture, for names from before the name bank (older saves). */
    private val CULTURE_REGION = mapOf("korean" to "korea", "chinese" to "china", "taiwanese" to "china", "cantonese" to "china", "mongolian" to "china", "japanese" to "japan",
        "vietnamese" to "sea", "thai" to "sea", "indonesian" to "sea", "filipino" to "sea", "malay" to "sea", "khmer" to "sea", "burmese" to "sea",
        "indian" to "south-asia", "pakistani" to "south-asia", "bengali" to "south-asia", "arabic" to "mena", "persian" to "mena", "turkish" to "mena", "central_asian" to "mena",
        "african_south" to "africa", "african_west" to "africa", "african_east" to "africa")

    /** Where a player's face comes from, from their names (the pool they were drawn from) or else their country. */
    fun regionOf(p: Player): String = regionOf(p, runCatching { NameBank.origin(p.nat, p.first, p.last) }.getOrNull())

    private fun regionOf(p: Player, o: NameBank.Origin?): String {
        if (o != null) {
            POOL_REGION[o.pool]?.let { return it }
            MIXED[o.pool]?.let { return it[GenArt.mix(p.id, 11) % it.size] }
            return "europe"
        }
        val c = runCatching { GameData.countries[p.nat] }.getOrNull()
        CULTURE_REGION[c?.culture ?: ""]?.let { return it }
        return when (c?.continent) {
            "Africa" -> "africa"
            "South America" -> "latam"
            "Asia" -> "sea"
            else -> if (c?.culture == "spanish" || c?.culture == "portuguese") "latam" else "europe"
        }
    }

    /** Whether a player's given name is a woman's (from the name bank; unknown names count as men's). */
    fun femaleOf(p: Player): Boolean = runCatching { NameBank.origin(p.nat, p.first, p.last)?.female }.getOrNull() ?: false

    /**
     * A fictional player's face: one of their origin's portraits of their gender, picked by the player's id (and shown
     * mirrored for every other player). Real players: null (their photo, or the drawn badge).
     */
    fun face(p: Player): Face? {
        if (p.real) return null
        val o = runCatching { NameBank.origin(p.nat, p.first, p.last) }.getOrNull()
        val region = regionOf(p, o)
        val g = if (o?.female == true) "f-" else "m-"
        val dir = "face/$region"
        val own = files(dir).filter { it.startsWith(g) }
        val (d, list) = if (own.isNotEmpty()) dir to own else "face/europe" to files("face/europe").filter { it.startsWith(g) }
        if (list.isEmpty()) return null
        val x = GenArt.mix(p.id, 5)
        return Face(path(d, list[x % list.size]), (x / list.size) % 2 == 1)
    }

    // ------------------------------------------------------------------------------------------------ clubs

    /** Mascot emblems by the word clubs are named after (Storm Wolves: wolves); others take a general emblem. */
    fun logo(org: Org?): String? {
        if (org == null || org.real) return null
        val all = files("logo")
        if (all.isEmpty()) return null
        val words = org.name.split(' ', '-').map { it.lowercase().filter { c -> c.isLetter() } }
        for (wd in words.asReversed()) if (wd in all) return path("logo", wd)
        val generic = all.filter { it.startsWith("emblem-") }.ifEmpty { all }
        // Consecutive organisations (a league's clubs are made together) take different emblems.
        return path("logo", generic[(org.id * 37 % generic.size + generic.size) % generic.size])
    }

    /**
     * The colours an emblem is shown in: the black of the picture becomes a deep shade of the club's main colour, the
     * white its second colour (or a light tint of the main one when the two are too alike), the greys in between.
     */
    fun logoColors(c1: Color?, c2: Color?): Pair<Color, Color> {
        val main = c1 ?: Color(0xFF3A86FF)
        val dark = Color(main.red * 0.22f + 0.02f, main.green * 0.22f + 0.025f, main.blue * 0.22f + 0.04f)
        fun lum(c: Color) = 0.299f * c.red + 0.587f * c.green + 0.114f * c.blue
        val light = when {
            c2 != null && lum(c2) - lum(dark) > 0.35f -> c2
            lum(main) - lum(dark) > 0.35f -> main
            else -> Color(0.5f + main.red * 0.5f, 0.5f + main.green * 0.5f, 0.5f + main.blue * 0.5f)
        }
        return dark to light
    }

    /** A colour matrix (4 x 5, offsets in 0..255) that maps a grey picture's black to [dark] and its white to [light]. */
    fun duotoneMatrix(dark: Color, light: Color): FloatArray {
        val l = floatArrayOf(0.299f, 0.587f, 0.114f)
        fun row(d: Float, li: Float) = floatArrayOf((li - d) * l[0], (li - d) * l[1], (li - d) * l[2], 0f, d * 255f)
        return row(dark.red, light.red) + row(dark.green, light.green) + row(dark.blue, light.blue) + floatArrayOf(0f, 0f, 0f, 1f, 0f)
    }

    fun duotone(dark: Color, light: Color): ColorFilter = ColorFilter.colorMatrix(ColorMatrix(duotoneMatrix(dark, light)))
}

/**
 * A bundled picture filling [size] (cropped to a square). The game's own drawn picture ([own]) shows while the
 * painted one loads, and stays when it cannot be shown; once the painted picture is in, the drawn one is dropped.
 */
@Composable
fun PoolPic(path: String, size: Dp, filter: ColorFilter? = null, mirror: Boolean = false, own: @Composable () -> Unit) {
    var failed by remember(path) { mutableStateOf(false) }
    var loaded by remember(path) { mutableStateOf(false) }
    if (failed) { own(); return }
    Box(Modifier.size(size)) {
        if (!loaded) own()
        AsyncImage(model = ArtPool.uri(path), contentDescription = null, contentScale = ContentScale.Crop, colorFilter = filter,
            modifier = Modifier.size(size).then(if (mirror) Modifier.graphicsLayer(scaleX = -1f) else Modifier),
            onSuccess = { loaded = true }, onError = { failed = true })
    }
}
