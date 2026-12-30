package dev.uem.em.mgmt

import dev.uem.em.core.Dates
import dev.uem.em.core.Rng
import dev.uem.em.core.clamp
import dev.uem.em.core.counted
import dev.uem.em.core.formatMoney
import dev.uem.em.core.whose
import dev.uem.em.data.GameData
import dev.uem.em.model.CompTier
import dev.uem.em.model.League
import dev.uem.em.model.Message
import dev.uem.em.model.News
import dev.uem.em.model.Org
import dev.uem.em.model.Team
import dev.uem.em.model.Trophy
import dev.uem.em.model.World
import dev.uem.em.sim.Lineups
import dev.uem.em.titles.Catalogue
import kotlinx.serialization.Serializable
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * An organisation that goes into a game or leaves one (World → Transfers → Organisations). [season]: the first one with the team, or without it.
 *
 * Into a game: [way] is the [Expansion.Way], [other] the club whose place it took, [amount] what it paid. Out of one: [way] says how it ended ([Exits.SAID]
 * until 1 January), [other] is the club that has the players and the place now, [place] the one that plays in the league instead when the team closed,
 * [amount] what a buyer paid. [why] is the first reason ([Exits.Why]), [text] the reasons in words, [want] the game they would rather be in.
 */
@Serializable
class OrgMove(
    val season: Int, val day: Int, val orgId: Int, val teamId: Int, val titleId: String, val out: Boolean, val leagueId: Int = -1, val country: String = "",
    var way: Int = 0, var other: Int = -1, var place: Int = -1, var amount: Double = 0.0, val why: String = "", val text: String = "", val want: String = "",
)

/**
 * Organisations run by the computer give teams up as well (the owner, 30 Dec 2026: "orgs can also pull out their teams from certain games and keep their
 * teams for other games ya. the reason they pull can be multiple diff reasons like financial problems, poor results, not enough fans, wanting to pursue other
 * games instead").
 *
 * On 22 November every organisation with more than one team looks at each of them ([reasons]). What speaks against a team adds up; titles, a good season and
 * years in the game speak for it, and nobody leaves the game they are at home in. Of those with enough reasons a few go ([FEWEST] to [MOST] over seven games),
 * which is news on the same day. Their players may agree with other clubs at once ([Deals.mayAgree]). On 1 January:
 *
 * * another organisation takes over the place with players and staff ([Expansion.winterParts]), at a lower price than a club that is not in a hurry, or
 * * a team of the past does, and the players stay together under its name ([PastPlaces.inherit]), or
 * * the team closes: its players are free, and the league gives the place to the best club below it.
 *
 * Your own organisation leaves a game only when you decide it ([give]).
 */
object Exits {
    const val SAID = 0
    const val SOLD = 1
    const val HEIR = 2
    const val CLOSED = 3

    /** How a player's time at a closed team ends. */
    const val TYPE = "released (team closed)"
    /** How many organisations leave a game in a winter, over seven games; at most [PER_GAME] from one and one from a league. */
    const val FEWEST = 5
    const val MOST = 11
    private const val PER_GAME = 3
    /** What the reasons have to add up to. */
    private const val ENOUGH = .7
    /** A place that has to go now costs less than one a club would sell. */
    const val CHEAPER = .6

    enum class Why(val label: String) {
        MONEY("Money"), INVESTOR("An investor left"), COST("Costs"), RESULTS("Results"), DOWN("Relegation"), NO_WAY("No way up"), FANS("Supporters"), FADING("Audience"), OTHER("Another team comes first"),
        WISH("Another game"), MANY("Too many games"), SPONSOR("Sponsor"), SQUAD("Players leave"), OWNERS("New plans"), FAR("Far from home"), LEAGUE("New league"), YOURS("Your decision")
    }

    class Reason(val why: Why, val weight: Double, val text: String, val want: String = "")
    /** A team and what speaks against it: [sum] with what speaks for it taken off. */
    class Case(val o: Org, val t: Team, val reasons: List<Reason>, val sum: Double)

