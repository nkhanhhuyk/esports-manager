package dev.uem.em.data

import dev.uem.em.core.Rng
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.text.Normalizer

/**
 * Fictional people's names and in-game names (assets/names.json).
 *
 * Every country and territory has its own mix of name pools: the United States mostly American English names with
 * Hispanic and Asian-American ones, Switzerland German, French and Italian ones, Singapore Chinese, Malay and Indian
 * ones. A pool holds up to 300 first names (by gender), up to 300 middle names (patronymics in Russia, the mother's
 * surname in the Philippines, Văn / Thị in Vietnam) and up to 300 surnames (female forms where the language has them),
 * and a pool's patterns combine them: first + last, first + middle + last, two given names, two surnames (Spanish,
 * Portuguese), hyphenated double-barrelled names (Jean-Pierre, Smith-Jones), a father's name instead of a surname
 * (Ethiopia, Somalia, Malaysia, Mongolia). Lists come from the Faker project's person providers (MIT) and hand-curated
 * romanised lists. Each list is one string with offsets, so the whole bank costs a couple of megabytes at most.
 *
 * In-game names: ordinary words (most professional handles are), pronounceable made-up words flavoured by the player's
 * culture, names made from the player's own name, compounds (CamelCase, "The..."), short handles, and the styling
 * players use (lower case, a digit for a letter, trailing digits, mixed case, a stretched last letter).
 */
object NameBank {
    /** A list of names stored as one string. */
    class Names(private val raw: String) {
        private val starts: IntArray
        init {
            var n = 1
            for (ch in raw) if (ch == '|') n++
            starts = IntArray(n)
            var k = 1
            for (i in raw.indices) if (raw[i] == '|') starts[k++] = i + 1
        }
        val size: Int get() = starts.size
        operator fun get(i: Int): String = raw.substring(starts[i], if (i + 1 < starts.size) starts[i + 1] - 1 else raw.length)
        fun pick(rng: Rng): String = get((rng.next() * size).toInt().coerceIn(0, size - 1))
        fun forEach(f: (String) -> Unit) { for (i in 0 until size) f(get(i)) }
    }

    class Pattern(val tokens: List<String>, val weight: Double)
    class Pool(val fm: Names, val ff: Names, val lm: Names, val lf: Names?, val mm: Names?, val mf: Names?, val b: Names?,
               val patterns: List<Pattern>, val eastern: Boolean, val id: String = "") {
        private fun set(vararg ns: Names?): Set<String> { val s = HashSet<String>(); for (n in ns) n?.forEach { s.add(it) }; return s }
        /** Look-up sets for [origin], made when first needed. */
        val femaleFirst: Set<String> by lazy { set(ff) }
        val maleFirst: Set<String> by lazy { set(fm) }
        /** Given and middle names together (Vietnamese "Ngọc" is a man's middle name and a woman's given name). */
        val femaleAny: Set<String> by lazy { set(ff, mf) }
        val maleAny: Set<String> by lazy { set(fm, mm) }
        val family: Set<String> by lazy { set(lm, lf) }
        /** Words of the men's and of the women's family names (Petrov / Petrova, Kowalski / Kowalska), for [maleOf]. */
        val maleFamilyWords: Set<String> by lazy { words(lm) }
        val femaleFamilyWords: Set<String> by lazy { words(lf) }
        private fun words(n: Names?): Set<String> { val s = HashSet<String>(); n?.forEach { e -> for (x in e.split(' ', '-')) if (x.isNotBlank()) s.add(x) }; return s }
    }

    /** Where a fictional person's names come from: the name pool (en_us, es_mx, ko...) and whether the given name is a woman's. */
    class Origin(val pool: String, val female: Boolean)
    /** A country's pools; [eastMode]: 0 given name first, 1 family name first, 2 family name first for names of [eastSurnames]. */
    class Mix(val pools: List<Pool>, val weights: DoubleArray, val eastMode: Int, val eastSurnames: Set<String>?)

    @Volatile var loaded = false
        private set
    private var mixes: Map<String, Mix> = emptyMap()
    private var words: Names? = null
    private var adjectives: Names? = null
    private var flavours: Map<String, List<String>> = emptyMap()
    private var cultFlavour: Map<String, String> = emptyMap()

    /**
     * Share of generated people with women's names: none. The game's players and staff are men (the owner's choice,
     * 15 Dec 2026). The draw is still made, so every other name of a world comes out as it did before.
     */
    const val FEMALE = 0.0

