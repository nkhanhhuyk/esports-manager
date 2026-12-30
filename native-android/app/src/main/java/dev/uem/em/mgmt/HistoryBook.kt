package dev.uem.em.mgmt

import dev.uem.em.data.DataSource
import dev.uem.em.gen.PastTeams
import dev.uem.em.model.Player
import dev.uem.em.model.World
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Real esports history from before the save begins (honours.json): every top-tier League of Legends
 * event since 2011 with its champion, runner-up and their players (Leaguepedia), CS Majors, The
 * International, VCT Masters / Champions and HLTV players of the year (compiled). Players are matched
 * by game and handle, so a real player's past titles count toward legacy, the GOAT ranking and the
 * Hall of Fame — legends who retired before the save are inducted on their real careers.
 */
object HistoryBook {
    class Event(val titleId: String, val name: String, val year: Int, val league: String, val tier: String, val prestige: Double,
                val winner: String, val runnerUp: String, val winners: List<String>, val runners: List<String>, val source: String,
                /** MVP of the final (Leaguepedia, where recorded), else empty. */
                val finalsMvp: String = "") {
        val qualifier: Boolean = qualifier(name)
    }

    private val QUALIFIERS = Regex("(?i)\\b(?:play-?in|qualifier|promotion)\\b")
    /** A play-in, a qualifier or a promotion tournament: its winner earned a place in an event, not a title (as in the game itself). */
    fun qualifier(event: String): Boolean = QUALIFIERS.containsMatchIn(event)

    class Award(val titleId: String, val year: Int, val name: String, val player: String, val source: String)
    /** One past honour of a player: a title won (or a final reached) or an award; [ev] is the event of a title or final. */
    class Past(val year: Int, val titleId: String, val label: String, val team: String, val pts: Double, val trophy: Boolean, val final: Boolean, val ev: Event? = null)
    /** A real-history player (key "title|handle"), with the handle as written in the record. */
    class Legend(val titleId: String, val handle: String, val honours: List<Past>) {
        val points get() = honours.sumOf { it.pts }
        val titles get() = honours.count { it.trophy }
        val firstYear get() = honours.minOfOrNull { it.year } ?: 0
        val lastYear get() = honours.maxOfOrNull { it.year } ?: 0
    }

    var events: List<Event> = emptyList(); private set
    var awards: List<Award> = emptyList(); private set
    var coverage = ""; private set
    var sources: Map<String, String> = emptyMap(); private set
    private var byKey: Map<String, Legend> = emptyMap()

    /** A name as the records are looked up by it: small letters and digits, without accents ("LEVIATÁN" and "Leviatan" are one club). */
    fun norm(h: String): String = (if (h.all { it.code < 128 }) h else java.text.Normalizer.normalize(h, java.text.Normalizer.Form.NFKD)).lowercase().filter { it.isLetterOrDigit() }
    private fun key(titleId: String, handle: String) = "$titleId|${norm(handle)}"

    /** Points as the game scores its own honours: world titles most, then internationals, then leagues. A lost final counts 30%. */
    fun points(tier: String, prestige: Double, won: Boolean): Double {
        val win = when (tier) { "worlds" -> 12.0; "international" -> 5.0 + 4.0 * prestige; "league" -> 2.0 + 2.0 * prestige; else -> 1.5 }
        return if (won) win else win * 0.3
    }

    private fun coverageFactor(source: String) = if (source == "compiled") 2.0 else 1.0

    @Volatile private var read = false