    // ------------------------------------------------------------------ who is leaving

    /** The teams given up this winter whose end is still open, newest first. */
    fun open(w: World): List<OrgMove> {
        val out = ArrayList<OrgMove>()
        for (i in w.orgMoves.indices.reversed()) { val m = w.orgMoves[i]; if (m.season < w.season) break; if (m.out && m.way == SAID && w.teams[m.teamId].let { it.active && it.orgId == m.orgId }) out.add(m) }
        return out
    }

    /** What a team's organisation has said about giving it up, while it still plays (null: it goes on). */
    fun of(w: World, teamId: Int): OrgMove? {
        for (i in w.orgMoves.indices.reversed()) { val m = w.orgMoves[i]; if (m.season < w.season) return null; if (m.teamId == teamId && m.out && m.way == SAID && w.teams[teamId].active) return m }
        return null
    }
    fun leaving(w: World, teamId: Int): Boolean = teamId >= 0 && of(w, teamId) != null
    /** The team an organisation has given up this winter, whatever has become of it. */
    internal fun gaveUp(w: World, o: Org): OrgMove? {
        for (i in w.orgMoves.indices.reversed()) { val m = w.orgMoves[i]; if (m.season < w.season) return null; if (m.out && m.orgId == o.id) return m }
        return null
    }
    /** Whether the organisation has only just left the game: it does not come straight back. */
    internal fun left(w: World, o: Org, titleId: String): Boolean = gaveUp(w, o)?.titleId == titleId
    /** The game an organisation gave a team up for. */
    internal fun wants(w: World, o: Org): String = gaveUp(w, o)?.want ?: ""
    internal fun gone(w: World, t: Team): Boolean = gaveUp(w, w.orgs[t.orgId])?.teamId == t.id
    /** Whether an organisation gives up one of its teams this winter. */
    fun leaves(w: World, o: Org): Boolean = open(w).any { it.orgId == o.id }

    // ------------------------------------------------------------------ why

    /** What every look at the season needs, once. */
    internal class Look(val w: World) {
        /** This season's league series of every team, won and lost, and its place in the last table. */
        val now = HashMap<Int, IntArray>()
        val keep = PastPlaces.chosen(w)
        val owners = w.orgs.mapNotNullTo(HashSet()) { o -> o.ownerOrg.takeIf { it >= 0 } }
        private val fans = HashMap<Int, DoubleArray>()
        init {
            for (c in w.comps) {
                if (c.season != w.season || c.leagueId < 0) continue
                for (s in c.stages) for (r in s.standings) now.getOrPut(r.teamId) { intArrayOf(0, 0, 0) }.let { it[0] += r.w; it[1] += r.l }
                for ((i, id) in c.placements.withIndex()) now[id]?.let { it[2] = i + 1 }
            }
        }
        private val honours = HashMap<Int, Double>()
        /** How many clubs of the league have fewer supporters. */
        fun fewer(l: League, o: Org): Int = fans.getOrPut(l.id) { l.teamIds.map { w.orgs[w.teams[it].orgId].fans }.toDoubleArray() }.count { it < o.fans }
        /** What a real team had won before the career began ([HistoryBook.points]: a world title 12, a league title 2 to 4). */
        fun honours(t: Team): Double = if (!t.real || w.fictional) 0.0 else honours.getOrPut(t.id) { HistoryBook.forTeam(t.titleId, listOf(t.name, w.orgs[t.orgId].name)).sumOf { (e, won) -> HistoryBook.points(e.tier, e.prestige, won) } }
    }

    /** What a trophy says about a team: a world title most, a league's more than an open cup's. */
    private fun worth(w: World, x: Trophy): Double {
        val c = w.comps.getOrNull(x.compId) ?: return .2
        return if (c.defKey.endsWith(":playin")) .2 else when (c.tier) { CompTier.WORLDS -> 4.0; CompTier.INTERNATIONAL -> 2.0; CompTier.LEAGUE -> 1.0; else -> .2 }
    }

