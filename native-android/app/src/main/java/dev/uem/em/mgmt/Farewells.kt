package dev.uem.em.mgmt

import dev.uem.em.comp.Season
import dev.uem.em.core.Dates
import dev.uem.em.core.Rng
import dev.uem.em.core.clamp
import dev.uem.em.core.counted
import dev.uem.em.core.formatMoney
import dev.uem.em.core.whose
import dev.uem.em.model.CompTier
import dev.uem.em.model.Competition
import dev.uem.em.model.Fixture
import dev.uem.em.model.Message
import dev.uem.em.model.News
import dev.uem.em.model.Org
import dev.uem.em.model.Player
import dev.uem.em.model.Stage
import dev.uem.em.model.StageType
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.model.forEachHead
import dev.uem.em.sim.TeamContexts
import dev.uem.em.titles.Catalogue
import kotlinx.serialization.Serializable
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/** A farewell match: one more evening for a player who has stopped, held by a club they belong to (see [Farewells]). */
@Serializable
class Farewell(
    val id: Int,
    val playerId: Int,
    /** The club that holds it, and its team in the player's game. */
    val orgId: Int,
    val teamId: Int,
    /** The years they were there, what they won there, and the grade that makes of them (see [Farewells.Bond]). */
    val years: List<Int> = emptyList(),
    val titles: Int = 0,
    val points: Int = 0,
    /** How big a name they are: their legacy ([Legacy.Score.total]) when they stopped. */
    val legacy: Double = 0.0,
    /** Until this day the manager can decide; then the staff hold it for a legend of the club. */
    var decide: Int = 0,
    var status: Int = Farewells.DRAFT,
    /** Index into [OwnCups.DATES] (1 to 3). */
    var date: Int = 1,
    /** Index into [OwnCups.HALLS]. */
    var hall: Int = 4,
    var ticket: Double = 20.0,
    /** The other side: old rivals, or (false) the club's team of today. */
    var rivals: Boolean = false,
    /** What happens with the money that is left: index into [Farewells.PURSES]. */
    var purse: Int = 0,
    /** Who was asked, by position: beside them and against them (-1: whoever fits best). */
    val side: MutableList<Int> = ArrayList(),
    val other: MutableList<Int> = ArrayList(),
    var start: Int = 0,
    var compId: Int = -1,
    /** The team made for the evening, and its opponents. */
    var sideTeam: Int = -1,
    var otherTeam: Int = -1,
    var crowd: Int = 0,
    /** What it cost and what it brought in, line by line, and the supporters it won. */
    val book: MutableList<CupLine> = ArrayList(),
    var fans: Double = 0.0,
) {
    val income: Double get() = book.sumOf { max(0.0, it.sum) }
    val costs: Double get() = -book.sumOf { min(0.0, it.sum) }
}

/**
 * Farewell matches (the owner's list of 29 Dec 2026: "Farewell match for a retiring legend"). When a player who meant a lot to a club stops, the club can call
 * them back for one evening: with old teammates beside them, some of whom have stopped long ago, against its team of today or against old rivals. You choose
 * the evening, the hall, the ticket, who plays, and what happens with the money. The match is a real one on the match engine, with its box score, but it
 * counts for nothing: no career statistics, no rating, no title ([dev.uem.em.game.Advance.apply] and [dev.uem.em.comp.Progress.finish] leave them out).
 * Other clubs hold farewells for their greatest too, one a game and year at most.
 */
object Farewells {
    /** Being thought about: nothing has been said in public. */
    const val DRAFT = 0
    /** Announced: the date is fixed, tickets are sold; who plays can still be changed. */
    const val SET = 1
    /** The teams are named and the match is on the calendar. */
    const val READY = 2
    const val PLAYED = 3
    const val OFF = 4

    /** From these grades on (as in [ClubHonours]) a player is somebody a club says goodbye to, and a legend of the club. */
    const val ICON = 175
    const val LEGEND = 300
    /** Legacy from which other clubs hold a farewell. */
    private const val NAME = 45.0
    /** They have so many days to decide on a farewell; this long before it, it has to be announced; so long before it the teams are named. */
    private const val DECIDE = 30
    private const val LEAD = 14
    const val NAMED = 7
    /** Farewell matches have numbers of their own among the competitions somebody made ([Competition.customId]). */
    private const val BASE = 2_000_000
    private const val OFFICE = "Club office"
    private const val LEDGER = "farewell"
    private const val HALL = "Hall, stage and broadcast"
    private const val TRIPS = "Journeys and hotels"
    private const val TICKETS = "Tickets"
    private const val STANDS = "Food, drinks and shirts"
    private const val STREAM = "Broadcast"
    /** What a guest's journey and hotel cost, and what a visitor leaves for food, drinks and a shirt with the name on it. */
    private const val GUEST = 2_500.0
    private const val SHOP = 10.0
    /** Half of the most people who would ever come to a farewell at a usual price. */
    private const val NEAR = 12_000.0
    /** What is left of the level of somebody's best years when they come back for one evening. */
    private const val STILL = 0.97
    /** Half would make both sides exactly as strong as each other. */
    private const val EVEN = 0.47

