package dev.uem.em.mgmt

import dev.uem.em.core.Dates
import dev.uem.em.data.DataSource
import dev.uem.em.data.JsonShelf
import dev.uem.em.gen.PastTeams
import dev.uem.em.model.Transfer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Real rosters from before the save (pastRosters.json), by year, for the teams of the real-data snapshot:
 * League of Legends from Games of Legends season pages and Leaguepedia tenures, Dota 2 from OpenDota pro
 * matches, VALORANT from vlr.gg transactions, CS2 from Valve Regional Standings and Major rosters, MLBB
 * from the MPL sites, Wild Rift from the 2021 wiki. Read once, on first use.
 */
object PastRosters {
    /** One person in one year: position or staff role, flag, months when known, and where it comes from. */
    class Entry(val handle: String, val role: String, val nat: String, val from: String, val to: String, val sources: List<Int>) {
        /** "Mar – Nov", "from Mar", "until Nov" or "" (the whole year, or months unknown). */
        fun months(): String {
            fun m(s: String) = if (s.length >= 7) MONTHS.getOrElse(s.substring(5, 7).toInt() - 1) { "" } else ""
            val a = m(from); val b = m(to)
            return when {
                a.isNotEmpty() && b.isNotEmpty() -> if (a == b) a else "$a – $b"
                a.isNotEmpty() -> "from $a"
                b.isNotEmpty() -> "until $b"
                else -> ""
            }
        }
    }
    class Year(val year: Int, val players: List<Entry>, val staff: List<Entry>, val names: List<String>)

    private val MONTHS = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

    @Volatile private var src: DataSource? = null
    @Volatile private var root: JsonShelf? = null
    var sources: List<String> = emptyList(); private set

    fun init(s: DataSource) { src = s; root = null; aliases = null }

    @Volatile private var aliases: Map<String, List<String>>? = null

    /** A club's earlier names ("lol|samsunggalaxy") → the past rosters' keys of the clubs that played under them. */
    private fun aliasIndex(): Map<String, List<String>> { teams(); return aliases.orEmpty() }

    private fun index(teams: JsonObject): Map<String, List<String>> {
        val out = HashMap<String, MutableList<String>>()
        for ((k, v) in teams) {
            val title = k.substringBefore('|')
            val n = Careers.norm(v.jsonObject["n"]?.jsonPrimitive?.content ?: "")
            for ((_, y) in v.jsonObject["y"]?.jsonObject ?: continue) for (a in y.jsonObject["as"]?.jsonArray ?: continue) {
                val an = Careers.norm(a.jsonPrimitive.content)
                if (an != n) out.getOrPut("$title|$an") { ArrayList(1) }.let { if (k !in it) it.add(k) }
            }
        }
        return out
    }

    /** The file by team, as text ([JsonShelf]: the parsed file would stay in memory at 11 MB). */
    private fun teams(): JsonShelf {
        root?.let { return it }
        synchronized(this) {
            root?.let { return it }
            val text = runCatching { src?.read("pastRosters.json") }.getOrNull()
            val r = text?.let { t -> runCatching { Json.parseToJsonElement(t).jsonObject }.getOrNull() }
            sources = r?.get("sources")?.jsonArray?.map { it.jsonPrimitive.content } ?: emptyList()
            val all = r?.get("teams")?.jsonObject ?: JsonObject(emptyMap())
            aliases = index(all)
            val out = JsonShelf(all)
            root = out
            return out
        }
    }

    /**
     * The real rosters of a team (by its name in the snapshot), newest year first; empty when none are known. A club's
     * earlier name that is a team of its own in this game (see gen.PastTeams) has the years it played under that name, and
     * the club only the others: SK Telecom T1 2013 to 2019, T1 from 2020. A team only the career records name has its
     * players by year from them.
     */
    fun of(titleId: String, teamName: String): List<Year> {
        val own = PastTeams.find(titleId, teamName)
        for (name in listOfNotNull(teamName, own?.record).distinct()) {
            val key = "$titleId|${Careers.norm(name)}"
            teams()[key]?.let { o -> return years(o, null).filterNot { y -> elsewhere(titleId, y, own) } }
            aliasIndex()[key]?.let { keys -> return keys.flatMap { k -> years(teams()[k]!!, Careers.norm(name)) }.sortedByDescending { it.year } }
        }
        return fromCareers(titleId, own?.record ?: teamName)
    }

    /** Whether a club played the whole year under names that are teams of their own in this game. */
    private fun elsewhere(titleId: String, y: Year, own: PastTeams.Entry?) =
        y.names.isNotEmpty() && y.names.all { n -> PastTeams.behind(titleId, n).let { it != null && it !== own } }

    /** What a team was called before, or became: teams of their own in this game with the years of the change ("SK Telecom T1", 2013 to 2019). */
    class Kin(val name: String, val from: Int, val to: Int)