    /** Teams an organisation runs: professional first teams, and amateur clubs it started. */
    private fun first(t: Team) = Expansion.senior(t) || (AmateurJobs.amateur(t) && t.parentId < 0)
    private fun game(id: String) = Catalogue.get(id).name
    private fun land(cc: String) = GameData.countryInText(cc)

    /** The team an organisation is known for: titles first (what it won before the career too), then years, then how strong it is. It is never given up. */
    private fun heart(w: World, own: List<Team>, x: Look): Team = own.maxBy { t ->
        t.trophies.sumOf { worth(w, it) } + min(8.0, x.honours(t) / 5) + min(12, t.history.size) * .25 + (t.elo - 1500) / 200 + (if (Expansion.senior(t)) 1.5 else 0.0) + (if (w.leagues.getOrNull(t.leagueId)?.tier == 1) 1.0 else 0.0)
    }

    /** Every team the organisation could give up, with the reasons; [luck]: this winter's chance events (a sponsor, new owners). */
    internal fun cases(w: World, o: Org, x: Look, luck: Rng): List<Case> {
        val own = o.teams.map { w.teams[it] }.filter { it.nationalOf.isEmpty() && first(it) }
        if (own.size < 2 || own.none { Expansion.senior(it) } || o.id == w.userOrg || o.ownerOrg >= 0 || o.id in x.owners || o.closedSeason > 0) return emptyList()
        val sponsor = luck.chance(.05); val owners = luck.chance(.04); val investor = luck.chance(.04)
        val heart = heart(w, own, x)
        val b = Economy.monthly(w, o)
        val nets = own.associateWith { net(w, o, it, b, own) }
        val games = own.map { it.titleId }.distinct().size
        val weakest = own.filter { it !== heart }.minByOrNull { level(w, it) }
        val best = own.filter { Expansion.senior(it) }.maxByOrNull { it.trophies.sumOf { tr -> if (tr.season == w.season) worth(w, tr) else 0.0 } * 10 - (x.now[it.id]?.get(2) ?: 20) }
        val dear = own.filter { it !== heart }.minByOrNull { nets.getValue(it) }
        return own.filter { it !== heart }.mapNotNull { t ->
            if (own.count { Expansion.senior(it) && it !== t } == 0) return@mapNotNull null
            val r = reasons(w, o, t, x, b, nets.getValue(t), games, t === weakest, t === dear, best?.takeIf { it !== t }, sponsor && t === weakest, owners && t === weakest, investor && t === dear)
            val young = t.foundedDay >= 0 && w.day - t.foundedDay < 700
            if (r.isEmpty() || (young && r.none { it.why == Why.MONEY && it.weight >= .8 })) null else Case(o, t, r, (r.sumOf { it.weight } - bond(w, t, x)) * (if (t.id in x.keep) .5 else 1.0))
        }
    }

    private fun level(w: World, t: Team): Double = t.elo - (w.leagues.getOrNull(t.leagueId)?.teamIds?.map { w.teams[it].elo }?.average() ?: 1450.0) - (if (Expansion.senior(t)) 0.0 else 200.0)

    /** What a team brings in a year (the media, and its part of the sponsors) less what it costs. */
    private fun net(w: World, o: Org, t: Team, b: Economy.Breakdown, own: List<Team>): Double {
        val all = own.sumOf { Economy.divisionValue(w, it) }.coerceAtLeast(1.0)
        return (Economy.media(w, o, t) - Economy.running(w, t) + (b.revenue["Sponsorship"] ?: 0.0) * Economy.divisionValue(w, t) / all) * 12 - Economy.payroll(w, t)
    }

    /** What speaks for a team: titles, a good season, years in the game. */
    private fun bond(w: World, t: Team, x: Look): Double {
        val place = x.now[t.id]?.get(2) ?: 0
        return (if (t.trophies.any { it.season == w.season }) 1.2 else if (t.trophies.any { it.season == w.season - 1 }) .5 else 0.0) + (if (place in 1..3) .3 else 0.0) + min(.4, t.history.size * .04) + min(.4, x.honours(t) / 40)
    }

