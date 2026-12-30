package dev.uem.em.data

import dev.uem.em.core.Rng
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Reads bundled data files (Android assets in the app, the repository files in JVM tests). */
fun interface DataSource {
    fun read(name: String): String
}

class Region(val id: String, val name: String, val short: String, val macro: String, val economy: Double)
class Country(val code: String, val name: String, val region: String, val culture: String, val langs: List<String>, val moba: Int, val shooter: Int, val weight: Int, val continent: String = "")
class Culture(val first: List<String>, val last: List<String>, val eastern: Boolean)

/** Static tables exported from the web version (assets/gamedata.json, scripts/native-export.ts). */
object GameData {
    lateinit var regions: Map<String, Region>
        private set
    lateinit var countries: Map<String, Country>
        private set
    lateinit var cultures: Map<String, Culture>
        private set
    private lateinit var macros: Map<String, String>
    private lateinit var macroShorts: Map<String, String>
    private lateinit var handleRoots: List<String>
    private lateinit var handlePrefix: List<String>
    private lateinit var handleSuffix: List<String>
    private lateinit var orgA: List<String>
    private lateinit var orgB: List<String>
    private lateinit var orgSuffix: List<String>
    @Volatile private var loaded = false

    @Synchronized
    fun init(src: DataSource) {
        if (loaded) return
        val j = Json.parseToJsonElement(src.read("gamedata.json")).jsonObject
        fun strs(a: JsonArray) = a.map { it.jsonPrimitive.content }
        regions = j["regions"]!!.jsonArray.map { it.jsonObject }.associate { o ->
            val id = o.s("id")
            id to Region(id, o.s("name"), o.s("short"), o.s("macro"), o["economy"]!!.jsonPrimitive.double)
        }
        macros = j["macros"]!!.jsonObject.mapValues { it.value.jsonObject.s("name") }
        macroShorts = j["macros"]!!.jsonObject.mapValues { it.value.jsonObject.s("short") }
        countries = j["countries"]!!.jsonArray.map { it.jsonObject }.associate { o ->
            val code = o.s("code")
            code to Country(code, o.s("name"), o.s("region"), o.s("culture"), strs(o["langs"]!!.jsonArray), o["moba"]!!.jsonPrimitive.int, o["shooter"]!!.jsonPrimitive.int, o["weight"]!!.jsonPrimitive.int, o["continent"]?.jsonPrimitive?.content ?: "")
        }
        cultures = j["cultures"]!!.jsonObject.mapValues { (_, v) ->
            val o = v.jsonObject
            Culture(strs(o["first"]!!.jsonArray), strs(o["last"]!!.jsonArray), o["eastern"]?.jsonPrimitive?.booleanOrNull ?: false)
        }
        val h = j["handles"]!!.jsonObject
        handleRoots = strs(h["roots"]!!.jsonArray)
        handlePrefix = strs(h["prefix"]!!.jsonArray)
        handleSuffix = strs(h["suffix"]!!.jsonArray)
        val ow = j["orgWords"]!!.jsonObject
        orgA = strs(ow["a"]!!.jsonArray)
        orgB = strs(ow["b"]!!.jsonArray)
        orgSuffix = strs(ow["suffix"]!!.jsonArray)
        loaded = true
        // Per-country name pools and the in-game-name bank (without the asset, the culture lists above).
        NameBank.init(src)
    }

    private fun JsonObject.s(k: String) = this[k]!!.jsonPrimitive.content

    /** A continent's (macro region's) name. */
    fun macroName(m: String): String = macros[m] ?: m
    fun macroShort(m: String): String = macroShorts[m] ?: m

    fun macroNames(): Collection<String> = macros.values

    /** A league region id (single region, or macro with optional ".”-separated member list). */
    fun expand(id: String): List<String> {
        if (regions.containsKey(id)) return listOf(id)
        val macro = id.substringBefore('-')
        if (!macros.containsKey(macro)) return emptyList()
        return if ('-' in id) id.substringAfter('-').split('.') else regions.values.filter { it.macro == macro }.map { it.id }
    }