    /** The past teams a club played as before, newest first. */
    fun earlier(titleId: String, teamName: String): List<Kin> {
        val own = PastTeams.find(titleId, teamName)
        val o = teams()["$titleId|${Careers.norm(own?.record ?: teamName)}"] ?: return emptyList()
        val by = LinkedHashMap<PastTeams.Entry, MutableList<Int>>()
        for (y in years(o, null)) for (n in y.names) PastTeams.behind(titleId, n)?.takeIf { it !== own }?.let { by.getOrPut(it) { ArrayList() }.add(y.year) }
        return by.map { (e, ys) -> Kin(e.name, ys.min(), ys.max()) }
    }

    /** The club a past team became, or null. */
    fun later(titleId: String, teamName: String): Kin? {
        val own = PastTeams.find(titleId, teamName) ?: return null
        val index = aliasIndex()
        val k = listOf(own.record, own.name).firstNotNullOfOrNull { index["$titleId|${Careers.norm(it)}"]?.firstOrNull() } ?: return null
        val o = teams()[k]!!
        val name = o["n"]?.jsonPrimitive?.content ?: return null
        if (PastTeams.find(titleId, name) === own) return null
        val ys = years(o, null).filter { y -> y.names.any { PastTeams.behind(titleId, it) === own } }.map { it.year }
        return if (ys.isEmpty()) null else Kin(PastTeams.find(titleId, name)?.name ?: name.trim(), ys.min(), ys.max())
    }

    private fun years(t: JsonObject, alias: String?): List<Year> {
        val ys = t["y"]?.jsonObject ?: return emptyList()
        fun entries(o: JsonObject, k: String) = o[k]?.jsonArray?.map { e ->
            val a = e.jsonArray
            fun s(i: Int) = a.getOrNull(i)?.jsonPrimitive?.content ?: ""
            Entry(s(0), s(1), s(2), s(3), s(4), a.getOrNull(5)?.jsonArray?.map { it.jsonPrimitive.content.toInt() } ?: emptyList())
        } ?: emptyList()
        return ys.entries.mapNotNull { (y, v) ->
            val o = v.jsonObject
            val names = o["as"]?.jsonArray?.map { n -> n.jsonPrimitive.content } ?: emptyList()
            if (alias != null && names.none { Careers.norm(it) == alias }) null
            else y.toIntOrNull()?.let { Year(it, entries(o, "p"), entries(o, "s"), names) }
        }.sortedByDescending { it.year }
    }

    /** Players and staff by year from the career records' spells with the team (handles as the records key them). */
    private fun fromCareers(titleId: String, teamName: String): List<Year> {
        val spells = Careers.ofTeam(titleId, teamName)
        if (spells.isEmpty()) return emptyList()
        val byYear = java.util.TreeMap<Int, Pair<MutableList<Entry>, MutableList<Entry>>>()
        for ((h, s) in spells) {
            val y0 = s.from.take(4).toIntOrNull() ?: continue
            val y1 = (s.to.take(4).toIntOrNull() ?: if (s.to.isEmpty()) maxOf(y0, Careers.asOfYear) else y0).coerceIn(y0, y0 + 15)
            for (y in y0..y1) {
                val slot = byYear.getOrPut(y) { ArrayList<Entry>() to ArrayList() }
                val e = Entry(h, s.role, "", if (y == y0) s.from else "", if (y == y1) s.to else "", emptyList())
                (if (s.isStaff) slot.second else slot.first).let { l -> if (l.none { it.handle == h }) l.add(e) }
            }
        }
        return byYear.entries.map { (y, v) -> Year(y, v.first, v.second, listOf(teamName)) }.sortedByDescending { it.year }
    }

    /**
     * Who left a club in a season of the career: before it began (contracts that ended at New Year, moves of the winter window) and during
     * it. [stay]: on the roster now, or at the season's end; [games]: how many each player played for the club that season.
     */
    fun left(out: List<Transfer>, stay: Collection<Int>, games: Map<Int, Int>, season: Int): Pair<List<Int>, List<Int>> {
        val (before, during) = out.filter { it.playerId !in stay }.partition { it.day <= Dates.day(season, 2, 15) && (games[it.playerId] ?: 0) == 0 }
        val late = during.map { it.playerId }.distinct()
        return before.map { it.playerId }.distinct().filter { it !in late } to late
    }

    fun sourceName(i: Int): String { teams(); return sources.getOrElse(i) { "" } }

    /** Staff roles as the data names them. */
    fun staffLabel(role: String): String = when (role) {
        "head-coach" -> "head coach"; "assistant", "assistant-coach" -> "assistant coach"; "strategic-coach" -> "draft coach"
        "positional-coach" -> "positional coach"; "performance" -> "performance coach"; "" -> "staff"; else -> role.replace('-', ' ')
    }
}