    private fun reasons(w: World, o: Org, t: Team, x: Look, b: Economy.Breakdown, net: Double, games: Int, weakest: Boolean, dear: Boolean, best: Team?, sponsor: Boolean, owners: Boolean, investor: Boolean): List<Reason> {
        val out = ArrayList<Reason>()
        val l = w.leagues.getOrNull(t.leagueId); val g = game(t.titleId); val cc = Amateur.home(w, t)
        val past = t.history.filter { it.leagueId >= 0 && it.compId < 0 }.takeLast(2).filter { it.season >= w.season - 2 }
        val now = x.now[t.id]
        val won = (now?.get(0) ?: 0) + (past.lastOrNull()?.w ?: 0); val lost = (now?.get(1) ?: 0) + (past.lastOrNull()?.l ?: 0)
        val share = if (won + lost >= 12) won.toDouble() / (won + lost) else .5
        // Money: an organisation in the red gives up what costs it most.
        if (o.distress > 0) out.add(Reason(Why.MONEY, min(1.5, .45 + .25 * o.distress) * (if (dear) 1.0 else .5), "The organisation is short of money and cannot keep all its teams."))
        else if (o.balance < b.costs * 3 && b.income < b.costs) out.add(Reason(Why.MONEY, if (dear) .6 else .25, "The organisation spends more than it earns and has little left."))
        if (investor) out.add(Reason(Why.INVESTOR, .75, "An investor has taken their money out of the organisation, which has to save now."))
        val cost = Economy.running(w, t) * 12 + Economy.payroll(w, t)
        if (net < -.05 * cost) out.add(Reason(Why.COST, min(.9, .15 - net / cost * 1.8), "The team costs ${formatMoney(-net)} a year more than it brings in."))
        else if (dear && net < .12 * cost) out.add(Reason(Why.COST, .3, "The team brings in hardly more than it costs."))
        // Sport.
        if (l != null) {
            if (share < .42) out.add(Reason(Why.RESULTS, min(.9, .1 + (.42 - share) * 2.4), "They won only $won of their last ${won + lost} league series."))
            else if (t.trophies.isEmpty() && t.history.size >= 5 && share < .52) out.add(Reason(Why.RESULTS, min(.6, .2 + .05 * (t.history.size - 4)), "In ${t.history.size} seasons they never won a title."))
            val before = past.lastOrNull()?.let { w.leagues.getOrNull(it.leagueId) }
            if (before != null && before.tier < l.tier && now?.get(2) != 1) out.add(Reason(Why.DOWN, .65, "They went down from the ${before.short} and did not come straight back."))
        } else if (t.foundedDay >= 0) ((w.day - t.foundedDay) / 365).let { if (it >= 2) out.add(Reason(Why.NO_WAY, .45 + .3 * (it - 2), "After ${counted(it, "season")} in the amateur leagues there is still no way up.")) }
        // People.
        val home = w.gamePop["${t.titleId}:$cc"] ?: 1.0
        if (home < .91) out.add(Reason(Why.FANS, min(.8, .3 + (.91 - home) * 5), "Fewer and fewer people in ${land(cc)} follow $g."))
        else if (l != null && l.teamIds.size >= 8) when (x.fewer(l, o)) {
            0 -> out.add(Reason(Why.FANS, .45, "No other club of the ${l.short} has so few supporters."))
            1 -> out.add(Reason(Why.FANS, .35, "Only one club of the ${l.short} has fewer supporters."))
        }
        val pop = w.gamePop[t.titleId] ?: 1.0
        if (pop < .92) out.add(Reason(Why.FADING, min(.6, (.95 - pop) * 3), "$g has fewer viewers than it once had."))
        // Other plans.
        if (best != null && share < .5) {
            val cup = best.trophies.filter { it.season == w.season && worth(w, it) >= 1 }.maxByOrNull { worth(w, it) }
            if (cup != null) out.add(Reason(Why.OTHER, .4, if (best.titleId == t.titleId) "All the money goes to ${best.name}, champions of ${cup.name}." else "All the money goes to their ${Catalogue.get(best.titleId).short} team, champions of ${cup.name}."))
        }
        if (weakest) {
            if (games >= 5) out.add(Reason(Why.MANY, .22 * (games - 3), "Teams in $games games were one too many: they want to do fewer things better."))
            if (o.distress == 0 && o.balance > b.costs * 8) {
                val here = Audience.index(w, t.titleId, o.country) * Economy.pop(t.titleId, GameData.regionOf(o.country))
                val there = w.titles.filter { Expansion.free(w, o, it) }.maxByOrNull { Audience.index(w, it, o.country) * Economy.pop(it, GameData.regionOf(o.country)) }
                val more = there?.let { Audience.index(w, it, o.country) * Economy.pop(it, GameData.regionOf(o.country)) } ?: 0.0
                if (there != null && more > here * 1.25) out.add(Reason(Why.WISH, min(.6, .3 * Expansion.bold(o) + (more / here - 1.25) * .3), "They would rather be in ${game(there)}, which more people in ${land(o.country)} follow.", there))
            }
        }
        if (sponsor) o.sponsors.maxByOrNull { it.perMonth }?.let { out.add(Reason(Why.SPONSOR, .75, "${it.name}, the sponsor behind the team, stops paying for it.")) }
        val gone = t.lineup.count { id -> w.players.getOrNull(id)?.let { p -> p.preContractTeam >= 0 && p.preContractTeam != t.id && w.teams[p.preContractTeam].orgId != o.id } == true }
        if (gone >= 2) out.add(Reason(Why.SQUAD, .3 * (gone - 1), "${if (gone >= t.lineup.size) "All" else NUMBERS.getOrElse(gone) { "$gone" }} of the ${NUMBERS.getOrElse(t.lineup.size) { "${t.lineup.size}" }.lowercase()} starters have signed for other clubs."))
        if (owners) out.add(Reason(Why.OWNERS, .75, "The owners want fewer teams and more time for each of them."))
        if (cc != o.country && share < .5 && o.teams.any { it != t.id && w.teams[it].let { s -> s.titleId == t.titleId && first(s) } }) out.add(Reason(Why.FAR, .35, "A second team so far from home did not work out."))
        if (l != null && l.predecessors.size >= 2 && l.since >= w.season - 1) out.add(Reason(Why.LEAGUE, .35, "The new ${l.short} costs them more than the league they came from."))
        return out.sortedByDescending { it.weight }
    }