    @Synchronized
    fun init(src: DataSource) {
        if (loaded) return
        val j = runCatching { Json.parseToJsonElement(src.read("names.json")).jsonObject }.getOrNull() ?: return
        val lists = HashMap<String, Names>()
        val listObj = j["lists"]!!.jsonObject
        fun list(id: String?): Names? = id?.let { k -> lists.getOrPut(k) { Names(listObj[k]!!.jsonPrimitive.content) } }
        val styles = j["styles"]!!.jsonObject.mapValues { (_, v) ->
            v.jsonPrimitive.content.split(',').map { p -> Pattern(p.substringBefore(':').split(' '), p.substringAfter(':').toDouble()) }
        }
        fun JsonObject.s(k: String) = this[k]?.jsonPrimitive?.contentOrNull
        val pools = j["pools"]!!.jsonObject.mapValues { v ->
            val o = v.value.jsonObject
            Pool(list(o.s("fm"))!!, list(o.s("ff"))!!, list(o.s("lm"))!!, list(o.s("lf")), list(o.s("mm")), list(o.s("mf")), list(o.s("b")),
                styles[o.s("st")] ?: styles["w"]!!, o["e"]?.jsonPrimitive?.intOrNull == 1, v.key)
        }
        val out = HashMap<String, Mix>()
        for ((code, v) in j["countries"]!!.jsonObject) {
            val parts = v.jsonPrimitive.content.split(',').mapNotNull { p -> pools[p.substringBefore(':')]?.let { it to p.substringAfter(':').toDouble() } }
            if (parts.isEmpty()) continue
            val east = parts.filter { it.first.eastern }
            val cultureEastern = GameData.cultures[GameData.countries[code]?.culture ?: ""]?.eastern ?: false
            val mode: Int; var set: Set<String>? = null
            when {
                east.size == parts.size -> mode = 1
                east.isEmpty() -> mode = 0
                else -> {
                    // Family name first for the names of the country's East Asian pools (Chinese Malaysians and Singaporeans),
                    // not for a small diaspora (Japanese Brazilians write their names the Brazilian way).
                    val q = if (cultureEastern) east else east.filter { it.second >= 15 }
                    if (q.isEmpty()) mode = 0 else {
                        mode = 2
                        val s = HashSet<String>()
                        for ((p, _) in q) { p.lm.forEach { s.add(it) }; p.lf?.forEach { s.add(it) } }
                        // Older saves' names of the country's culture.
                        if (cultureEastern) GameData.cultures[GameData.countries[code]?.culture ?: ""]?.last?.let { s.addAll(it) }
                        set = s
                    }
                }
            }
            out[code] = Mix(parts.map { it.first }, parts.map { it.second }.toDoubleArray(), mode, set)
        }
        mixes = out
        j["ign"]?.jsonObject?.let { ign ->
            words = ign.s("words")?.let { Names(it) }
            adjectives = ign.s("adj")?.let { Names(it) }
            val fl = ign["flavours"]!!.jsonObject.mapValues { it.value.jsonPrimitive.content.split('|') }
            flavours = fl - "map"
            cultFlavour = fl["map"].orEmpty().associate { it.substringBefore('=') to it.substringAfter('=') }
        }
        loaded = true
    }

    private fun pool(rng: Rng, m: Mix): Pool {
        var total = 0.0
        for (w in m.weights) total += w
        var r = rng.next() * total
        for (i in m.pools.indices) { r -= m.weights[i]; if (r <= 0) return m.pools[i] }
        return m.pools.last()
    }

    /** A fictional person's (first, last) names for a nationality, or null when the country has no pools. */
    fun person(rng: Rng, nat: String): Pair<String, String>? {
        val m = mixes[nat] ?: return null
        return fromPool(rng, pool(rng, m))
    }

    /**
     * A man's names for a fictional person whose given name is a woman's (saves from before the game's people were all
     * men): new given names (middle names too: Thị, -ovna) from the person's own name pool. The family name stays unless
     * it is a woman's form (Petrova, Kowalska, Jónsdóttir), which becomes a man's family name of the pool. Null when the
     * country has no pools.
     */
    fun maleOf(rng: Rng, nat: String, first: String, last: String): Pair<String, String>? {
        val m = mixes[nat] ?: return null
        val id = origin(nat, first, last)?.pool
        val p = m.pools.firstOrNull { it.id == id } ?: pool(rng, m)
        val (f, l) = fromPool(rng, p)
        val words = last.trim().split(' ', '-').filter { it.isNotBlank() }
        val womans = words.isEmpty() || words.any { it in p.femaleFamilyWords && it !in p.maleFamilyWords }
        return f to (if (womans) l else last.trim())
    }

