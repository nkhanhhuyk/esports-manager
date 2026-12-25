package dev.uem.em.mgmt

import dev.uem.em.comp.RegionalCalendar
import dev.uem.em.comp.Season
import dev.uem.em.core.Dates
import dev.uem.em.game.BoxStore
import dev.uem.em.model.League
import dev.uem.em.model.Player
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.sim.Composites
import dev.uem.em.sim.Lineups
import dev.uem.em.sim.Ratings
import dev.uem.em.titles.Catalogue
import kotlinx.serialization.Serializable
import kotlin.math.max

/**
 * A club of yours that went up: into which league, with what money from it, and the players who played for the place (from
 * the box scores of the event that decided it; [counted] false: that event's box scores are gone, so the lineup of the day).
 * [amateur]: from the amateur leagues; else from the division below.
 */
@Serializable
class WentUp(val teamId: Int, val season: Int, val day: Int, val leagueId: Int, val grant: Double, val amateur: Boolean, val players: List<Int>, val compId: Int = -1, val counted: Boolean = true,
    val moments: MutableList<PioneerMoment> = ArrayList())

/** A first of a club that came from the amateur leagues (idea NF135): who of the [WentUp] squad played in it. Kinds: "win", "title", "worlds". */
@Serializable
class PioneerMoment(val kind: String, val day: Int, val compId: Int, val fixtureId: Int, val played: List<Int>, val counted: Boolean = true)

/**
 * The first season after going up (idea NF128, approved 25 Dec 2026): the squad that won the place beside a rebuild the club
 * can pay for. The league's backing, the agreements that run on and a professional's wages all count; the manager can hold on to
 * anybody and the rest is worked out again. A suggestion only: nothing is bid, signed or changed here.
 */
object FirstPro {
    private val WAYS_UP = setOf("amchamp", "promo", "amworld")

    /** Your club goes up a division on 1 January: who won the place is kept. */
    internal fun note(w: World, team: Team, league: League, grant: Double, amateur: Boolean) {
        val season = w.season + 1
        if (!w.isUserTeam(team.id) || team.parentId >= 0 || w.wentUp.any { it.teamId == team.id && it.season == season }) return
        // The event that decided it, first or second there (a promotion series can have two places): the amateur championship, the
        // promotion series, the World Amateur Finals, or the second league's own events; none when a whole country turned professional.
        val c = w.comps.filter { it.season == w.season && it.titleId == team.titleId && it.done && team.id in it.placements.take(2) &&
            (it.defKey.substringAfterLast(':') in WAYS_UP || !amateur && it.leagueId >= 0 && it.leagueId != league.id) }.maxByOrNull { Rankings.endDay(w, it) }
        val games = HashMap<Int, Int>()
        if (c != null) for (f in c.stages.flatMap { it.fixtureIds }.map { w.fixtures[it] }) if (f.done && (f.a == team.id || f.b == team.id)) {
            val side = if (f.a == team.id) 0 else 1
            for (g in BoxStore.get(w, f.id)?.games.orEmpty()) for (l in g.lines) if (l.team == side) games.merge(l.playerId, 1, Int::plus)
        }
        val order = team.lineup.filter { it >= 0 }
        val who = if (games.isEmpty()) order else games.keys.sortedWith(compareBy<Int> { order.indexOf(it).let { i -> if (i < 0) 99 else i } }.thenByDescending { games[it] })
        w.wentUp.add(WentUp(team.id, season, w.day, league.id, grant, amateur, who, c?.id ?: -1, games.isNotEmpty()))
    }

    /** What is known of a club's way up, while its first window in the new league is open; else null. */
    fun open(w: World, team: Team): WentUp? = w.wentUp.lastOrNull { it.teamId == team.id }?.takeIf { w.isUserTeam(team.id) && it.leagueId == team.leagueId && !Market.frozen(w) &&
        (it.season == w.season && Dates.month(w.day) == 1 && RegionalCalendar.open(w, team) || it.season == w.season + 1) }

    /** A player in a position. [from]: -1: at the club already, -2: a free agent, else the club that would have to sell them. */
    class Pick(val slot: Int, val player: Int, val from: Int, val wage: Double, val fee: Double, val bonus: Double, val level: Double)
    /** A lineup with what it costs: [wages] of the whole roster a year, [once] fees and bonuses, [left] on 31 December, [place] among the league's lineups by strength. */
    class Plan(val picks: List<Pick>, val wages: Double, val once: Double, val level: Double, val synergy: Double?, val chemistry: Double, val place: Int, val left: Double)
    /**
     * [income]: what the rest of the year brings before the players are paid; [free]: what is left of it and of the balance for new
     * players; [bar]: the league's average starter by position; [next]: what players whose agreement ends this year will ask for.
     */
    class View(val up: WentUp, val league: League, val clubs: Int, val balance: Double, val income: Double, val running: Double, val free: Double, val keep: Plan, val rebuild: Plan?, val bar: List<Double>, val next: List<Pair<Int, Double>>, val months: Int)

