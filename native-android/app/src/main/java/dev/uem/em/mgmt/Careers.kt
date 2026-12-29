package dev.uem.em.mgmt

import dev.uem.em.gen.PastTeams
import dev.uem.em.data.DataSource
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.text.Normalizer

/**
 * Real career movements from before the save (careers.json): every team spell of the real players and
 * coaches, with months and roles where the wikis record them (League of Legends: Leaguepedia), otherwise
 * a team and the years the snapshot saw them there (current roster, last team, title rosters).
 * Read once, on first use.
 */
object Careers {
    class Spell(val team: String, val from: String, val to: String, val role: String, val source: String) {
        /** "Feb 2013 – Nov 2013", "2018 – 2020", "Dec 2019 – now"; with [until] ("2026-11") a stay without an end goes up to that month. */
        fun period(until: String = ""): String {
            val a = d(from)
            val b = if (to.isNotEmpty()) d(to) else if (source != "wiki") "" else if (until.isEmpty()) "now" else if (from < until) d(until) else ""
            return when {
                a.isEmpty() -> b
                b.isEmpty() || a == b -> a
                else -> "$a – $b"
            }
        }
        private fun d(s: String) = if (s.length >= 7) MONTHS.getOrElse(s.substring(5, 7).toInt() - 1) { "" } + " " + s.substring(0, 4) else s
        val exact get() = source == "wiki"
        /** "Nov 2020": when this stay began, if it had not ended when the records were read. */
        val since get() = if (exact && to.isEmpty() && !isStaff) d(from).ifEmpty { null } else null
        val isStaff get() = role in STAFF
    }

    private val MONTHS = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    private val STAFF = setOf("head-coach", "coach", "assistant", "strategic-coach", "analyst", "positional-coach", "manager", "owner", "performance")

    @Volatile private var src: DataSource? = null
    @Volatile private var map: Map<String, List<Spell>>? = null
    var sources: Map<String, String> = emptyMap(); private set

    fun init(s: DataSource) { src = s; map = null; byTeam = null }

    /** As the data script writes keys: accents dropped, lower case, letters and digits only. */
    fun norm(h: String): String = Normalizer.normalize(h, Normalizer.Form.NFKD).lowercase().filter { it in 'a'..'z' || it in '0'..'9' }

    /** What a wiki puts behind a club's name to tell it from another one: "LYON (2024 American Team)", "Evil Geniuses.NA". */
    private val NOTE = Regex(" \\([^)]*\\)|\\.(NA|EU|CIS|CN|OCE)$")

    /** By game: the clubs whose names in the records carry such a note, and what people call them. */
    @Volatile private var names: Map<String, Map<String, String>> = emptyMap()

    /**
     * What people call the clubs of a game ([names]: how many spells the records have with each). A past team goes by its name in the game,
     * a club of today by its own. The note stays where the records know another club by the same name, or where only one person was with it.
     */
    internal fun plain(titleId: String, names: Map<String, Int>): Map<String, String> {
        val out = HashMap<String, String>()
        val open = ArrayList<String>()
        for (n in names.keys) if (NOTE.containsMatchIn(n)) {
            val bare = n.replace(NOTE, ""); val club = PastTeams.clubOf(titleId, n)
            when {
                PastTeams.find(titleId, n) != null -> out[n] = PastTeams.find(titleId, n)!!.name
                !club.isNullOrEmpty() -> out[n] = if (norm(bare) in norm(club)) bare else club
                else -> open.add(n)
            }
        }
        for ((bare, list) in open.sorted().groupBy { it.replace(NOTE, "") }) {
            val most = list.maxBy { names.getValue(it) }; val n = names.getValue(most)
            if (n > 1 && n > 5 * (names[bare] ?: 0)) out[most] = bare
        }
        return out
    }

    /** A club of the real records (honours, a coach's titles) by the name people use; [ofTeam] and the spells have it already. */
    fun called(titleId: String, name: String): String =
        if (!NOTE.containsMatchIn(name)) name else names[titleId]?.get(name) ?: plain(titleId, mapOf(name to 1))[name] ?: name

    private fun load(): Map<String, List<Spell>> {
        map?.let { return it }
        synchronized(this) {
            map?.let { return it }
            val text = runCatching { src?.read("careers.json") }.getOrNull()
            val out = HashMap<String, List<Spell>>()
            if (text != null) runCatching {
                val root = Json.parseToJsonElement(text).jsonObject
                sources = root["sources"]?.jsonObject?.mapValues { it.value.jsonPrimitive.content } ?: emptyMap()
                root["as_of"]?.jsonPrimitive?.content?.take(4)?.toIntOrNull()?.let { asOfYear = it }
                // Teams, dates, roles and sources come back thousands of times: one string each.
                val one = HashMap<String, String>()
                val people = root["careers"]!!.jsonObject
                val clubs = HashMap<String, HashMap<String, Int>>()
                for ((k, v) in people) { val here = clubs.getOrPut(k.substringBefore('|')) { HashMap() }; for (e in v.jsonArray) here.merge(e.jsonArray[0].jsonPrimitive.content, 1, Int::plus) }
                names = clubs.mapValues { (title, n) -> plain(title, n) }
                for ((k, v) in people) { val said = names.getValue(k.substringBefore('|')); out[k] = v.jsonArray.map { e ->
                    val a = e.jsonArray
                    fun s(i: Int) = a.getOrNull(i)?.jsonPrimitive?.content?.takeIf { it != "null" }?.let { x -> one.getOrPut(x) { x } } ?: ""
                    Spell(s(0).let { said[it] ?: it }, s(1), s(2), s(3), s(4))
                } }
            }
            map = out
            return out
        }
    }

    @Volatile private var byTeam: Map<String, List<Pair<String, Spell>>>? = null
    /** The year the career records run to (a spell without an end is still going then). */
    var asOfYear: Int = 2026; private set

    /** Everyone's spells with a team, by game and team name: (normalised handle, spell). Built on first use. */
    fun ofTeam(titleId: String, team: String): List<Pair<String, Spell>> {
        val m = byTeam ?: synchronized(this) {
            byTeam ?: HashMap<String, MutableList<Pair<String, Spell>>>().also { out ->
                for ((k, v) in load()) { val t = k.substringBefore('|'); val h = k.substringAfter('|'); for (s in v) out.getOrPut("$t|${norm(s.team)}") { ArrayList() }.add(h to s) }
                byTeam = out
            }
        }
        return m["$titleId|${norm(called(titleId, team))}"] ?: emptyList()
    }

    /** A real person's spells before the save, oldest first (empty for fictional people). */
    fun of(titleId: String, handle: String): List<Spell> = if (handle.isBlank()) emptyList() else load()["$titleId|${norm(handle)}"] ?: emptyList()

    fun sourceNote(spells: List<Spell>): String = when {
        spells.isEmpty() -> ""
        spells.all { it.exact } -> "Leaguepedia roster records (months and roles)."
        spells.any { it.exact } -> "Leaguepedia roster records and the real-data snapshot."
        else -> "From the real-data snapshot: the teams this person was seen with (current roster, last team, title rosters), by year — not a complete record."
    }
}
