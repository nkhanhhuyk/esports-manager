package dev.uem.em.mgmt

import dev.uem.em.core.Dates
import dev.uem.em.core.counted
import dev.uem.em.game.BoxStore
import dev.uem.em.model.CompTier
import dev.uem.em.model.Competition
import dev.uem.em.model.Fixture
import dev.uem.em.model.Message
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.model.forEachHead
import kotlinx.serialization.Serializable

/**
 * One of a club's firsts among the professionals: who of the squad that went up [played] in it, and for a title who [lifted] the
 * trophy. [counted] false: the box score is gone, so these are the players the event's statistics know.
 */
@Serializable
class PioneerMoment(val kind: String, val day: Int, val compId: Int, val fixtureId: Int, val played: List<Int>, val lifted: List<Int> = emptyList(), val counted: Boolean = true)

/**
 * From the amateur leagues to the top (idea NF135, approved 25 Dec 2026): the players who won a club its place among the
 * professionals, and which of them were still there for its first win, its first title in a top league and its first world
 * championship. Appearances come from the events' own statistics and the box scores; what is not on record is said to be missing.
 */
object Pioneers {
    const val WIN = "win"
    const val TITLE = "title"
    const val WORLDS = "worlds"
    val KINDS = listOf(WIN, TITLE, WORLDS)

    /** Where a squad is known from: the event that won the place, the lineup on the day the club went up, or nowhere. */
    enum class Source { EVENT, LINEUP, NONE }
    /** [season]: the first one as a professional club. [event]: what won the place (-1: the country's whole league turned professional, or it is not known). */
    class View(val season: Int, val event: Int, val squad: List<Int>, val source: Source, val moments: List<PioneerMoment>)

    private val WAYS_UP = setOf("amchamp", "promo", "amworld")

    /** A club that came out of the amateur leagues, one of yours or any other; null: it did not, or it plays there still. Reads only. */
    fun read(w: World, team: Team): View? {
        if (team.nationalOf.isNotEmpty() || team.parentId >= 0) return null
        val up = w.wentUp.lastOrNull { it.teamId == team.id && it.amateur }
        val season = up?.season ?: before(w, team) ?: return null
        val from = Dates.day(season, 1, 1)
        val games = w.fixtures.filter { f -> (f.a == team.id || f.b == team.id) && f.done && f.day >= from && w.comps.getOrNull(f.compId)?.let { it.circuit.isBlank() && it.tier != CompTier.CUSTOM } == true }.sortedWith(compareBy({ it.day }, { it.id }))
        if (up == null && games.isEmpty() && team.leagueId < 0) return null

        val event: Int; val squad: List<Int>; val source: Source
        if (up != null) { event = up.compId; squad = up.players; source = if (up.counted) Source.EVENT else if (squad.isEmpty()) Source.NONE else Source.LINEUP }
        else {
            val c = w.comps.filter { it.season == season - 1 && it.titleId == team.titleId && it.done && it.defKey.substringAfterLast(':') in WAYS_UP && team.id in it.placements.take(2) }.maxByOrNull { Rankings.endDay(w, it) }
            event = c?.id ?: -1; squad = c?.let { played(it, team.id) }.orEmpty(); source = if (squad.isEmpty()) Source.NONE else Source.EVENT
        }

        val seen = if (w.covered.isEmpty()) games else games.filter { !Spoilers.hidden(w, it.id) }
        fun kept(kind: String, m: PioneerMoment) = if (m.counted) m else up?.moments?.firstOrNull { it.kind == kind && it.counted } ?: m
        val out = ArrayList<PioneerMoment>()
        seen.firstOrNull { it.winner == team.id }?.let { f ->
            val line = line(w, f, team.id); val there = (line ?: played(w.comps[f.compId], team.id)).toSet()
            out.add(kept(WIN, PioneerMoment(WIN, f.day, f.compId, f.id, squad.filter { it in there }, counted = line != null)))
        }
        w.comps.filter { c -> c.season >= season && c.titleId == team.titleId && c.done && c.tier == CompTier.LEAGUE && c.placements.firstOrNull() == team.id &&
            w.leagues.getOrNull(c.leagueId)?.let { it.tier == 1 && !it.academy } == true && Spoilers.inComp(w, c.id).isEmpty() }.minByOrNull { Rankings.endDay(w, it) }?.let { c ->
            val last = games.lastOrNull { it.compId == c.id }; val line = last?.let { line(w, it, team.id) }; val there = played(c, team.id)
            out.add(kept(TITLE, PioneerMoment(TITLE, last?.day ?: Rankings.endDay(w, c), c.id, last?.id ?: -1, squad.filter { it in there }, line ?: there, line != null)))
        }
        seen.firstOrNull { f -> w.comps[f.compId].let { it.tier == CompTier.WORLDS || it.defKey.endsWith(":worlds:playin") } }?.let { f ->
            val c = w.comps[f.compId]; val key = c.defKey.removeSuffix(":playin")
            // (The championship and its play-in are one appearance.)
            val there = w.comps.filter { it.season == c.season && it.defKey.isNotEmpty() && it.defKey.removeSuffix(":playin") == key }.flatMap { played(it, team.id) }.toSet() + played(c, team.id)
            out.add(PioneerMoment(WORLDS, f.day, f.compId, f.id, squad.filter { it in there }))
        }
        return View(season, event, squad, source, out)
    }