    val PURSES = listOf("The club keeps it", "A present for them", "A good cause")
    val PURSE_NOTES = listOf("It stays in your balance.", "The team sees how the club treats its own: better morale.", "More people come to like the club, and its name grows.")

    fun of(w: World, id: Int): Farewell? = w.farewells.firstOrNull { it.id == id }
    /** The farewell of a player: planned, played, or null. */
    fun of(w: World, p: Player): Farewell? = w.farewells.lastOrNull { it.playerId == p.id && it.status != OFF }
    fun isMatch(c: Competition): Boolean = c.customId >= BASE
    fun of(w: World, c: Competition): Farewell? = if (isMatch(c)) of(w, c.customId - BASE) else null
    /** A team made for one evening: players who have stopped can play in it. */
    fun isSide(t: Team): Boolean = t.nationalOf.startsWith("*F") || t.nationalOf.startsWith("*G")

    private fun rng(w: World, f: Farewell, what: String) = Rng.derive(w.seed, "farewell", f.id, what)
    private fun econ(o: Org) = 0.4 + dev.uem.em.data.GameData.economy(o.region)
    private fun round(x: Double) = (x / 100).roundToInt() * 100.0
    /** A club's first team that is still there. */
    private fun senior(w: World, t: Team) = t.active && Expansion.senior(t) && w.orgs.getOrNull(t.orgId)?.closedSeason == 0

    // ------------------------------------------------------------------ who belongs to whom

    /** What a player and a club are to each other: the years there, the games, and the titles won with it. Graded as [ClubHonours] does. */
    class Bond(val team: Team, val years: List<Int>, val games: Int, val titles: Int) {
        val points: Int get() = games + years.size * 22 + titles * 35
    }

    /** A usual season's games, for the years before the save (the records have the years, not the games). */
    private const val SEASON_GAMES = 60

    private fun home(t: Team, title: String) = t.titleId == title && t.nationalOf.isEmpty() && t.kind.isEmpty() && t.parentId < 0
    /** The clubs of a game by name, for the years before the save. */
    private fun clubs(w: World, title: String): Map<String, Team> = w.teams.filter { it.active && home(it, title) }.associateBy { Careers.norm(it.name) }

    /** The clubs a player was at in their present game, the closest first; real people's years before the save count too. */
    fun bonds(w: World, p: Player, clubs: Map<String, Team>? = null): List<Bond> {
        class Sum { val years = java.util.TreeSet<Int>(); var games = 0; var titles = 0; fun was(year: Int) { if (years.add(year)) games += SEASON_GAMES } }
        val by = LinkedHashMap<Int, Sum>()
        p.stats.forEachHead { season, title, team, gp ->
            if (gp > 0 && title == p.titleId) w.teams.getOrNull(team)?.takeIf { home(it, title) }?.let { val s = by.getOrPut(it.id) { Sum() }; s.years.add(season); s.games += gp }
        }
        if (p.real && !w.fictional) {
            val names = clubs ?: clubs(w, p.titleId); val last = w.firstSeason - 1
            for (s in Careers.of(p.titleId, p.handle)) {
                if (s.isStaff) continue
                val t = names[Careers.norm(s.team)] ?: continue
                val from = s.from.take(4).toIntOrNull() ?: continue
                val sum = by.getOrPut(t.id) { Sum() }
                // Some records say no more than when somebody was first seen with the club, and that no later one is known.
                val to = if (sum.years.any { it <= last + 1 }) last else if (s.source == "last-seen") from else if (s.to.isEmpty()) (if (s.exact) last else from) else s.to.take(4).toIntOrNull() ?: from
                for (y in from..min(last, to)) sum.was(y)
            }
            // A title won with the club: they were there that year.
            for (h in HistoryBook.of(w, p)) if (h.trophy && h.titleId == p.titleId && h.year <= last) names[Careers.norm(h.team)]?.let { t -> by.getOrPut(t.id) { Sum() }.let { it.was(h.year); it.titles++ } }
        }
        for ((id, s) in by) for (x in w.teams[id].trophies) {
            val c = w.comps.getOrNull(x.compId) ?: continue
            if (Milestones.counts(c) && !isMatch(c) && c.pstats[p.id]?.let { it.teamId == id && it.gp > 0 } == true) s.titles++
        }
        return by.map { (id, s) -> Bond(w.teams[id], s.years.toList(), s.games, s.titles) }.filter { it.years.isNotEmpty() }.sortedByDescending { it.points }
    }

    /** Somebody who can be asked: [years] together (or how often they met), the titles won together, and how good they were at their best. */
    class Mate(val p: Player, val years: Int, val titles: Int, val peak: Double) {
        val weight: Double get() = years * 9 + titles * 14 + max(0.0, peak - 45) * 0.8
    }
    /** Everybody who can be asked: old teammates, old rivals, and others who fill a gap. */
    class People(val mates: List<Mate>, val rivals: List<Mate>, val guests: List<Mate>)