    /** A person's (first, last) names from one pool: a pattern, then each part from its list (see [FEMALE]). */
    private fun fromPool(rng: Rng, p: Pool): Pair<String, String> {
        val female = rng.chance(FEMALE)
        var total = 0.0
        for (pt in p.patterns) total += pt.weight
        var r = rng.next() * total
        var pat = p.patterns.last()
        for (pt in p.patterns) { r -= pt.weight; if (r <= 0) { pat = pt; break } }
        val used = HashSet<String>()
        fun one(kind: Char): String {
            val list = when (kind) {
                'F' -> if (female) p.ff else p.fm
                'M' -> if (female) p.mf ?: p.ff else p.mm ?: p.fm
                'L' -> if (female) p.lf ?: p.lm else p.lm
                else -> p.b ?: p.fm
            }
            var s = list.pick(rng)
            var tries = 0
            // No name twice in one person ("Juan Juan", "Muhammad Muhammad Haziq").
            while (tries++ < 6 && s.split(' ', '-').any { it in used }) s = list.pick(rng)
            for (w in s.split(' ', '-')) used.add(w)
            return s
        }
        val parts = pat.tokens.map { tok -> tok.split('-').joinToString("-") { one(it[0]) } to tok[0] }
        var cut = parts.size
        while (cut > 0 && parts[cut - 1].second == 'L') cut--
        if (cut == parts.size) cut = parts.size - 1
        val first = parts.take(cut).joinToString(" ") { it.first }
        val last = parts.drop(cut).joinToString(" ") { it.first }
        return first to last
    }

    /**
     * The pool a person's names were drawn from among their country's (an American with a Spanish name: es_mx) and
     * whether the given name is a woman's: the pool that holds the given name and the family name, else the one that
     * holds the given name, else the country's main pool. A given name in both lists (or in neither) counts as a
     * man's, as most generated people are men. Null when the country has no pools.
     */
    fun origin(nat: String, first: String, last: String): Origin? {
        val m = mixes[nat] ?: return null
        // A list entry may itself hold a space or hyphen (Ji-woo, Mary Ann): the whole name first, then its first part.
        val givens = listOf(first.trim(), first.trim().substringBefore(' '), first.trim().split(' ', '-').firstOrNull { it.isNotBlank() } ?: "").distinct()
        val fams = listOf(last.trim(), last.trim().substringAfterLast(' '), last.trim().split(' ', '-').lastOrNull { it.isNotBlank() } ?: "").distinct()
        var best = m.pools[m.weights.indices.maxByOrNull { m.weights[it] } ?: 0]
        var bestGiven = ""
        var bestScore = -1.0
        for (i in m.pools.indices) {
            val p = m.pools[i]
            val g = givens.firstOrNull { it in p.femaleFirst || it in p.maleFirst }
            val score = (if (g != null) 2.0 else 0.0) + (if (fams.any { it in p.family }) 1.0 else 0.0) + m.weights[i] / 1000.0
            if (score > bestScore) { bestScore = score; best = p; bestGiven = g ?: "" }
        }
        // (Robin Thompson of Canada: Robin is a woman's name in English and a man's in French, and Thompson a family name in both.)
        fun mans(p: Pool) = p !== best && first.trim().let { it in p.maleFirst && it !in p.femaleFirst } && fams.any { it in p.family }
        return Origin(best.id, bestGiven.isNotEmpty() && womans(best, first.trim()) && m.pools.none { mans(it) })
    }

    /**
     * Whether given names read as a woman's in this pool: the whole name when the lists hold it as one entry (Seo-yeon,
     * Mary Ann), else word by word, where a word used for men too (as a given or a middle name) is no sign either way.
     * Any word only men use makes it a man's name (Vietnamese Ngọc Thức: Ngọc is also a woman's name, Thức only a man's).
     */
    private fun womans(p: Pool, first: String): Boolean {
        val f = first in p.femaleFirst; val m = first in p.maleFirst
        if (f != m) return f
        var woman = false
        for (word in first.split(' ')) {
            if (word.isBlank()) continue
            val wf = word in p.femaleAny || word.substringBefore('-') in p.femaleFirst
            val wm = word in p.maleAny || word.substringBefore('-') in p.maleFirst
            if (wm && !wf) return false
            if (wf && !wm) woman = true
        }
        return woman
    }

    /** Family name first (East Asian, Hungarian order) for this person, or null when the country has no pools. */
    fun eastern(nat: String, last: String): Boolean? {
        val m = mixes[nat] ?: return null
        return when (m.eastMode) { 0 -> false; 1 -> true; else -> last in m.eastSurnames.orEmpty() }
    }