    /** Continents with an Esports Nations Cup qualifier, in calendar order. */
    val CONTINENTS = listOf("Asia", "Europe", "North America", "South America", "Africa", "Oceania")

    fun continentOf(code: String): String = countries[code]?.continent ?: ""

    /** A country inside a sentence: "the Philippines", "Japan" ([other] when the code is no country's). */
    fun countryInText(code: String, other: String = code): String = countries[code]?.name?.let { if (takesThe(it)) "the $it" else it } ?: other
    private val WITH_THE = setOf("Netherlands", "Caribbean Netherlands", "Philippines", "Bahamas", "Gambia", "Comoros", "Maldives", "Seychelles", "Isle of Man",
        "Republic of the Congo", "DR Congo", "British Indian Ocean Territory", "French Southern Territories")
    private fun takesThe(name: String) = name in WITH_THE || name.startsWith("United ") || name.endsWith(" Republic") || (name.endsWith(" Islands") && !name.startsWith("Heard "))

    fun regionShort(id: String): String = regions[id]?.short ?: id.substringBefore('-')
    fun regionName(id: String): String = regions[id]?.name ?: macros[id.substringBefore('-')] ?: id
    fun economy(id: String): Double = expand(id).let { r -> if (r.isEmpty()) 0.5 else r.sumOf { regions[it]!!.economy } / r.size }
    fun regionOf(nat: String) = countries[nat]?.region ?: "NA"

    /**
     * Whether a country lies in one of these regions. (Never compare a country's code with region ids: "SA" is Saudi Arabia
     * and South Asia, "NA" is Namibia and North America.)
     */
    fun lies(country: String, regions: Collection<String>): Boolean = countries[country]?.region?.let { it in regions } == true

    /**
     * A fictional person's (first, last) names: the country's name pools (see [NameBank]; men's names), else a British
     * man's for a code without pools, else (no name bank at all) its culture's lists.
     */
    fun personName(rng: Rng, nat: String): Pair<String, String> {
        NameBank.person(rng, nat)?.let { return it }
        NameBank.person(rng, "GB")?.let { return it }
        val c = cultures[countries[nat]?.culture ?: "english"] ?: cultures["english"]!!
        return rng.pick(c.first) to rng.pick(c.last)
    }

    /**
     * Family name first (Korean, Chinese, Japanese, Vietnamese, Hungarian order). In a country of several naming
     * traditions it depends on the person: a Chinese Malaysian's or Singaporean's surname, not a Malay or Indian name.
     */
    fun isEastern(nat: String, last: String = ""): Boolean =
        NameBank.eastern(nat, last) ?: (cultures[countries[nat]?.culture ?: ""]?.eastern ?: false)

    private val LEET = mapOf('a' to '4', 'e' to '3', 'i' to '1', 'o' to '0', 's' to '5')

    /**
     * A new in-game name, unique in [used]: from the name bank (words, made-up words in the player's culture's sound,
     * names made from the player's own name, compounds and players' styling; see [NameBank.handle]), else the older
     * root-and-affix scheme.
     */
    fun makeHandle(rng: Rng, used: MutableSet<String>, nat: String = "", first: String = "", last: String = ""): String {
        NameBank.handle(rng, used, nat, first, last, handleRoots)?.let { return it }
        repeat(40) {
            val root = rng.pick(handleRoots)
            val r = rng.next()
            var h = when {
                r < 0.4 -> root
                r < 0.52 -> root + rng.int(1, 99)
                r < 0.62 -> rng.pick(handlePrefix) + root
                r < 0.72 -> root + rng.pick(handleSuffix)
                r < 0.8 -> root.lowercase()
                r < 0.86 -> Regex("[aeios]").find(root)?.let { m -> root.replaceRange(m.range, (LEET[m.value[0]] ?: m.value[0]).toString()) } ?: root
                r < 0.93 -> {
                    val b = rng.pick(handleRoots)
                    root.take(maxOf(2, (root.length + 1) / 2)) + b.substring(b.length / 2).lowercase()
                }
                else -> root.uppercase()
            }
            if (h.length > 14) h = h.take(14)
            if (used.add(h.lowercase())) return h
        }
        val base = rng.pick(handleRoots)
        var n = 2
        while (!used.add("$base$n".lowercase())) n++
        return "$base$n"
    }