    /**
     * How good they were at their best. Of real players who stopped before the career began only what is left of it is known; what
     * they won in real life says the rest (three world titles and the league's: about 72, one league title: about 58).
     */
    private fun peak(p: Player): Double = max(max(p.ca, p.caHistory.maxOrNull()?.toDouble() ?: 0.0), once(p))
    private fun once(p: Player): Double {
        if (!p.real) return 0.0
        val pts = HistoryBook.legend(GameChanges.home(p), p.handle)?.points ?: return 0.0
        return 55 + 25 * pts / (pts + 25)
    }
    /** For one evening everybody who has stopped, or has been without a club, plays nearly as in their best years. */
    fun level(p: Player): Double = if (p.retired || p.teamId < 0) max(p.ca, peak(p) * STILL) else p.ca
    /** ... and nobody comes to see them lose: what is left between the two sides, in ability, staff and team play, is evened out almost completely. */
    fun even(w: World, c: Competition, teams: Array<Team>, lineups: Array<out List<Int>>): DoubleArray? {
        if (!isMatch(c)) return null
        val all = DoubleArray(2) { TeamContexts.build(w, teams[it], lineups[it], it, null, null, 0.0, null).overall.coerceAtLeast(1.0) }
        val x = (all[1] / all[0]).pow(EVEN)
        return doubleArrayOf(x, 1 / x)
    }

    fun people(w: World, f: Farewell): People {
        val p = w.players[f.playerId]; val title = p.titleId
        // The teams they played for, by season: whoever has a line there was a teammate.
        val stays = HashSet<Long>()
        fun key(team: Int, season: Int) = team.toLong() * 4096 + (season - 1970)
        p.stats.forEachHead { season, t, team, gp -> if (gp > 0 && t == title && w.teams.getOrNull(team)?.nationalOf?.isEmpty() == true) stays.add(key(team, season)) }
        val years = HashMap<Int, Int>()
        for (q in w.players) if (q.titleId == title && q.id != p.id) {
            var n = 0
            q.stats.forEachHead { season, t, team, gp -> if (gp > 0 && t == title && key(team, season) in stays) n++ }
            if (n > 0) years[q.id] = n
        }
        // Real people: the years before the save.
        val before = HashMap<Int, Int>()
        if (p.real && !w.fictional) {
            val known = HistoryBook.people(w, title)
            val end = w.firstSeason - 1
            fun span(s: Careers.Spell): IntRange? { val a = s.from.take(4).toIntOrNull() ?: return null; val b = if (s.to.isNotEmpty()) s.to.take(4).toIntOrNull() ?: a else if (s.exact) end else a; return a..min(end, b) }
            for (s in Careers.of(title, p.handle)) if (!s.isStaff) {
                val mine = span(s) ?: continue
                for ((h, o) in Careers.ofTeam(title, s.team)) {
                    if (o.isStaff) continue
                    val q = known[h]?.takeIf { it.id != p.id && it.titleId == title } ?: continue
                    val theirs = span(o) ?: continue
                    val n = min(mine.last, theirs.last) - max(mine.first, theirs.first) + 1
                    if (n > 0) before.merge(q.id, n, Int::plus)
                }
            }
        }
        for ((id, n) in before) years.merge(id, n, Int::plus)
        // Titles together, and everybody they met in the competitions they played.
        val won = HashMap<Int, Int>(); val met = HashMap<Int, Int>()
        for (c in w.comps) {
            if (c.titleId != title || !c.done || isMatch(c)) continue
            val me = c.pstats[p.id]?.takeIf { it.gp > 0 } ?: continue
            val crown = c.placements.firstOrNull() == me.teamId && Milestones.counts(c)
            c.pstats.forEachHead { pid, team, gp -> if (gp > 0 && pid != p.id) { if (team != me.teamId) met.merge(pid, 1, Int::plus) else if (crown) won.merge(pid, 1, Int::plus) } }
        }
        val past = HistoryBook.of(w, p).filter { it.trophy && it.titleId == title }.mapTo(HashSet()) { Triple(it.year, it.label, it.team) }
        if (past.isNotEmpty()) for (id in before.keys) HistoryBook.of(w, w.players[id]).count { it.trophy && Triple(it.year, it.label, it.team) in past }.let { if (it > 0) won.merge(id, it, Int::plus) }
        val mates = years.map { (id, n) -> w.players[id].let { Mate(it, n, won[id] ?: 0, peak(it)) } }.sortedByDescending { it.weight }
        val taken = years.keys + p.id
        val roles = Catalogue.get(title).lineup
        val known = met.filterKeys { it !in taken }.map { (id, n) -> w.players[id].let { Mate(it, n, 0, peak(it)) } }.filter { it.p.titleId == title }
            .sortedByDescending { min(it.years, 20) * 1.2 + it.peak * .6 + it.p.rep * .15 }.take(120)
        // (In a young career hardly anybody has met: then the best-known players of the club's league come.)
        val seen = known.mapTo(HashSet()) { it.p.id }
        val league = w.leagues.getOrNull(w.teams[f.teamId].leagueId)?.teamIds.orEmpty().filter { it != f.teamId }.flatMap { w.teams[it].roster }.map { w.players[it] }.filter { it.id !in taken && it.id !in seen }
        val rivals = known + roles.flatMap { r -> league.filter { it.mainRole == r }.sortedByDescending { it.rep }.take(6) }.map { Mate(it, 0, 0, peak(it)) }
        val guests = roles.flatMap { r ->
            w.players.asSequence().filter { it.titleId == title && it.id !in taken && it.teamId < 0 && it.mainRole == r && (it.nat == p.nat || it.retired) }.sortedByDescending { peak(it) + (if (it.nat == p.nat) 8 else 0) }.take(6).toList()
        }.map { Mate(it, 0, 0, peak(it)) }
        return People(mates, rivals, guests)
    }