    /** The season after a club's last one in the amateur leagues, as those leagues have it on record. */
    private fun before(w: World, team: Team): Int? {
        if (Amateur.leagueOf(w, team) != null) return null
        val (si, ci) = Amateur.clubOf(w, team) ?: return null
        return w.amScenes[si].clubs[ci].seasons.maxOfOrNull { it.season }?.plus(1)
    }

    /** The players of a team in a series, those with the most games first; null: its box score is gone. */
    private fun line(w: World, f: Fixture, team: Int): List<Int>? {
        val side = if (f.a == team) 0 else 1; val n = LinkedHashMap<Int, Int>()
        for (g in BoxStore.get(w, f.id)?.games ?: return null) for (l in g.lines) if (l.team == side) n.merge(l.playerId, 1, Int::plus)
        return n.entries.sortedByDescending { it.value }.map { it.key }.ifEmpty { null }
    }
    /** The players of a team in an event, those with the most games first. */
    private fun played(c: Competition, team: Int): List<Int> {
        val n = ArrayList<Pair<Int, Int>>()
        c.pstats.forEachHead { id, t, gp -> if (t == team && gp > 0) n.add(id to gp) }
        return n.sortedByDescending { it.second }.map { it.first }
    }

    /** Your clubs that wait for one of their firsts and played today. */
    internal fun due(w: World): List<WentUp> = if (w.wentUp.isEmpty()) emptyList() else w.wentUp.filter { x -> x.amateur && x.moments.size < KINDS.size && w.isUserTeam(x.teamId) &&
        w.schedule[w.day].orEmpty().any { id -> w.fixtures[id].let { it.done && (it.a == x.teamId || it.b == x.teamId) } } }

    /** The firsts of today go into the club's record, and the board writes. */
    internal fun note(w: World, up: WentUp, v: View?) {
        for (m in v?.moments.orEmpty()) if (up.moments.none { it.kind == m.kind }) { up.moments.add(m); write(w, up, m) }
    }

    private fun write(w: World, up: WentUp, m: PioneerMoment) {
        val team = w.teams[up.teamId]; val c = w.comps[m.compId]; val n = up.players.size
        val f = w.fixtures.getOrNull(m.fixtureId); val other = f?.let { w.teams.getOrNull(if (it.a == team.id) it.b else it.a) }
        val what = when (m.kind) {
            WIN -> "${team.name} beat ${other?.name ?: "their opponents"}" + (f?.let { " ${maxOf(it.scoreA, it.scoreB)}–${minOf(it.scoreA, it.scoreB)}" } ?: "") + " in ${c.name}. It is the club's first win among the professionals."
            TITLE -> "${team.name} win ${c.name}, the club's first title in a top league."
            else -> "${team.name} play their first world championship: ${c.name}."
        }
        val names = m.played.map { w.players[it].handle }.let { l -> if (l.size < 2) l.joinToString("") else l.dropLast(1).joinToString(", ") + " and " + l.last() }
        val who = if (n == 0) "" else if (m.played.isEmpty()) " Nobody of the squad that won the place in ${up.season - 1} played." else " Of the ${counted(n, "player")} who won the place in ${up.season - 1}, ${m.played.size} played: $names."
        w.inbox.add(Message(w.day, "Board", SUBJECT.getValue(m.kind) + team.name, what + who))
    }
    private val SUBJECT = mapOf(WIN to "First win as professionals: ", TITLE to "First title in a top league: ", WORLDS to "First world championship: ")
    /** The club a message of [note] is about, or null. */
    fun wrote(w: World, m: Message): Team? = if (m.from != "Board") null else SUBJECT.values.firstOrNull { m.subject.startsWith(it) }?.let { s -> w.wentUp.lastOrNull { w.teams[it.teamId].name == m.subject.removePrefix(s) } }?.let { w.teams[it.teamId] }

    /** The latest first of a club of yours, for some days after it. */
    fun fresh(w: World, team: Team, days: Int = 10): PioneerMoment? = if (w.wentUp.isEmpty()) null else w.wentUp.lastOrNull { it.teamId == team.id && it.amateur }?.moments?.maxByOrNull { it.day }?.takeIf { w.day - it.day <= days }
}
