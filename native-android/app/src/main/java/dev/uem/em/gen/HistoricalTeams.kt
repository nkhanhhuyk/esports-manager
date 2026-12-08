package dev.uem.em.gen

import dev.uem.em.comp.Leagues
import dev.uem.em.core.Rng
import dev.uem.em.core.clamp
import dev.uem.em.data.DataSource
import dev.uem.em.data.GameData
import dev.uem.em.mgmt.Careers
import dev.uem.em.model.Org
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.math.roundToInt

/**
 * More of the real history's teams, each its own dormant team (no players, no league place) that a league expansion
 * can bring back:
 *  - a club's earlier names (renamed or sold teams: Samsung Galaxy, Longzhu Gaming, DAMWON Gaming, MAD Lions), from the
 *    names the past rosters record for each year; a name that only adds or drops a sponsor or a word such as "Esports"
 *    ("Cloud9" of "Cloud9 Kia", "DRX" of "KIWOOM DRX") stays the club's own;
 *  - teams the real players' career records name (five players or more) that no other list has: Jin Air Green Wings,
 *    Vici Gaming, H2k-Gaming and others; second teams (academies, "Rookies", "Prime") are left out.
 * Added after the rest of a new world, each from its own random stream, and once to older saves.
 */
object HistoricalTeams {
    private val GENERIC = setOf("esports", "esport", "gaming", "team", "club", "gg", "the", "gc", "e", "sports")
    private val SECOND = Regex("(?i)\\b(academy|academia|youth|junior|juniors|prodigies|rising|blue|white|next|young|progressive|challengers?|ii|2|b|rookies|potential|prime|pride|fighter|reserves?)\\b")

    private fun words(s: String) = Leagues.baseName(s).split(Regex("[\\s\\-_.!]+")).map { Careers.norm(it) }.filter { it.isNotEmpty() && it !in GENERIC }

    private fun JsonObject.str(k: String) = this[k]?.jsonPrimitive?.contentOrNull

    /** Adds the teams (for real-data worlds); returns how many were added. */
    fun add(w: World, src: DataSource): Int {
        if (w.fictional) return 0
        val titles = w.titles.toSet()
        val pr = runCatching { Json.parseToJsonElement(src.read("pastRosters.json")).jsonObject["teams"]!!.jsonObject }.getOrNull() ?: return 0
        val careersRoot = runCatching { Json.parseToJsonElement(src.read("careers.json")).jsonObject }.getOrNull()
        val careers = careersRoot?.get("careers")?.jsonObject
        val asOf = careersRoot?.str("as_of")?.take(4)?.toIntOrNull() ?: 2026
        // Every name a team of this world has (or had) in each game, as words.
        val names = HashMap<String, MutableList<List<String>>>()
        val normNames = HashMap<String, HashSet<String>>()
        fun known(title: String, name: String) {
            names.getOrPut(title) { ArrayList() }.add(words(name))
            normNames.getOrPut(title) { HashSet() }.add(Careers.norm(Leagues.baseName(name)))
        }
        for (t in w.teams) known(t.titleId, t.name)
        // Real players' flags, by game and handle (for a team's home country).
        val flag = HashMap<String, String>()
        for (p in w.players) if (p.real) flag.putIfAbsent("${p.titleId}|${Careers.norm(p.handle)}", p.nat)
        var added = 0

        fun create(title: String, name: String, country: String, years: IntRange?, note: String, home: String? = null) {
            val t = Catalogue.get(title)
            val rng = Rng.of("histteam|$title|${Careers.norm(name)}")
            val region = home ?: GameData.countries[country]?.region ?: "NA"
            val org = Org(w.orgs.size, name.replace(Regex("\\s*\\([^)]*\\)"), "").trim().ifEmpty { name }, short(name), country, region,
                rep = clamp(rng.normal(28.0, 8.0), 10.0, 55.0).roundToInt().toDouble())
            org.real = true
            w.orgs.add(org)
            val team = Team(w.teams.size, org.id, title, name, short(name), region, style = rng.pick(t.styles), elo = 1450.0, real = true, active = false,
                dataNote = note + (years?.let { if (it.first == it.last) " (${it.first})" else " (${it.first}–${it.last})" } ?: "") + "; no league place now, so no players")
            w.teams.add(team)
            org.teams.add(team.id)
            known(title, name)
            added++
        }

        // 1. Earlier names of the past rosters' clubs.
        for (key in pr.keys.sorted()) {
            val title = key.substringBefore('|')
            if (title !in titles) continue
            val o = pr[key]!!.jsonObject
            val current = o.str("n") ?: continue
            val cw = words(current)
            val parent = w.teams.firstOrNull { it.titleId == title && Careers.norm(it.name) == Careers.norm(current) }
            val byAlias = LinkedHashMap<String, Pair<String, MutableList<Int>>>()
            val flags = HashMap<String, Int>()
            for ((ys, yv) in o["y"]?.jsonObject ?: continue) {
                val y = ys.toIntOrNull() ?: continue
                val yo = yv.jsonObject
                for (a in yo["as"]?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull } ?: continue) {
                    if (Careers.norm(a) == Careers.norm(current)) continue
                    byAlias.getOrPut(Careers.norm(a)) { a to ArrayList() }.second.add(y)
                }
                for (e in yo["p"]?.jsonArray ?: continue) e.jsonArray.getOrNull(2)?.jsonPrimitive?.contentOrNull?.uppercase()?.takeIf { GameData.countries.containsKey(it) }?.let { flags[it] = (flags[it] ?: 0) + 1 }
            }
            for ((an, v) in byAlias) {
                val (alias, years) = v
                val aw = words(alias)
                // The same name with a sponsor or a word dropped ("DRX" of "KIWOOM DRX"), a second team, or a name taken.
                if (aw.isEmpty() || cw.containsAll(aw) || SECOND.containsMatchIn(Leagues.baseName(alias)) || an in (normNames[title] ?: emptySet<String>()) ||
                    names[title].orEmpty().any { it == aw }) continue
                val country = parent?.let { w.orgs[it.orgId].country } ?: flags.entries.sortedWith(compareBy({ -it.value }, { it.key })).firstOrNull()?.key ?: continue
                create(title, alias, country, years.min()..years.max(), "Historical team: the club's name before it became ${parent?.name ?: current}, a separate team in this game; real rosters of those years", parent?.region)
            }
        }