    private val NUMBERS = listOf("None", "One", "Two", "Three", "Four", "Five", "Six")

    // ------------------------------------------------------------------ 22 November

    /** Who gives up a team at the end of this season. */
    fun reviewParts(w: World): Sequence<Unit> = sequence {
        val rng = Rng.derive(w.seed, "leaving games", w.season)
        val x = Look(w)
        yield(Unit)
        val all = ArrayList<Case>()
        for ((i, o) in w.orgs.withIndex()) { val some = cases(w, o, x, rng); all.addAll(some); if (some.isNotEmpty() || i % 200 == 199) yield(Unit) }
        for (c in chosen(w, all, rng)) say(w, c)
    }

    /**
     * The draw: the more speaks against a team, the likelier. Of its reasons one is given first, by weight; one that has been heard this winter counts less the
     * next time, so that a winter has more than one story.
     */
    internal fun chosen(w: World, all: List<Case>, rng: Rng): List<Case> {
        val left = all.filter { it.sum > ENOUGH }.toMutableList()
        val aim = (rng.int(FEWEST, MOST) * w.titles.size / 7.0).roundToInt().coerceAtLeast(1)
        val out = ArrayList<Case>(); val heard = HashMap<Why, Int>()
        while (out.size < aim && left.isNotEmpty()) {
            val c = rng.weighted(left) { (it.sum - ENOUGH + .1).pow(1.5) * .6.pow(heard[it.reasons[0].why] ?: 0) }
            left.remove(c)
            if (out.any { it.o.id == c.o.id } || out.count { it.t.titleId == c.t.titleId } >= PER_GAME || (c.t.leagueId >= 0 && out.any { it.t.leagueId == c.t.leagueId })) continue
            val lead = rng.weighted(c.reasons.filter { it.weight >= .35 }.ifEmpty { c.reasons.take(1) }) { it.weight.pow(1.5) * .45.pow(heard[it.why] ?: 0) }
            out.add(Case(c.o, c.t, listOf(lead) + (c.reasons - lead), c.sum)); heard.merge(lead.why, 1, Int::plus)
        }
        return out
    }