    // ------------------------------------------------------------------------------------------------ in-game names

    /** Plain letters (Ł → L, ø → o, Đ → D) for names made from a player's name. */
    fun ascii(s: String): String {
        val sb = StringBuilder()
        for (ch in Normalizer.normalize(s, Normalizer.Form.NFD)) {
            when (ch) {
                'đ', 'ð' -> sb.append('d'); 'Đ', 'Ð' -> sb.append('D'); 'ø' -> sb.append('o'); 'Ø' -> sb.append('O')
                'ł' -> sb.append('l'); 'Ł' -> sb.append('L'); 'ß' -> sb.append("ss"); 'æ' -> sb.append("ae"); 'Æ' -> sb.append("Ae")
                'þ' -> sb.append("th"); 'Þ' -> sb.append("Th"); 'ı' -> sb.append('i'); 'œ' -> sb.append("oe")
                else -> if (ch in 'a'..'z' || ch in 'A'..'Z' || ch in '0'..'9' || ch == ' ' || ch == '-') sb.append(ch)
            }
        }
        return sb.toString()
    }

    private val LEET = mapOf('i' to '1', 'o' to '0', 'e' to '3', 'a' to '4', 's' to '5')
    private val NAME_END = listOf("s", "os", "ko", "y", "ie", "o", "x", "z", "er", "an", "in", "ky", "zy", "i")
    private val NICK_END = listOf("y", "ie", "o", "s", "", "", "i")
    private val WORD_END = listOf("y", "o", "ie", "er", "ix", "os", "zz", "ka", "ito", "sy", "ex", "on")
    private val PREFIX = listOf("x", "i", "Mr", "Lil", "Big", "Its", "Not", "Just", "oh")
    // (What is put before and behind a name somebody else has; "" doubles the last letter.)
    private val TAKEN_START = listOf("x", "i", "i", "Mr", "Its", "oh", "Lil")
    private val AFTER_VOWEL = listOf("x", "n", "z", "r", "s", "m", "k")
    private val AFTER_CONSONANT = listOf("", "", "y", "i", "o", "er", "ix", "os", "a", "ie")

    private fun cap(s: String) = if (s.isEmpty()) s else s[0].uppercaseChar() + s.substring(1)

    private fun pseudo(rng: Rng, flavour: String): String {
        val syl = flavours[if (rng.chance(0.25)) "gen" else flavour] ?: flavours["gen"] ?: return "Nova"
        val n = if (rng.chance(0.62)) 2 else 3
        val sb = StringBuilder()
        repeat(n) { sb.append(syl[(rng.next() * syl.size).toInt().coerceIn(0, syl.size - 1)]) }
        if (rng.chance(0.22)) sb.append("xsknrlz"[(rng.next() * 7).toInt().coerceIn(0, 6)])
        return cap(sb.toString().take(10))
    }

    private fun word(rng: Rng): String = words!!.pick(rng)

    private fun fromName(rng: Rng, first: String, last: String): String {
        val f = ascii(first).split(' ').firstOrNull { it.isNotBlank() }.orEmpty()
        val l = ascii(last).split(' ').lastOrNull { it.isNotBlank() }.orEmpty().replace("-", "")
        val r = rng.next()
        return when {
            l.length >= 4 && r < 0.3 -> l.take(rng.int(3, minOf(5, l.length))) + rng.pick(NAME_END)
            f.length >= 4 && r < 0.55 -> f.replace("-", "").take(rng.int(3, 4)) + rng.pick(NICK_END)
            // A given name or one syllable of it (Korean, Chinese and Vietnamese pros often play under it).
            f.isNotEmpty() && r < 0.75 -> if ('-' in f && rng.chance(0.5)) cap(rng.pick(f.split('-'))) else f.replace("-", "")
            f.isNotEmpty() && l.length >= 3 && r < 0.88 -> (f.take(1) + l.take(rng.int(2, 3))).lowercase()
            l.length >= 3 -> l
            else -> ""
        }
    }