    private const val WIDTH = 700
    /** A new player has to be this much better than the one they replace, and each more so that the team is not torn up for nothing. */
    private const val BETTER = 1.0
    private const val TROUBLE = 0.4

    private class Option(val p: Player?, val level: Double, val wage: Double, val fee: Double, val bonus: Double, val import: Boolean, val new: Boolean) { val cost = wage + fee + bonus }
    private class State(val ids: IntArray, val opts: List<Option>, val score: Double, val cost: Double, val wage: Double, val imports: Int, val signs: Int)

    /** [held]: starters the manager wants to keep whatever happens; [no]: suggestions they turned down. */
    fun read(w: World, team: Team, up: WentUp, held: Set<Int> = emptySet(), no: Set<Int> = emptySet()): View {
        val t = Catalogue.get(team.titleId); val org = w.orgs[team.orgId]; val league = w.leagues[up.leagueId]
        val now = team.lineup.takeIf { it.size == t.teamSize && it.all { id -> id >= 0 && id in team.roster } } ?: Lineups.auto(w, team)
        fun level(p: Player, slot: Int) = Ratings.effectiveness(p, t, t.lineupRoles[slot])
        // Money until the end of the year, before this team's players are paid.
        val books = Economy.monthly(w, org)
        val paid = team.roster.sumOf { w.players[it].let { p -> p.salary / 12 * (if (p.loanFrom >= 0) 0.5 else 1.0) } }
        val months = (1..12).count { Dates.day(Dates.year(w.day) + (Dates.month(w.day) - 1 + it) / 12, (Dates.month(w.day) - 1 + it) % 12 + 1, 1) < Season.newYear(w.season) }.coerceAtLeast(1)
        val income = (1..months).sumOf { Economy.forecastNet(w, org, books.income - books.costs + paid, it) }
        val running = paid * 12
        // (A month of the other costs stays in the bank.)
        val free = max(0.0, org.balance + income - running * months / 12 - (books.costs - paid))
        val year = months / 12.0

        val rivals = league.teamIds.filter { it != team.id && w.teams[it].active }.map { w.teams[it] }
        fun power(level: Double, synergy: Double?) = level * (1 + (synergy ?: 0.0) / 100)
        fun synergy(line: List<Int>) = Composites.ofLineup(w, t, line)?.let { (it.second - 1) * 100 }
        val others = rivals.map { r -> power(Lineups.strength(w, r), synergy(r.lineup)) }
        val bar = List(t.teamSize) { slot -> rivals.mapNotNull { r -> r.lineup.getOrNull(slot)?.takeIf { it >= 0 }?.let { level(w.players[it], slot) } }.let { if (it.isEmpty()) 0.0 else it.average() } }

        fun plan(opts: List<Option>): Plan {
            val line = opts.map { it.p?.id ?: -1 }; val new = opts.filter { it.new }
            val lv = opts.sumOf { it.level } / t.teamSize; val syn = if (line.count { it >= 0 } >= 2) synergy(line) else null
            val wages = running + new.sumOf { it.wage }; val once = new.sumOf { it.fee + it.bonus }
            val tax = SalaryCap.taxCost(w, team, new.sumOf { it.wage })
            return Plan(opts.mapIndexed { i, o -> Pick(i, o.p?.id ?: -1, if (!o.new) -1 else if (o.p!!.teamId < 0) -2 else o.p.teamId, o.wage, o.fee, o.bonus, o.level) }, wages, once, lv, syn,
                if (line.count { it >= 0 } >= 2) Chemistry.lineup(w, team, line) else 0.0, others.count { it > power(lv, syn) } + 1, org.balance + income - running * year - new.sumOf { it.wage } * year - once - tax)
        }
        val own = List(t.teamSize) { slot -> w.players.getOrNull(now[slot]).let { p -> Option(p, p?.let { level(it, slot) } ?: 0.0, p?.salary ?: 0.0, 0.0, 0.0, p != null && Imports.isImport(w, p, team), false) } }

        // Who could come: better than the starter, willing, and within the money.
        val places = Deals.maxRoster(t.id) - team.roster.size
        val cap = Imports.cap(w, team); val foreign = team.roster.count { Imports.isImport(w, w.players[it], team) }
        val rules = SalaryCap.current(w, team); val hard = if (rules != null && rules.cap == SalaryCap.HARD && rules.capAmount > 0) rules.capAmount - SalaryCap.payroll(w, team) else Double.MAX_VALUE
        val pool = if (places <= 0 || free <= 0) emptyList() else w.players.filter { p -> p.titleId == t.id && !p.retired && p.id !in no && p.id !in team.roster && p.loanFrom < 0 && p.callUpFrom < 0 && p.preContractTeam < 0 &&
            Dates.ageAt(p.birth, w.day) >= t.minAge && (p.teamId < 0 || w.teams[p.teamId].orgId != team.orgId && Market.settled(w, p)) && Economy.expectedSalary(p, t.id, team.region) * 0.6 * year <= free }
        val asked = HashMap<Int, Option?>()
        fun terms(p: Player): Option? = asked.getOrPut(p.id) {
            val wage = Market.asking(w, team, p); val fee = if (p.teamId < 0) 0.0 else Market.price(w, p, w.teams[p.teamId], team)
            val bonus = if (p.teamId < 0) Clauses.Terms.usual(wage).signing else 0.0
            if (wage * year + fee + bonus > free || wage > hard || Ambitions.refusal(w, p, team, wage, false) != null) null
            else Option(p, 0.0, wage, fee, bonus, Imports.isImport(w, p, team), true)
        }
        val options = List(t.teamSize) { slot ->
            val mine = own[slot]
            if (mine.p != null && mine.p.id in held) return@List listOf(mine)
            val better = pool.mapNotNull { p -> if (t.lineup[slot] !in p.roles) null else level(p, slot).let { if (it > mine.level + BETTER) p to it else null } }.sortedByDescending { it.second }
                .take(400).mapNotNull { (p, lv) -> terms(p)?.let { Option(p, lv, it.wage, it.fee, it.bonus, it.import, true) } }
            // The two best offers at every price (two positions can want the same player).
            val out = ArrayList<Option>(); var rest = better.sortedWith(compareBy({ it.cost }, { -it.level }))
            repeat(2) { var top = 0.0; val front = rest.filter { o -> (o.level > top).also { if (it) top = o.level } }; out += thin(front, 14); rest = rest - front.toSet() }
            listOf(mine) + out
        }
        var beam = listOf(State(IntArray(0), emptyList(), 0.0, 0.0, 0.0, 0, 0))
        for (slot in 0 until t.teamSize) {
            val all = ArrayList<State>()
            for (s in beam) for (o in options[slot]) {
                val id = o.p?.id ?: -1; if (id >= 0 && id in s.ids) continue
                val n = if (o.new) 1 else 0; val cost = s.cost + (if (o.new) o.wage * year + o.fee + o.bonus else 0.0); val wage = s.wage + (if (o.new) o.wage else 0.0); val imp = s.imports + (if (o.new && o.import) 1 else 0)
                if (cost > free || wage > hard || s.signs + n > places || o.new && o.import && cap >= 0 && foreign + imp > cap) continue
                all.add(State(s.ids + id, s.opts + o, s.score + o.level - n * TROUBLE, cost, wage, imp, s.signs + n))
            }
            // Of two halves with as many imports, a dearer one has to be better.
            beam = all.groupBy { it.imports }.values.flatMap { g -> var top = -1.0; thin(g.sortedWith(compareBy({ it.cost }, { -it.score })).filter { s -> (s.score > top).also { if (it) top = s.score } }, WIDTH) }
        }
        val best = beam.sortedByDescending { it.score }.take(40).filter { it.signs > 0 }.map { it to plan(it.opts) }
            .maxByOrNull { (s, p) -> power(p.level, p.synergy) - s.signs * TROUBLE / t.teamSize }?.second
        val keep = plan(own)
        return View(up, league, rivals.size + 1, org.balance, income, running, free, keep, best?.takeIf { power(it.level, it.synergy) > power(keep.level, keep.synergy) }, bar,
            team.roster.map { w.players[it] }.filter { it.contractEnd == w.season && it.loanFrom < 0 }.map { it.id to Market.asking(w, team, it) }.sortedByDescending { it.second }, months)
    }

    /** At most [n] of a list, spread over it, with its last. */
    private fun <T> thin(l: List<T>, n: Int): List<T> = if (l.size <= n) l else List(n) { l[(it * (l.size - 1L) / (n - 1)).toInt()] }
}