    private fun say(w: World, c: Case) {
        val o = c.o; val t = c.t; val first = c.reasons[0]
        // The second reason is told as well when it weighs something, and the game they would rather be in always.
        val told = listOf(first) + listOfNotNull(c.reasons.drop(1).firstOrNull { it.why == Why.WISH } ?: c.reasons.getOrNull(1)?.takeIf { it.weight >= .3 })
        val m = OrgMove(w.season + 1, w.day, o.id, t.id, t.titleId, true, t.leagueId, Amateur.home(w, t), why = first.why.name, text = told.joinToString(" ") { it.text }, want = told.firstNotNullOfOrNull { it.want.ifEmpty { null } } ?: "")
        w.orgMoves.add(m)
        if (first.why == Why.SPONSOR) o.sponsors.maxByOrNull { it.perMonth }?.let { o.sponsors.remove(it) }
        if (first.why == Why.INVESTOR && o.balance > 0) Economy.ledger(w, o, "ownership", -o.balance * .25, "An investor left")
        w.news.add(News(w.day, head(w, m), "${m.text} ${rest(w, o, t)} ${then(w, t)}".trim(), listOf(t.id)))
        if (t.leagueId >= 0 && w.leagues[t.leagueId].teamIds.any { w.isUserTeam(it) }) w.inbox.add(Message(w.day, w.leagues[t.leagueId].short, "Leaving your league: ${t.name}", "${m.text} ${then(w, t)}"))
    }

    /** "Cloud9 leave Counter-Strike 2", or the team by name when others of the organisation stay in the game. */
    fun head(w: World, m: OrgMove): String {
        val o = w.orgs[m.orgId]; val t = w.teams[m.teamId]
        val sisters = o.teams.any { it != t.id && w.teams[it].let { s -> s.titleId == t.titleId && first(s) } }
        return if (sisters) "${o.name} give up ${t.name}" else if (m.why == Why.MONEY.name) "${o.name} close their ${Catalogue.get(t.titleId).short} team" else "${o.name} leave ${game(t.titleId)}"
    }

    private fun list(all: List<String>) = if (all.size < 2) all.joinToString("") else all.dropLast(1).joinToString(", ") + " and " + all.last()
    /** What the organisation still plays. */
    private fun rest(w: World, o: Org, t: Team): String {
        val games = o.teams.map { w.teams[it] }.filter { it.id != t.id && it.nationalOf.isEmpty() && Expansion.senior(it) }.map { game(it.titleId) }.distinct()
        return if (games.isEmpty()) "" else "They play on in ${list(games)}."
    }
    private fun then(w: World, t: Team) = if (t.leagueId >= 0) "Another organisation can take over the team until New Year. If none does, its players are free on 1 January." else "The players are free on 1 January."

    // ------------------------------------------------------------------ 1 January