    private fun style(rng: Rng, base: String): String {
        val r = rng.next()
        val h = base
        return when {
            r < 0.36 -> h
            r < 0.50 -> h.lowercase()
            r < 0.59 -> {
                val idx = h.indices.filter { h[it].lowercaseChar() in LEET && it > 0 }
                if (idx.isEmpty()) h else { val i = rng.pick(idx); h.substring(0, i) + LEET[h[i].lowercaseChar()] + h.substring(i + 1) }
            }
            r < 0.64 -> h + (if (rng.chance(0.6)) rng.int(1, 9).toString() else rng.int(10, 99).toString())
            r < 0.72 -> when (rng.int(0, 2)) {
                0 -> h.dropLast(1) + h.last().uppercaseChar()
                1 -> { val v = h.indices.filter { it > 0 && h[it] in "aeiouy" }; if (v.isEmpty()) h else { val i = rng.pick(v); h.substring(0, i) + h[i].uppercaseChar() + h.substring(i + 1) } }
                else -> if (h.length >= 3) h[0].lowercaseChar() + h[1].uppercaseChar().toString() + h.substring(2) else h
            }
            r < 0.76 -> if (h.length <= 9) h.uppercase() else h
            r < 0.79 -> if (h.last().isLetter()) h + h.last().toString().repeat(rng.int(1, 2)) else h
            r < 0.80 -> "$h-"
            r < 0.83 -> rng.pick(PREFIX) + cap(h)
            else -> h
        }
    }

    /** A new in-game name (unique in [used], lower case), or null when the bank is not loaded. */
    fun handle(rng: Rng, used: MutableSet<String>, nat: String, first: String, last: String, roots: List<String>): String? {
        if (!loaded || words == null) return null
        val flavour = cultFlavour[GameData.countries[nat]?.culture ?: ""] ?: "gen"
        repeat(50) {
            val r = rng.next()
            var h = when {
                r < 0.28 -> word(rng)
                r < 0.48 -> pseudo(rng, flavour)
                r < 0.60 -> fromName(rng, first, last).ifEmpty { word(rng) }
                // Two-word handles: "TheShy", "BrokenBlade", "DoubleLift".
                r < 0.70 -> when (rng.int(0, 9)) {
                    0, 1, 2 -> "The" + word(rng)
                    9 -> pseudo(rng, flavour) + word(rng)
                    else -> (adjectives?.pick(rng) ?: "Big") + word(rng)
                }
                r < 0.79 -> (if (rng.chance(0.5)) pseudo(rng, flavour) else word(rng)).take(rng.int(2, 3))
                r < 0.88 -> word(rng) + rng.pick(WORD_END)
                else -> rng.pick(roots)
            }
            h = ascii(style(rng, h)).replace(" ", "")
            if (h.length < 2) return@repeat
            if (h.length > 14) h = h.take(14)
            if (used.add(h.lowercase())) return if (h.lowercase() in Words.reserved) other(h, used, flavour) else h
        }
        return null
    }

    /** [name], with the first free number if it is [taken] (in lower case), but none that makes a word of the game: "Bo5" is a match of five. */
    fun numbered(name: String, taken: (String) -> Boolean): String {
        if (!taken(name.lowercase())) return name
        var k = 2
        while ("$name$k".lowercase().let { taken(it) || it in Words.reserved }) k++
        return "$name$k"
    }

    /**
     * [name], or, when it is [taken] (in lower case), what a player makes of a name that is gone: "Boomz", "iBoom", "Boom7". About one newcomer of the
     * amateur leagues in six is called like somebody the world already has. Never a word of the game; the first free number if nothing else is free.
     */
    fun variant(rng: Rng, name: String, taken: (String) -> Boolean): String {
        if (!taken(name.lowercase())) return name
        val last = name.last(); val loud = name.length > 1 && name.none { it.isLowerCase() }
        repeat(40) {
            val r = rng.next()
            val h = when {
                !last.isLetter() || r < 0.22 -> rng.pick(TAKEN_START) + cap(name)
                r < 0.84 -> {
                    val end = if (last.lowercaseChar() in "aeiouy") rng.pick(AFTER_VOWEL) else rng.pick(AFTER_CONSONANT).ifEmpty { if (name.length > 1 && name[name.length - 2].equals(last, true)) "y" else last.lowercase() }
                    name + if (loud) end.uppercase() else end
                }
                else -> name + rng.int(1, 99)
            }
            if (h.length <= 14 && h.lowercase().let { !taken(it) && it !in Words.reserved }) return h
        }
        return numbered(name, taken)
    }

    /** Another name in place of one that reads as a word of the game ([Words]): from a stream of its own, so the rest of the world stays. */
    private fun other(drawn: String, used: MutableSet<String>, flavour: String): String {
        val own = Rng.of("handle|$drawn|${used.size}")
        repeat(60) {
            val h = ascii(style(own, if (own.chance(0.5)) pseudo(own, flavour) else word(own) + own.pick(WORD_END))).replace(" ", "").take(14)
            if (h.length >= 3 && h.lowercase() !in Words.reserved && used.add(h.lowercase())) return h
        }
        return drawn
    }
}