    /** Everybody with an official match on a day. */
    fun busy(w: World, day: Int, except: Int = -1): Set<Int> {
        val out = HashSet<Int>()
        for (id in w.schedule[day].orEmpty()) { val fx = w.fixtures[id]; if (fx.done || fx.compId == except) continue; for (t in intArrayOf(fx.a, fx.b)) if (t >= 0) out.addAll(w.teams[t].roster) }
        return out
    }

    private fun free(w: World, p: Player, day: Int, busy: Set<Int>) = p.id !in busy && (p.retired || p.injuryUntil <= day) && Dates.ageAt(p.birth, day) >= Catalogue.get(p.titleId).minAge
    /** Who can be asked for a position, the first choice first. */
    fun choices(w: World, f: Farewell, who: People, against: Boolean, role: String): List<Mate> {
        val day = date(w, f); val busy = busy(w, day)
        // The club's present team plays on the other side: its players cannot be on both.
        val out = if (f.rivals) emptySet() else w.teams[f.teamId].roster.toSet()
        val pool = if (against) who.rivals else who.mates
        fun of(l: List<Mate>) = l.filter { it.p.id != f.playerId && it.p.id !in out && free(w, it.p, day, busy) }
        val main = of(pool).filter { it.p.mainRole == role }; val second = of(pool).filter { it.p.mainRole != role && it.p.roles.getOrNull(1) == role }
        return (main + second + of(who.guests).filter { it.p.mainRole == role }).distinctBy { it.p.id }
    }

    /** The five of a side by position: the ones asked, then the best choice; -1 where nobody can be found. */
    fun lineup(w: World, f: Farewell, who: People, against: Boolean): List<Int> {
        val t = Catalogue.get(w.players[f.playerId].titleId)
        val out = MutableList(t.lineup.size) { -1 }
        val used = HashSet<Int>()
        if (!against) t.lineup.indexOf(w.players[f.playerId].mainRole).coerceAtLeast(0).let { out[it] = f.playerId; used.add(f.playerId) }
        val asked = if (against) f.other else f.side
        val can = t.lineup.map { choices(w, f, who, against, it) }
        for (i in out.indices) if (out[i] < 0) asked.getOrNull(i)?.takeIf { id -> id >= 0 && id !in used && can[i].any { it.p.id == id } }?.let { out[i] = it; used.add(it) }
        // Positions with the fewest choices first, so that nobody takes the only one of another position.
        for (i in out.indices.filter { out[it] < 0 }.sortedBy { can[it].size }) can[i].firstOrNull { it.p.id !in used }?.let { out[i] = it.p.id; used.add(it.p.id) }
        return out
    }

    // ------------------------------------------------------------------ date, hall and money

    /** The evenings to choose from (in [OwnCups.DATES]): the Friday before a weekend on which most clubs are free, a day earlier when a cup of the club's own begins then. */
    val EVENINGS = listOf(1, 2, 3)
    private fun evening(w: World, f: Farewell, date: Int, year: Int): Int {
        val x = OwnCups.DATES[date]; val d = Dates.day(year, x.month, x.dom); val sunday = d - Dates.dow(d)
        val title = w.players[f.playerId].titleId
        return if (w.ownCups.any { it.orgId == f.orgId && it.titleId == title && it.date == date && it.size == 8 && it.start in sunday - 6..sunday }) sunday - 3 else sunday - 2
    }
    fun next(w: World, f: Farewell, date: Int = f.date): Int = (Dates.year(w.day)..Dates.year(w.day) + 1).map { evening(w, f, date, it) }.firstOrNull { it >= w.day + LEAD } ?: evening(w, f, date, Dates.year(w.day) + 2)
    /** The day it is played (planned, or fixed once it has been announced). */
    fun date(w: World, f: Farewell): Int = if (f.start > 0) f.start else next(w, f)
    fun hall(w: World, f: Farewell): OwnCups.Hall = OwnCups.HALLS[if (f.hall in OwnCups.halls(w.orgs[f.orgId]) || f.status >= READY) f.hall else 4]
    fun country(w: World, f: Farewell): String = Amateur.home(w, w.teams[f.teamId]).ifEmpty { w.orgs[f.orgId].country }

    /** How many people would like to come: the club's supporters and the player's own, the more the longer they were there and the bigger their name. */
    private fun visitors(w: World, f: Farewell): Double {
        val o = w.orgs[f.orgId]; val p = w.players[f.playerId]
        // (However many like a club, only so many live near enough to come for an evening.)
        val people = (o.fans * (0.002 + o.rep / 25_000) + p.followers * 0.004).let { it / (1 + it / NEAR) }
        val name = 0.7 + min(1.0, f.years.size * 0.05 + f.titles * 0.05) + min(0.6, f.legacy / 200)
        val price = if (f.ticket <= 0) 3.2 else (22 / (f.ticket + 2)).pow(1.25)
        return people * name * price * Audience.index(w, p.titleId, country(w, f)) * (if (f.rivals) 1.1 else 1.0)
    }
    private fun guests(f: Farewell) = (if (f.rivals) 9 else 4) * GUEST
    private fun stream(w: World, f: Farewell): Double = round((w.orgs[f.orgId].fans * 0.002 + w.players[f.playerId].followers * 0.004) * econ(w.orgs[f.orgId]))