    /** The new season has begun: teams nobody bought go to a team of the past, or close and leave their place to somebody else. */
    fun settle(w: World) {
        val rng = Rng.derive(w.seed, "closing teams", w.season)
        val moved = HashMap<Int, Int>()
        for (m in w.orgMoves.filter { it.out && it.way == SAID && it.season <= w.season }) {
            val t = w.teams[m.teamId]
            // (Sold with everything it has, or gone some other way in the meantime.)
            if (!t.active || t.orgId != m.orgId) { m.way = SOLD; m.other = if (t.active) t.id else -1; continue }
            val o = w.orgs[m.orgId]; val l = w.leagues.getOrNull(t.leagueId)
            val squad = t.roster.count { w.players[it].let { p -> p.teamId == t.id && !p.retired && p.loanFrom < 0 && p.contractEnd >= w.season } }
            val heir = if (l != null && squad >= Catalogue.get(t.titleId).teamSize && rng.chance(.4)) PastPlaces.inherit(w, l, t, rng) else null
            if (heir != null) {
                m.way = HEIR; m.other = heir.id; moved[t.id] = heir.id
                left(w, m, "Its players and its place in ${l!!.name} went to ${heir.name}")
                w.news.add(News(w.day, "${heir.name} are back in the ${l.short}", "${o.name} have left ${game(t.titleId)}, but the team stays together: ${heir.name} take over the players, the staff and the place in ${l.name}.", listOf(heir.id, t.id)))
            } else {
                val names = t.roster.map { w.players[it] }.filter { it.teamId == t.id && !it.retired && it.loanFrom < 0 }.sortedByDescending { it.ca }.map { it.handle }
                val severance = t.roster.map { w.players[it] }.filter { it.teamId == t.id && it.loanFrom < 0 && it.contractEnd >= w.season }.sumOf { it.salary } * .15
                close(w, t)
                m.way = CLOSED
                if (severance > 0) Economy.ledger(w, o, "severance", -severance, "Closing the ${Catalogue.get(t.titleId).short} team")
                val up = l?.takeIf { it.tier == 1 }?.let { fill(w, it) }
                m.place = up?.id ?: -1
                left(w, m, "The team closed")
                w.news.add(News(w.day, "${o.name} have left ${game(t.titleId)}", listOf(
                    if (names.isEmpty()) "None of the players was still under contract." else if (names.size == 1) "${names[0]} is a free agent now." else "${list(names)} are free agents now.",
                    if (up != null) "${up.name} get the place in the ${l.short}." else if (l != null) "The place in the ${l.short} goes to an amateur club." else "").filter { it.isNotEmpty() }.joinToString(" "), listOfNotNull(t.id, up?.id)))
            }
            // Whoever came for this game goes with it.
            val games = games(w, o)
            if (o.teams.none { w.teams[it].let { s -> s.titleId == t.titleId && first(s) } }) Supporters.setTotal(o, o.fans * (1 - .35 / (games + 1)))
            if (o.id == w.userOrg) w.inbox.add(Message(w.day, "Board", "${t.name}: closed", if (heir != null) "${heir.name} have taken over the team." else "Nobody took the team over. Its players are free agents now."))
        }
        if (moved.isNotEmpty()) PastPlaces.follow(w, moved)
    }

    private fun games(w: World, o: Org): Int = o.teams.map { w.teams[it] }.filter { first(it) }.map { it.titleId }.distinct().size

    /** Another organisation has taken the team over ([Expansion.start]); the one that gave it up goes on with its other teams. */
    internal fun sold(w: World, m: OrgMove, team: Team, l: League, cost: Double) {
        val seller = w.orgs[m.orgId]; val buyer = w.orgs[team.orgId]; val from = w.teams[m.teamId]
        m.way = SOLD; m.other = team.id; m.amount = cost
        left(w, m, "Its players and its place in ${l.name} went to ${team.name}")
        val games = games(w, seller) + 1
        Supporters.setTotal(buyer, buyer.fans + seller.fans * .2 / games)
        Supporters.setTotal(seller, seller.fans * (1 - .3 / games))
        if (seller.id == w.userOrg) w.inbox.add(Message(w.day, "Board", "${from.name}: sold", "${team.name} take over the place in the ${l.short} with the players and the staff, and pay ${formatMoney(cost)}."))
    }