    @Synchronized
    fun init(src: DataSource) {
        if (read) return
        val text = runCatching { src.read("honours.json") }.getOrNull() ?: return
        val root = Json.parseToJsonElement(text).jsonObject
        fun s(o: kotlinx.serialization.json.JsonObject, k: String) = o[k]?.jsonPrimitive?.content ?: ""
        events = root["events"]!!.jsonArray.map { e ->
            val o = e.jsonObject
            Event(s(o, "t"), s(o, "n"), o["y"]!!.jsonPrimitive.int, s(o, "lg"), s(o, "tier"), o["pr"]?.jsonPrimitive?.content?.toDoubleOrNull() ?: 1.0,
                s(o, "w"), s(o, "r"), o["wp"]?.jsonArray?.map { it.jsonPrimitive.content } ?: emptyList(), o["rp"]?.jsonArray?.map { it.jsonPrimitive.content } ?: emptyList(), s(o, "src"), s(o, "fm"))
        }
        awards = root["awards"]?.jsonArray?.map { a -> val o = a.jsonObject; Award(s(o, "t"), o["y"]!!.jsonPrimitive.int, s(o, "n"), s(o, "p"), s(o, "src")) } ?: emptyList()
        coverage = root["coverage"]?.jsonPrimitive?.content ?: ""
        sources = root["sources"]?.jsonObject?.mapValues { it.value.jsonPrimitive.content } ?: emptyMap()
        val acc = LinkedHashMap<String, Pair<String, ArrayList<Past>>>()
        fun add(t: String, h: String, p: Past) { acc.getOrPut(key(t, h)) { h to ArrayList() }.second.add(p) }
        for (e in events) {
            // Games where only the biggest events are recorded (CS Majors, TI, VCT internationals) count them double,
            // so a career there compares with a League of Legends career that also lists every league title.
            val k = coverageFactor(e.source)
            val tier = if (e.qualifier) "cup" else e.tier
            for (h in e.winners) add(e.titleId, h, Past(e.year, e.titleId, if (e.qualifier) "${e.name} (winner)" else e.name, e.winner, points(tier, e.prestige, true) * k, !e.qualifier, true, e))
            for (h in e.runners) add(e.titleId, h, Past(e.year, e.titleId, "${e.name} (runner-up)", e.runnerUp, points(tier, e.prestige, false) * k, false, true, e))
        }
        for (a in awards) add(a.titleId, a.player, Past(a.year, a.titleId, "${a.name} ${a.year}", "", 6.0 * coverageFactor(a.source), false, false))
        byKey = acc.entries.associate { (k, v) -> k to Legend(k.substringBefore('|'), v.first, v.second.sortedByDescending { it.year }) }
        read = true
    }

    /** A player's real honours from before the save (empty for generated players and other games). */
    fun of(w: World, p: Player): List<Past> = if (w.fictional || !p.real) emptyList() else byKey[key(GameChanges.home(p), p.handle)]?.honours ?: emptyList()

    /** The real players of a game's history in this world, by the handle as [norm] writes it (also those who play another game now). */
    fun people(w: World, titleId: String): Map<String, Player> = w.players.filter { it.real && GameChanges.home(it) == titleId }.associateBy { norm(it.handle) }

    fun legend(titleId: String, handle: String): Legend? = byKey[key(titleId, handle)]

    /** Real-history players with no player in this world (retired before the save, or not in the database). */
    fun absent(w: World, titleId: String?): List<Legend> {
        val present = HashSet<String>()
        for (p in w.players) present.add(key(GameChanges.home(p), p.handle))
        return byKey.filter { (k, l) -> k !in present && (titleId == null || l.titleId == titleId) }.values.toList()
    }

    /** Champions of the real past (newest first) for a game, or all games. */
    fun champions(titleId: String?): List<Event> = events.filter { titleId == null || it.titleId == titleId }.sortedWith(compareByDescending<Event> { it.year }.thenBy { tierRank(it.tier) }.thenBy { it.name })

    fun tierRank(tier: String) = when (tier) { "worlds" -> 0; "international" -> 1; "league" -> 2; else -> 3 }

    /** A league's earlier names as the records write them (first word of the event name). */
    private val ALIAS = mapOf("LCK" to setOf("LCK", "CHAMPIONS"), "LEC" to setOf("LEC", "EU"), "LCS" to setOf("LCS", "NA", "LTA"), "LCP" to setOf("LCP", "PCS", "LMS"),
        "CBLOL" to setOf("CBLOL", "BRAZILIAN"))

    /** A league's region in event names, with the circuits before it (VALORANT 2021-2022 Challengers by country or region). */
    private val REGION_WORDS = mapOf(
        "AMERICAS" to setOf("AMERICAS", "NORTH AMERICA", "BRAZIL", "LATAM", "LATIN AMERICA"),
        "EMEA" to setOf("EMEA", "EUROPE", "TURKEY", "CIS", "MENA"),
        "PACIFIC" to setOf("PACIFIC", "KOREA", "JAPAN", "SOUTHEAST ASIA", "SOUTH ASIA", "OCEANIA", "APAC"),
        "CHINA" to setOf("CHINA", "EAST ASIA"),
        "ID" to setOf("INDONESIA", "MPL ID"), "PH" to setOf("PHILIPPINES", "MPL PH"), "MY" to setOf("MALAYSIA", "MPL MY"),
    )