        // 2. Teams of the career records that no other list has.
        if (careers != null) {
            class Agg { val players = HashSet<String>(); var y0 = 9999; var y1 = 0; val flags = HashMap<String, Int>() }
            val agg = LinkedHashMap<String, Pair<String, Agg>>()
            for (key in careers.keys.sorted()) {
                val title = key.substringBefore('|')
                if (title !in titles) continue
                val h = key.substringAfter('|')
                val playing = setOf("", "sub") + Catalogue.get(title).roles.map { it.id }
                for (e in careers[key]!!.jsonArray) {
                    val a = e.jsonArray
                    val team = a.getOrNull(0)?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() } ?: continue
                    if ((a.getOrNull(3)?.jsonPrimitive?.contentOrNull ?: "") !in playing) continue
                    val g = agg.getOrPut("$title|${Careers.norm(team)}") { team to Agg() }.second
                    g.players.add(h)
                    a.getOrNull(1)?.jsonPrimitive?.contentOrNull?.take(4)?.toIntOrNull()?.let { g.y0 = minOf(g.y0, it); g.y1 = maxOf(g.y1, it) }
                    val to = a.getOrNull(2)?.jsonPrimitive?.contentOrNull ?: ""
                    // A spell without an end still runs at the records' date.
                    (to.take(4).toIntOrNull() ?: if (to.isEmpty() && g.y0 < 9999) asOf else null)?.let { g.y1 = maxOf(g.y1, it) }
                    flag["$title|$h"]?.let { g.flags[it] = (g.flags[it] ?: 0) + 1 }
                }
            }
            for ((k, v) in agg) {
                val (name, g) = v
                val title = k.substringBefore('|')
                if (g.players.size < 5 || name.contains("Riot Games", true)) continue
                val nw = words(name)
                if (nw.isEmpty() || SECOND.containsMatchIn(Leagues.baseName(name)) || k.substringAfter('|') in (normNames[title] ?: emptySet<String>()) ||
                    Careers.norm(Leagues.baseName(name)) in (normNames[title] ?: emptySet<String>())) continue
                // A known club's second side ("Flamengo Los Grandes"), or the same name with a word more or less.
                if (names[title].orEmpty().any { it.isNotEmpty() && (it == nw || (nw.size > it.size && nw.take(it.size) == it) || nw.containsAll(it) && it.size >= nw.size - 1 || it.containsAll(nw)) }) continue
                val country = g.flags.entries.sortedWith(compareBy({ -it.value }, { it.key })).firstOrNull()?.key ?: continue
                create(title, name, country, if (g.y1 >= g.y0) g.y0..g.y1 else null, "Real team from the players' career records")
            }
        }
        return added
    }

    private fun short(name: String) = Leagues.baseName(name).split(Regex("\\s+")).filter { it.isNotBlank() }.let { ws ->
        if (ws.size >= 2) ws.joinToString("") { it.take(1) }.take(5) else ws.firstOrNull().orEmpty().take(6)
    }.uppercase().ifEmpty { "HIST" }
}