    /** What stands on the page of a team that was given up. */
    private fun left(w: World, m: OrgMove, how: String) {
        val t = w.teams[m.teamId]
        t.dataNote = "${whose(w.orgs[m.orgId].name)} team until the ${m.season - 1} season. ${m.text} $how"
    }

    /** The team stops: its players and its staff are free, its second team closes with it. */
    private fun close(w: World, t: Team) {
        Academies.of(w, t)?.let { Academies.close(w, it, TYPE) }
        for (pid in t.roster.toList()) w.players[pid].let { p -> if (p.teamId == t.id && !p.retired) { if (p.loanFrom >= 0) Deals.loanBack(w, p) else Market.leave(w, p, TYPE) } }
        for (p in w.players) if (p.loanFrom == t.id) { p.loanFrom = -1; p.loanPrice = 0.0 }
        w.loansOut = null
        for (s in Staffing.members(w, t)) Staffing.release(w, s, "team closed", severance = false)
        w.leagues.getOrNull(t.leagueId)?.teamIds?.remove(t.id)
        t.leagueId = -1; t.active = false; t.kind = ""; t.manualLineup = false
        t.roster.clear(); t.lineup = Lineups.auto(w, t)
    }

    /** A free place in a top league: the best club of the leagues below, else the best amateur club at home there. (Lower leagues: [Circuits.rebalance].) */
    private fun fill(w: World, l: League): Team? {
        val up = dev.uem.em.comp.Leagues.candidates(w, l, 1).firstOrNull()
        if (up != null) {
            up.dataNote = "Took over a free place in the ${l.short} before the ${w.season} season"
            dev.uem.em.comp.Season.moveTeam(w, up, l)
            Career.moved(w, up, true, l.short)
            return up
        }
        return Circuits.next(w, l)?.also { Circuits.promote(w, it, l, "took over a free place in the ${l.short} (${w.season})") }
    }

    // ------------------------------------------------------------------ your organisation

    /** Why you cannot give a team up, or null. */
    fun blocked(w: World, t: Team): String? {
        val o = w.orgs[t.orgId]
        return when {
            !w.isUserTeam(t.id) || !first(t) -> "Only teams of your own organisation can be given up."
            !Roles.can(w, "expansion") -> "Your job does not include decisions about whole teams."
            o.teams.none { it != t.id && Expansion.senior(w.teams[it]) } -> "It is the only professional team of the organisation."
            Dates.month(w.day) == 1 && Dates.dom(w.day) == 1 -> "The new year begins today. Decide tomorrow."
            else -> null
        }
    }

    /** You give a team up at the end of the season. The answer to show. */
    fun give(w: World, t: Team): String {
        blocked(w, t)?.let { return it }
        if (leaving(w, t.id)) return "${t.name} play until the end of the year."
        val m = OrgMove(w.season + 1, w.day, t.orgId, t.id, t.titleId, true, t.leagueId, Amateur.home(w, t), why = Why.YOURS.name, text = "The organisation decided to give the team up.")
        w.orgMoves.add(m)
        w.news.add(News(w.day, head(w, m), "${rest(w, w.orgs[t.orgId], t)} ${then(w, t)}".trim(), listOf(t.id)))
        return "${t.name} play until the end of the year. ${then(w, t)}"
    }

    /** You change your mind before New Year. */
    fun stay(w: World, t: Team): String {
        val m = of(w, t.id)?.takeIf { it.why == Why.YOURS.name } ?: return "Nothing was decided."
        w.orgMoves.remove(m)
        w.news.add(News(w.day, "${t.name} go on", "${w.orgs[t.orgId].name} keep their ${Catalogue.get(t.titleId).short} team after all.", listOf(t.id)))
        return "${t.name} go on. Players who have agreed with another club leave all the same."
    }

    /** An organisation's moves, newest first. */
    fun ofOrg(w: World, o: Org): List<OrgMove> = w.orgMoves.filter { it.orgId == o.id }.asReversed()
}