    /** Real editions of a competition before the save: its league's titles, the same international event, the world championship. */
    fun forComp(c: dev.uem.em.model.Competition, leagueShort: String?): List<Event> {
        val evs = events.filter { it.titleId == c.titleId && it.winner.isNotBlank() && !it.qualifier }
        fun first(e: Event) = e.name.split(' ').first().uppercase()
        return when (c.tier) {
            dev.uem.em.model.CompTier.WORLDS -> evs.filter { it.tier == "worlds" }
            dev.uem.em.model.CompTier.INTERNATIONAL -> {
                val n = c.name.lowercase(); val sh = c.short.lowercase()
                val keys = when {
                    sh.startsWith("msi") || n.contains("mid-season invitational") -> setOf("MSI")
                    sh.startsWith("fst") || n.contains("first stand") -> setOf("FIRST")
                    n.startsWith("esports world cup") -> setOf("ESPORTS")
                    n.contains("masters") -> setOf("MASTERS", "LOCK//IN")
                    else -> emptySet()
                }
                evs.filter { it.tier == "international" && first(it) in keys }
            }
            dev.uem.em.model.CompTier.LEAGUE -> {
                val words = (leagueShort ?: c.short).split(' ').filter { it.isNotBlank() }
                if (c.titleId != "lol" && words.size >= 2) {
                    // VCT Americas, MPL ID...: the region's events, its earlier circuits included (Challengers North America...).
                    val keys = REGION_WORDS[words.last().uppercase()] ?: setOf(words.last().uppercase())
                    evs.filter { e -> e.tier == "league" && keys.any { k -> "${e.league} ${e.name}".uppercase().contains(k) } }
                } else {
                    val key = words.firstOrNull()?.uppercase() ?: ""
                    val keys = ALIAS[key] ?: setOf(key)
                    evs.filter { it.tier == "league" && first(it) in keys }
                }
            }
            else -> emptyList()
        }.sortedWith(compareByDescending<Event> { it.year }.thenByDescending { it.name })
    }

    /** Real editions of a country's open cup that has a real name ("KeSPA Cup", "Demacia Cup"), newest first. */
    fun forCup(titleId: String, name: String): List<Event> = events.filter { it.titleId == titleId && it.tier == "cup" && it.league == name && it.winner.isNotBlank() && !it.qualifier }
        .sortedByDescending { playedIn(it) }

    /** The year an event was played in: a cup of December counts for the next season in the records ("KeSPA Cup 2025", season 2026). */
    fun playedIn(e: Event): Int = if ("${e.year - 1}" in e.name && "${e.year}" !in e.name) e.year - 1 else e.year

    /** A club's earlier names in the records (renamed and merged organisations). */
    private val TEAM_ALIAS = mapOf("t1" to listOf("sktelecomt1", "skt1"), "geng" to listOf("samsunggalaxy", "samsungwhite", "samsungblue", "ksv"), "dpluskia" to listOf("damwongaming", "dwgkia", "damwon"),
        "drx" to listOf("kingzonedragonx", "dragonx"), "beijingjdgesports" to listOf("jdgaming"), "kiwoomdrx" to listOf("drx", "kingzonedragonx", "dragonx"))

    /** Match keys for a club's names (normalised, with its earlier names in the records). */
    fun teamKeys(names: List<String>): Set<String> {
        val keys = names.map { norm(it) }.filter { it.length >= 2 }.toMutableSet()
        for (k in keys.toList()) TEAM_ALIAS[k]?.let { keys.addAll(it) }
        return keys
    }

    /** Whether a team name in the records is one of the clubs behind [keys] (same name, or one containing the other). */
    fun teamMatch(keys: Set<String>, x: String): Boolean {
        val n = norm(x)
        if (n.isEmpty()) return false
        return keys.any { k -> n == k || (k.length >= 4 && n.length >= 4 && (n.contains(k) || k.contains(n))) }
    }

    /**
     * A real team's titles (true) and lost finals (false) before the save, by its names. [exact]: only records under one of
     * these very names (a second team, whose name holds its first team's: "Gen.G Global Academy", "Vitality.Bee"). What a
     * past team won is on its own page, not on the club's it became (SK Telecom T1's titles, not T1's).
     */
    fun forTeam(titleId: String, names: List<String>, exact: Boolean = false): List<Pair<Event, Boolean>> {
        val own = names.firstOrNull()?.let { PastTeams.find(titleId, it) }
        val keys = if (exact) names.map { norm(it) }.toSet() else teamKeys(names)
        fun match(x: String): Boolean {
            val past = PastTeams.behind(titleId, x)
            if (own != null || past != null) return past === own
            if (exact) return norm(x) in keys
            return teamMatch(keys, x) || PastTeams.clubOf(titleId, x)?.let { it.isNotEmpty() && norm(it) in keys } == true
        }
        return events.filter { it.titleId == titleId && !it.qualifier }.flatMap { e -> listOfNotNull(if (match(e.winner)) e to true else null, if (e.runnerUp.isNotBlank() && match(e.runnerUp)) e to false else null) }
            .sortedWith(compareByDescending<Pair<Event, Boolean>> { playedIn(it.first) }.thenBy { tierRank(it.first.tier) })
    }

    /** The recorded event of this name in this game and year (coaches' real titles name their events), or null. */
    fun eventNamed(titleId: String, year: Int, name: String): Event? =
        events.firstOrNull { it.titleId == titleId && it.year == year && it.name == name } ?: events.firstOrNull { it.titleId == titleId && it.name == name }
}