    /** What the evening will cost and bring in, line by line, and the [visitors] it counts on. */
    class Estimate(val lines: List<CupLine>, val visitors: Int) {
        val result get() = lines.sumOf { it.sum }
        val costs get() = -lines.filter { it.sum < 0 }.sumOf { it.sum }
    }
    fun estimate(w: World, f: Farewell): Estimate {
        val o = w.orgs[f.orgId]; val h = hall(w, f)
        val people = min(h.seats.toDouble(), visitors(w, f)).roundToInt()
        return Estimate(listOf(CupLine(HALL, -OwnCups.dayCost(o, h)), CupLine(TRIPS, -guests(f)), CupLine(TICKETS, round(people * f.ticket)),
            CupLine(STANDS, round(people * SHOP * econ(o))), CupLine(STREAM, stream(w, f))).filter { it.sum != 0.0 }, people)
    }

    /** A hall and a ticket that suit the name: money matters, and so does every visitor. */
    private fun suggest(w: World, f: Farewell) {
        val o = w.orgs[f.orgId]
        var best = -1e18; var at = f.hall to f.ticket
        for (h in OwnCups.halls(o)) for (t in OwnCups.TICKETS) {
            f.hall = h; f.ticket = t
            val e = estimate(w, f); val x = e.result + e.visitors * 4
            if (e.costs < o.balance * 0.5 && x > best) { best = x; at = h to t }
        }
        f.hall = at.first; f.ticket = at.second
    }

    // ------------------------------------------------------------------ planning

    private fun create(w: World, p: Player, b: Bond, decide: Int): Farewell =
        Farewell((w.farewells.maxOfOrNull { it.id } ?: 0) + 1, p.id, b.team.orgId, b.team.id, b.years, b.titles, b.points, Legacy.of(w, p).total, decide).also {
            it.date = EVENINGS.minBy { d -> next(w, it, d) }; suggest(w, it); w.farewells.add(it)
        }

    /** Why your club cannot hold a farewell for this player, or null. */
    fun blocked(w: World, p: Player): String? {
        if (w.userOrg < 0) return "You need a club first."
        if (!p.retired || (p.path?.returnSeason ?: 0) > 0) return "They have not stopped playing."
        of(w, p)?.let { f -> return if (f.orgId == w.userOrg) null else "${w.teams[f.teamId].name} hold their farewell match." }
        if (w.season - p.retiredSeason > 1) return "They stopped too long ago."
        val b = bonds(w, p).firstOrNull { w.isUserTeam(it.team.id) && senior(w, it.team) } ?: return "They never played for your team."
        if (b.points < ICON / 2) return "They were not with your club long enough."
        return if (Roles.can(w, "finance")) null else Roles.denyReason(w, "finance")
    }
    /** Start planning one (from the player's page). */
    fun plan(w: World, p: Player): Farewell? {
        of(w, p)?.let { return it.takeIf { f -> f.orgId == w.userOrg } }
        if (blocked(w, p) != null) return null
        val b = bonds(w, p).first { w.isUserTeam(it.team.id) && senior(w, it.team) }
        return create(w, p, b, w.day + 330)
    }
    /** Whether the plan can still be changed: everything before it is announced; the hall, the ticket and who plays until the teams are named. */
    fun open(f: Farewell): Boolean = f.status == DRAFT
    fun changeable(f: Farewell): Boolean = f.status <= SET

    /** Ask somebody for a position of a side ([id] -1: leave it to the staff). */
    fun ask(w: World, f: Farewell, against: Boolean, slot: Int, id: Int) {
        if (!changeable(f)) return
        val l = if (against) f.other else f.side
        val n = Catalogue.get(w.players[f.playerId].titleId).lineup.size
        while (l.size < n) l.add(-1)
        for (i in l.indices) if (l[i] == id) l[i] = -1
        l[slot] = id
    }