    /** Words that stand on their own after "Team" (Team Eclipse, not Team Raging). */
    private val TEAM_WORDS = listOf("Apex", "Cobalt", "Crimson", "Eclipse", "Frost", "Ghost", "Gravity", "Horizon", "Hydra", "Iron", "Jade", "Legion", "Liberty",
        "Nova", "Obsidian", "Omega", "Onyx", "Phantom", "Phoenix", "Prime", "Pulse", "Quantum", "Shadow", "Storm", "Thunder", "Titan", "Vanguard", "Velvet",
        "Vertex", "Void", "Vortex", "Zenith")

    /** The word a club is known by: "Team Ghost" and "Ghost Gaming" are both "ghost", "Crimson Serpents" is "crimsonserpents". */
    fun clubWord(name: String): String {
        val words = name.lowercase().split(' ').filter { it.isNotEmpty() && it != "team" }
        return words.filter { w -> orgSuffix.none { it.equals(w, true) } }.ifEmpty { words }.joinToString("").filter { it.isLetterOrDigit() }
    }

    /**
     * A generated club's name and short name. [used] holds the names drawn so far, [words] what the world's clubs are known by
     * ([clubWord]): "Ghost Gaming" beside "Team Ghost" is drawn again, from a random stream of its own, so that nothing else of
     * the world depends on it.
     */
    fun makeOrgName(rng: Rng, used: MutableSet<String>, words: MutableSet<String> = HashSet()): Pair<String, String> {
        val drawn = drawOrgName(rng, used)
        if (words.add(clubWord(drawn.first))) return drawn
        val own = Rng.of("club|${drawn.first}|${words.size}")
        repeat(400) { val n = drawOrgName(own, HashSet()); if (words.add(clubWord(n.first))) return n }
        return drawn
    }

    private fun drawOrgName(rng: Rng, used: MutableSet<String>): Pair<String, String> {
        repeat(60) {
            val a = rng.pick(orgA)
            val b = rng.pick(orgB)
            val r = rng.next()
            val two = if (a == b) "Team $a" else "$a $b"
            val name = when {
                r < 0.55 -> two
                r < 0.75 -> "Team ${if (a in TEAM_WORDS) a else TEAM_WORDS[orgA.indexOf(a) % TEAM_WORDS.size]}"
                r < 0.9 -> rng.pick(orgSuffix).let { s -> if (b in orgSuffix) two else "$b $s" }
                else -> if (a != b && a.length + b.length <= 11) a + b.lowercase() else two
            }
            if (!used.add(name.lowercase())) return@repeat
            val words = name.removePrefix("Team ").split(" ")
            var short = if (words.size > 1) words.joinToString("") { it.take(1) }.uppercase() else name.removePrefix("Team ").take(3).uppercase()
            if (short.length < 2) short = name.take(3).uppercase()
            return name to short.take(4)
        }
        val n = "Squad ${rng.int(100, 999)}"
        used.add(n.lowercase())
        return n to "SQD"
    }

    /** Weighted nationality for a generated player of a title family in some regions. */
    fun pickNationality(rng: Rng, regionIds: List<String>, moba: Boolean, pop: Map<String, Int>): String {
        val c = countries.values.filter { it.region in regionIds }
        if (c.isEmpty()) return "US"
        return rng.weighted(c) { x -> x.weight * Math.pow((if (moba) x.moba else x.shooter) / 60.0, 2.0) * (0.3 + (pop[x.region] ?: 30) / 100.0) }.code
    }

    fun pickCountry(rng: Rng, region: String): String {
        val regs = expand(region)
        val list = countries.values.filter { it.region in regs }
        if (list.isEmpty()) return "US"
        if (regs.size == 1) return list.maxBy { it.weight }.code
        return rng.weighted(list) { it.weight.toDouble() }.code
    }
}