    /** It is made public: from now on the date is fixed. */
    fun announce(w: World, f: Farewell): Academies.Result {
        val o = w.orgs[f.orgId]; val p = w.players[f.playerId]
        if (f.status != DRAFT) return Academies.Result(false, "It has been announced already.")
        if (!senior(w, w.teams[f.teamId])) return Academies.Result(false, "${o.name} have no team in the game any more.")
        val e = estimate(w, f)
        if (e.costs > o.balance) return Academies.Result(false, "It costs ${formatMoney(e.costs)}, and ${o.name} have ${formatMoney(o.balance)}.")
        f.start = next(w, f); f.status = SET
        val team = w.teams[f.teamId]
        w.news.add(News(w.day, "${team.name} say goodbye to ${p.handle}", "${p.handle} stopped after ${counted(f.years.size, "season")} with ${team.name}${if (f.titles > 0) " and ${counted(f.titles, "title")}" else ""}. On ${Dates.format(f.start)} they come back for one evening: a farewell match with old teammates, against ${if (f.rivals) "old rivals" else "today's team"}.", listOf(team.id), p.id))
        return Academies.Result(true, "Announced: ${whose(p.handle)} farewell match is on ${Dates.format(f.start)}.")
    }

    /** No farewell after all. */
    fun drop(w: World, f: Farewell): Academies.Result {
        if (f.status > SET) return Academies.Result(false, "The teams are named already.")
        val said = f.status == SET
        f.status = OFF
        if (said) w.news.add(News(w.day, "No farewell match for ${w.players[f.playerId].handle}", "${w.teams[f.teamId].name} have called it off.", listOf(f.teamId), f.playerId))
        return Academies.Result(true, if (said) "The farewell match is called off." else "There will be no farewell match.")
    }

    // ------------------------------------------------------------------ the course of a year

    /** 1 January, after everybody has decided: the ones who stopped, and the clubs that say goodbye to them. */
    fun winter(w: World) {
        class Star(val p: Player, val b: Bond, val legacy: Double)
        val yours = ArrayList<Star>(); val others = HashMap<String, Star>()
        val clubs = HashMap<String, Map<String, Team>>()
        for (p in w.players) {
            if (!p.retired || p.retiredSeason != w.season || (p.path?.returnSeason ?: 0) > 0 || p.titleId !in w.titles) continue
            var games = 0; p.stats.forEachHead { _, _, _, gp -> games += gp }
            if (games < 40 && !p.real || of(w, p) != null) continue
            val b = bonds(w, p, clubs.getOrPut(p.titleId) { clubs(w, p.titleId) }).filter { senior(w, it.team) }
            val best = b.firstOrNull() ?: continue
            val mine = b.firstOrNull { w.isUserTeam(it.team.id) && it.points >= ICON }
            if (mine == null && best.points < LEGEND) continue
            val legacy = Legacy.of(w, p).total
            if (mine != null && (mine === best || mine.points >= LEGEND)) yours.add(Star(p, mine, legacy))
            else if (best.points >= LEGEND && legacy >= NAME && !w.isUserTeam(best.team.id) && legacy > (others[p.titleId]?.legacy ?: 0.0)) others[p.titleId] = Star(p, best, legacy)
        }
        for (x in yours.sortedByDescending { it.b.points }.take(3)) {
            val f = create(w, x.p, x.b, w.day + DECIDE)
            w.inbox.add(Message(w.day, OFFICE, "${x.p.handle} has stopped playing", "${counted(f.years.size, "season")} with ${x.b.team.name}${if (f.titles > 0) ", ${counted(f.titles, "title")}" else ""}: you can hold a farewell match for ${x.p.handle}, with old teammates beside them, in front of your supporters. " +
                if (f.points >= LEGEND) "Decide until ${Dates.format(f.decide)}; after that your staff hold it." else "Decide until ${Dates.format(f.decide)}."))
        }
        for (x in others.values.sortedByDescending { it.legacy }) {
            val f = create(w, x.p, x.b, w.day)
            val r = rng(w, f, "plan")
            f.date = r.pick(EVENINGS); f.rivals = r.chance(0.35); f.purse = if (r.chance(0.5)) 1 else 2
            suggest(w, f)
            if (!announce(w, f).ok) f.status = OFF
        }
    }

    /** Every morning: decisions that nobody made, the naming of the teams, and who cannot play today after all. */
    fun daily(w: World) {
        for (i in w.farewells.indices) {
            val f = w.farewells[i]
            when (f.status) {
                DRAFT -> if (w.day >= f.decide || f.orgId != w.userOrg) {
                    if (f.points >= LEGEND && announce(w, f).ok) {
                        if (f.orgId == w.userOrg) w.inbox.add(Message(w.day, OFFICE, "${whose(w.players[f.playerId].handle)} farewell match", "Your staff hold it on ${Dates.format(f.start)}. You can still change the hall, the ticket and who plays until ${Dates.format(f.start - NAMED)}."))
                    } else f.status = OFF
                }
                SET -> if (w.day >= f.start - NAMED) name(w, f)
                READY -> w.comps[f.compId].let { c -> if (c.stages[0].fixtureIds.any { w.fixtures[it].day == w.day && !w.fixtures[it].done }) morning(w, f, c) }
            }
        }
    }

    private fun off(w: World, f: Farewell, why: String) {
        f.status = OFF
        val p = w.players[f.playerId]
        w.news.add(News(w.day, "No farewell match for ${p.handle}", why, listOf(f.teamId), p.id))
        if (f.orgId == w.userOrg) w.inbox.add(Message(w.day, OFFICE, "No farewell match for ${p.handle}", why))
    }

    /** A week before: who plays, their teams, and the match on the calendar. */
    private fun name(w: World, f: Farewell) {
        val p = w.players[f.playerId]; val team = w.teams[f.teamId]; val o = w.orgs[f.orgId]
        if (!p.retired) { off(w, f, "${p.handle} plays again."); return }
        if (!senior(w, team)) { off(w, f, "${team.name} are not there any more."); return }
        val e = estimate(w, f)
        if (e.costs > o.balance) { off(w, f, "It would have cost ${formatMoney(e.costs)}, and ${o.name} have ${formatMoney(o.balance)}."); return }
        val who = people(w, f)
        val a = lineup(w, f, who, false)
        if (a.any { it < 0 }) { off(w, f, "Not enough old teammates could come."); return }
        val b = if (f.rivals) lineup(w, f, who, true) else emptyList()
        if (b.any { it < 0 }) f.rivals = false
        val t = Catalogue.get(p.titleId)
        val one = squad(w, f, "${p.handle} & Friends", OwnClub.shortOf("${p.handle} Friends").ifEmpty { p.handle.take(4).uppercase() }, "*F${f.id}", a,
            "${p.handle} and old teammates, for one evening: the farewell match ${team.name} hold. Whoever has stopped plays nearly as in their best years.")
        val two = if (f.rivals) squad(w, f, "${whose(p.handle)} Rivals", "RIV", "*G${f.id}", b, "Players ${p.handle} often played against, for one evening: the farewell match ${team.name} hold. Whoever has stopped plays nearly as in their best years.") else team
        f.sideTeam = one.id; f.otherTeam = two.id
        val stage = Stage("Farewell match", StageType.SINGLE_ELIM, f.start, 3, listOf(0, 1, 2, 3, 4, 5, 6), daysBetween = 1)
        val comp = Season.mk(w, t, Dates.year(f.start), "Farewell to ${p.handle}", "BYE", CompTier.CUSTOM, null, listOf("ids:${one.id},${two.id}"), listOf(stage), 0.0, (6 + f.legacy / 10).roundToInt().coerceAtMost(30), emptyList())
        comp.customId = BASE + f.id
        comp.finalBo = 3
        val h = hall(w, f)
        comp.host = "${w.ownClubs.firstOrNull { it.orgId == f.orgId }?.town?.ifEmpty { null } ?: dev.uem.em.data.Cities.of(country(w, f)).first()}, ${country(w, f)}"
        comp.hostNote = "${o.name} hold it ${if (h.venue > 0) "in their own ${h.name.removePrefix("Your ")}" else "in ${h.name.replaceFirstChar { it.lowercase() }}"}, ${"%,d".format(h.seats)} seats."
        f.compId = comp.id; f.status = READY
        pay(w, f, HALL, -OwnCups.dayCost(o, h)); pay(w, f, TRIPS, -guests(f))
        val names = a.filter { it != p.id }.map { w.players[it].handle }
        val text = "${list(names)} play beside ${p.handle} on ${Dates.format(f.start)} in ${comp.host.substringBeforeLast(',')}, against ${if (f.rivals) list(b.map { w.players[it].handle }) else "today's ${team.name}"}."
        w.news.add(News(w.day, "Who plays for ${p.handle}", text, listOf(team.id), p.id))
        if (f.orgId == w.userOrg) w.inbox.add(Message(w.day, OFFICE, "${whose(p.handle)} farewell match: the teams", text))
    }

    private fun list(names: List<String>) = if (names.size < 2) names.joinToString() else names.dropLast(1).joinToString() + " and " + names.last()

    /** A team for one evening, in the club's colours. It is a selection like the all-stars' ([Team.nationalOf] with an asterisk): no club, no contracts. */
    private fun squad(w: World, f: Farewell, name: String, short: String, code: String, ids: List<Int>, note: String): Team {
        val host = w.teams[f.teamId]; val club = w.orgs[f.orgId]
        val org = Org(w.orgs.size, name, short, "", host.region, rep = 50.0, fans = 0.0, balance = 0.0, colors = club.colors).also { w.orgs.add(it) }
        val team = Team(w.teams.size, org.id, host.titleId, name, short, host.region, nationalOf = code)
        team.dataNote = note
        team.roster.addAll(ids); team.lineup = ids.toMutableList()
        w.teams.add(team); org.teams.add(team.id)
        team.elo = host.elo
        return team
    }

    /** The day itself: whoever is hurt, or has an official match after all, is replaced. Players who have stopped come rested. */
    private fun morning(w: World, f: Farewell, c: Competition) {
        val busy = busy(w, w.day, c.id)
        val teams = listOf(f.sideTeam to false, f.otherTeam to true).filter { isSide(w.teams[it.first]) }
        val gone = teams.any { (id, _) -> w.teams[id].roster.any { !free(w, w.players[it], w.day, busy) } }
        val who = if (gone) people(w, f) else null
        for ((id, against) in teams) {
            val team = w.teams[id]; val t = Catalogue.get(team.titleId)
            for (k in team.roster.indices) if (who != null && team.roster[k].let { it != f.playerId && !free(w, w.players[it], w.day, busy) }) {
                val taken = teams.flatMap { w.teams[it.first].roster }.toSet()
                choices(w, f, who, against, t.lineup[k]).firstOrNull { it.p.id !in taken && free(w, it.p, w.day, busy) }?.let { team.roster[k] = it.p.id }
            }
            team.lineup = team.roster.toMutableList(); team.lineupSig = 0
            for (pid in team.roster) w.players[pid].let { if (it.retired) { it.fatigue = 0.0; it.form = 0.0 } }
        }
    }

    private fun pay(w: World, f: Farewell, what: String, sum: Double) {
        if (sum == 0.0) return
        f.book.add(CupLine(what, sum))
        Economy.ledger(w, w.orgs[f.orgId], LEDGER, sum, "${whose(w.players[f.playerId].handle)} farewell: ${what.replaceFirstChar { it.lowercase() }}")
    }

    /** The match is over: the people who came, the money, and what is left of the evening. */
    fun onFinished(w: World, c: Competition) {
        val f = of(w, c)?.takeIf { it.status == READY } ?: return
        val o = w.orgs[f.orgId]; val p = w.players[f.playerId]; val team = w.teams[f.teamId]
        f.status = PLAYED
        for (id in listOf(f.sideTeam, f.otherTeam)) w.teams[id].let { if (isSide(it)) it.active = false }
        val people = min(hall(w, f).seats.toDouble(), visitors(w, f) * rng(w, f, "crowd").float(0.9, 1.12)).roundToInt()
        f.crowd = people; c.attendance = max(1, people)
        pay(w, f, TICKETS, round(people * f.ticket)); pay(w, f, STANDS, round(people * SHOP * econ(o))); pay(w, f, STREAM, stream(w, f))
        val came = f.income; val went = f.costs; val left = max(0.0, came - went)
        var fans = people * 0.2
        when (f.purse) {
            1 -> { if (left > 0) pay(w, f, "A present for ${p.handle}", -left); for (id in team.roster) w.players[id].let { it.morale = clamp(it.morale + 5, 0.0, 100.0) } }
            2 -> { if (left > 0) pay(w, f, "A good cause", -left); fans *= 2.5; o.rep = clamp(o.rep + 0.2 + min(0.5, left / 300_000), 1.0, 99.0) }
        }
        fans *= Supporters.room(w, o).coerceAtLeast(0.05)
        Supporters.ensure(o)
        o.fanSeg[1] += fans * 0.6; o.fanSeg[2] += fans * 0.4; o.fans = o.fanSeg.sum()
        f.fans = fans
        val fx = match(w, f)!!
        val won = fx.winner == f.sideTeam
        val score = "${max(fx.scoreA, fx.scoreB)}–${min(fx.scoreA, fx.scoreB)}"
        val t = Catalogue.get(p.titleId)
        fun sum(k: String) = t.statIndex[k]?.let { c.pstats[p.id]?.v?.getOrNull(it) }?.roundToInt() ?: 0
        val line = "${counted(sum("k"), "kill")}, ${counted(sum("d"), "death")} and ${counted(sum("a"), "assist")}"
        val here = "%,d".format(people) + if (people == 1) " visitor" else " visitors"
        w.news.add(News(w.day, "$here say goodbye to ${p.handle}", "${w.teams[f.sideTeam].name} ${if (won) "won" else "lost"} the farewell match $score against ${w.teams[f.otherTeam].name}. ${p.handle} left the stage with $line.", listOf(team.id), p.id))
        if (o.id == w.userOrg) w.inbox.add(Message(w.day, OFFICE, "${whose(p.handle)} farewell match: ${if (won) "won" else "lost"} $score", "$here came. ${p.handle} had $line. ${formatMoney(came)} came in and ${formatMoney(went)} went out" +
            when { left <= 0 -> "."; f.purse == 1 -> ": ${formatMoney(left)} are a present for ${p.handle}, and your players liked to see that."; f.purse == 2 -> ": ${formatMoney(left)} go to a good cause."; else -> ": ${formatMoney(left)} are left for the club." }))
    }

    /** The match itself, once it is on the calendar. */
    fun match(w: World, f: Farewell): Fixture? = w.comps.getOrNull(f.compId)?.stages?.firstOrNull()?.fixtureIds?.firstOrNull()?.let { w.fixtures[it] }
    /** A match the club's team already has on that day, or null. */
    fun clash(w: World, f: Farewell): Fixture? = w.schedule[date(w, f)].orEmpty().map { w.fixtures[it] }.firstOrNull { !it.done && it.compId != f.compId && (it.a == f.teamId || it.b == f.teamId) }

    /** The message that belongs to a farewell. */
    fun wrote(w: World, m: Message): Farewell? = if (m.from != OFFICE) null else w.farewells.lastOrNull { f -> f.status != OFF && w.players[f.playerId].handle.let { m.subject.startsWith("$it has stopped") || m.subject.startsWith("${whose(it)} farewell") } }

    /** The farewells a club has held or is about to hold, newest first. */
    fun ofClub(w: World, orgId: Int): List<Farewell> = w.farewells.filter { it.orgId == orgId && it.status in SET..PLAYED }.reversed()
    /** In a few words, for lists. */
    fun state(w: World, f: Farewell): String = when (f.status) {
        DRAFT -> "being planned"
        SET, READY -> "on ${Dates.format(f.start)}"
        PLAYED -> match(w, f)!!.let { fx -> "${Dates.format(fx.day)} · ${if (fx.winner == f.sideTeam) "won" else "lost"} ${max(fx.scoreA, fx.scoreB)}–${min(fx.scoreA, fx.scoreB)} · ${"%,d".format(f.crowd)} visitors" }
        else -> "called off"
    }
}
