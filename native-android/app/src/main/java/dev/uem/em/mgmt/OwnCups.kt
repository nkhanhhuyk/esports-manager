package dev.uem.em.mgmt

import dev.uem.em.comp.Season
import dev.uem.em.core.Dates
import dev.uem.em.core.Rng
import dev.uem.em.core.clamp
import dev.uem.em.core.counted
import dev.uem.em.core.formatMoney
import dev.uem.em.core.typedName
import dev.uem.em.core.whose
import dev.uem.em.data.Cities
import dev.uem.em.data.GameData
import dev.uem.em.model.CompTier
import dev.uem.em.model.Competition
import dev.uem.em.model.Message
import dev.uem.em.model.News
import dev.uem.em.model.Org
import dev.uem.em.model.Stage
import dev.uem.em.model.StageType
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue
import kotlinx.serialization.Serializable
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/** A club you asked to a cup of yours: the start money offered, and its answer ([OwnCups.ASKED], [OwnCups.COMING], [OwnCups.NOT], given on [answer]). */
@Serializable
class CupGuest(val team: Int, val fee: Double, var status: Int = OwnCups.ASKED, val answer: Int = 0, var why: String = "")

/** A company that wants to pay for a cup: a sum, more when the seats are full ([bonus]), and perhaps its name in front of the cup's ([title]). */
@Serializable
class CupSponsor(val name: String, val industry: String, val sum: Double, val bonus: Double = 0.0, val title: Boolean = false)

/** An edition that is over. [prize] is the part of the costs that went to the clubs as prize money, [won] what your own club got of it. */
@Serializable
class CupYear(
    val season: Int, val titleId: String, val compId: Int, val clubs: List<Int>, val crowd: Int, val seats: Int, val income: Double, val costs: Double,
    val prize: Double = 0.0, val won: Double = 0.0, val sponsor: String = "", val fans: Double = 0.0, val renown: Double = 0.0, val lines: List<CupLine> = emptyList(),
)

/** One line of a cup's accounts. */
@Serializable
class CupLine(val what: String, val sum: Double)

/** A cup your organisation holds itself ([OwnCups]): what you decided, whom you asked, and the editions so far. */
@Serializable
class OwnCup(
    val id: Int,
    val orgId: Int,
    var name: String,
    var titleId: String,
    /** Which weekend: index into [OwnCups.DATES]. */
    var date: Int = 1,
    /** How many clubs, yours included: 4 or 8. */
    var size: Int = 4,
    /** Index into [OwnCups.HALLS]. */
    var hall: Int = 4,
    /** Price of a ticket for a day. */
    var ticket: Double = 20.0,
    var prize: Double = 50_000.0,
    /** What you offer the clubs, as a share of what they ask for: index into [OwnCups.PURSES]. */
    var purse: Int = 1,
    var status: Int = OwnCups.PLANNED,
    /** First day of the edition that is being prepared or played (0: none). */
    var start: Int = 0,
    val guests: MutableList<CupGuest> = ArrayList(),
    val offers: MutableList<CupSponsor> = ArrayList(),
    var sponsor: CupSponsor? = null,
    /** The staff ask clubs until the field is full. */
    var staff: Boolean = false,
    /** It is held every year without asking you. */
    var yearly: Boolean = false,
    var compId: Int = -1,
    /** People in the hall, day by day. */
    val crowds: MutableList<Int> = ArrayList(),
    val book: MutableList<CupLine> = ArrayList(),
    /** How well known it is, 0 to 100. */
    var renown: Double = 0.0,
    val years: MutableList<CupYear> = ArrayList(),
)

/**
 * A cup of your own (number 11 of the owner's choice of 30 Dec 2026): your organisation invites clubs to a tournament on a free weekend, usually before a split begins. You choose the game,
 * the weekend, four or eight clubs, the hall, the price of a ticket and the prize money, and ask the clubs. Each has its price and its own opinion of your cup; they answer within a few days.
 * Companies offer money for their name on it.
 *
 * It is played as a real competition ([Competition.customId]): your matches can be watched and played like any other. It counts for nothing but itself: no points, no coefficient. What it brings is
 * money (or it costs some), new supporters, matches for your squad, and a name: a cup with good clubs and a full hall is better known next year, so bigger clubs come for less.
 */
object OwnCups {
    /** Nothing sent out yet: everything can be changed. */
    const val PLANNED = 0
    /** Clubs have been asked. */
    const val ASKING = 1
    /** The field is complete: it is played, or about to be. */
    const val SET = 2

    const val ASKED = 0
    const val COMING = 1
    const val NOT = 2

    /** Cups have numbers of their own among the competitions somebody made ([Competition.customId]). */
    private const val BASE = 1_000_000
    /** How long before the start the clubs have to know. */
    const val LEAD = 14
    /** The field is closed so many days before the first match. */
    private const val CLOSES = 5
    /** The least number of days between two editions. */
    private const val APART = 240
    private const val OFFICE = "Cup office"
    private const val LEDGER = "own-cup"

    /** A weekend: its last day is the Sunday on or before this date (in January the date itself: the season begins days later). */
    class Weekend(val name: String, val month: Int, val dom: Int, val sunday: Boolean = true)
    val DATES = listOf(
        Weekend("before the season", 1, 6, sunday = false), Weekend("before the second split", 3, 21),
        Weekend("before the last split", 7, 18), Weekend("after the season", 11, 20),
    )

    /** A place to play in. [venue]: the level your own venue needs (0: a rented one). Costs are for a day. */
    class Hall(val name: String, val seats: Int, val cost: Double, val venue: Int)
    val HALLS = listOf(
        Hall("Your studio", 400, 500.0, 1), Hall("Your arena", 3_500, 3_000.0, 2), Hall("Your stadium", 15_000, 9_000.0, 3),
        Hall("A gaming café", 120, 300.0, 0), Hall("A rented club hall", 600, 3_500.0, 0), Hall("A rented arena", 4_000, 24_000.0, 0), Hall("A rented big arena", 12_000, 75_000.0, 0),
    )
    val TICKETS = listOf(0.0, 10.0, 20.0, 35.0, 50.0, 80.0)
    val PRIZES = listOf(0.0, 10_000.0, 25_000.0, 50_000.0, 100_000.0, 250_000.0, 500_000.0, 1_000_000.0)
    val PURSES = listOf(0.5 to "Half of what they ask", 1.0 to "What they ask", 1.25 to "A quarter more", 1.5 to "Half as much again")

    fun of(w: World, id: Int): OwnCup? = w.ownCups.firstOrNull { it.id == id }
    /** The cups of the organisation you run. */
    fun mine(w: World): List<OwnCup> = if (w.userOrg < 0) emptyList() else w.ownCups.filter { it.orgId == w.userOrg }
    /** Whether a competition is such a cup (a farewell match has numbers of its own above them). */
    fun isCup(c: Competition): Boolean = c.customId >= BASE && !Farewells.isMatch(c)
    fun cupOf(w: World, c: Competition): OwnCup? = if (c.customId < BASE) null else of(w, c.customId - BASE)

    private fun econ(o: Org) = 0.4 + GameData.economy(o.region)
    /** Your first team in the game: it plays in the cup. */
    fun host(w: World, c: OwnCup): Team? = w.orgs[c.orgId].teams.map { w.teams[it] }.filter { it.titleId == c.titleId && Expansion.senior(it) }.let { l -> l.firstOrNull { Amateur.home(w, it) == w.orgs[c.orgId].country } ?: l.firstOrNull() }
    /** Whether you can plan another one: one for each game you play. */
    fun more(w: World): Boolean = blocked(w) == null && games(w, w.orgs[w.userOrg]).any { id -> mine(w).none { it.titleId == id } }
    fun games(w: World, o: Org): List<String> = w.titles.filter { id -> o.teams.any { w.teams[it].let { t -> t.titleId == id && Expansion.senior(t) } } }
    fun country(w: World, c: OwnCup): String = host(w, c)?.let { Amateur.home(w, it) }?.ifEmpty { null } ?: w.orgs[c.orgId].country

    // ------------------------------------------------------------------ days and halls

    /** Four clubs need two days, eight three. */
    fun days(c: OwnCup): Int = if (c.size == 8) 3 else 2
    private fun start(date: Int, year: Int, days: Int): Int = DATES[date].let { x -> val d = Dates.day(year, x.month, x.dom); (if (x.sunday) d - Dates.dow(d) else d) - days + 1 }
    /** The first day of the next edition on a weekend: the clubs need two weeks to plan it, and a cup is held once a year. */
    fun next(w: World, c: OwnCup, date: Int = c.date): Int {
        val from = max(w.day + LEAD, c.years.lastOrNull()?.let { w.comps.getOrNull(it.compId) }?.let { it.startDay + APART } ?: 0)
        return (Dates.year(from)..Dates.year(from) + 1).map { start(date, it, days(c)) }.first { it >= from }
    }
    fun first(w: World, c: OwnCup): Int = if (c.start > 0) c.start else next(w, c)
    fun last(w: World, c: OwnCup): Int = first(w, c) + days(c) - 1
    /** The day the field is closed: five days before, and never before New Year for a cup in January (the new season's squads come). */
    fun closes(w: World, c: OwnCup): Int = first(w, c).let { max(it - CLOSES, Dates.day(Dates.year(it), 1, 1)) }

    /** The halls to choose from: your own venue, and the ones to rent. */
    fun halls(o: Org): List<Int> = HALLS.indices.filter { HALLS[it].venue == 0 || HALLS[it].venue == o.venue }
    fun hall(w: World, c: OwnCup): Hall = HALLS[if (c.hall in halls(w.orgs[c.orgId]) || c.status == SET) c.hall else 4]
    /** Hall, stage, referees and broadcast for a day. */
    fun dayCost(w: World, c: OwnCup): Double = dayCost(w.orgs[c.orgId], hall(w, c))
    fun dayCost(o: Org, h: Hall): Double = round((h.cost + 600 + h.seats * 8) * econ(o))
    private fun round(x: Double) = (x / 1000).roundToInt() * 1000.0

    // ------------------------------------------------------------------ what clubs think of it

    /** How big a club is, 0 to 100: its name, and how strong this team is. */
    fun stature(w: World, t: Team): Double = 0.6 * w.orgs[t.orgId].rep + 0.4 * clamp((t.elo - 1250) / 6.5, 0.0, 100.0)
    /** How much a cup draws, 0 to 100: its host's name, its own, and the prize money. */
    fun pull(w: World, c: OwnCup): Double = 0.45 * w.orgs[c.orgId].rep + 0.35 * c.renown + 20 * ln(1 + c.prize / 20_000) / ln(51.0)

    /** The journey for team and staff, which the host pays. */
    private fun trip(from: String, to: String): Double = if (from == to) 1_500.0 else if (GameData.countries[from]?.region == GameData.countries[to]?.region) 4_000.0 else if (GameData.continentOf(from) == GameData.continentOf(to)) 7_000.0 else 17_000.0
    /** What a club asks for: more the bigger it is, less when the cup has a name and good prize money; and the journey. */
    fun asks(w: World, c: OwnCup, t: Team): Double {
        val price = 1_100 * exp(stature(w, t) / 24) * clamp(1.35 - pull(w, c) / 95, 0.3, 1.3) - 0.35 * c.prize / c.size
        return round(max(0.0, price) + trip(Amateur.home(w, t), country(w, c)))
    }
    fun offered(w: World, c: OwnCup, t: Team): Double = round(asks(w, c, t) * PURSES[c.purse.coerceIn(PURSES.indices)].first)

    /** How likely a club comes for what you offer, 0 to 1. */
    fun chance(w: World, c: OwnCup, t: Team): Double {
        val home = country(w, c); val from = Amateur.home(w, t)
        val near = if (from == home) 0.1 else if (GameData.countries[from]?.region == GameData.countries[home]?.region) 0.06 else if (GameData.continentOf(from) == GameData.continentOf(home)) 0.0 else -0.12
        val known = if (c.years.any { t.id in it.clubs }) 0.12 else 0.0
        val money = when (c.purse) { 0 -> -0.3; 1 -> 0.0; 2 -> 0.1; else -> 0.16 }
        return clamp(0.68 + (pull(w, c) - stature(w, t)) / 75 + near + known + money, 0.03, 0.96)
    }
    fun chanceText(x: Double) = when { x >= 0.8 -> "very likely"; x >= 0.6 -> "likely"; x >= 0.4 -> "open"; x >= 0.2 -> "unlikely"; else -> "hardly" }

    /** The clubs that play elsewhere on the days of the cup (with a day before and after), and what they play. */
    fun busy(w: World, c: OwnCup): Map<Int, Competition> {
        val from = first(w, c) - 1; val to = last(w, c) + 1
        val out = HashMap<Int, Competition>()
        for (d in from..to) for (id in w.schedule[d].orEmpty()) w.fixtures[id].let { f -> if (!f.done && f.compId != c.compId) { out.putIfAbsent(f.a, w.comps[f.compId]); out.putIfAbsent(f.b, w.comps[f.compId]) } }
        // Whoever may still be in a competition whose next stage falls on these days.
        for (x in w.comps) if (x.status < 2 && x.titleId == c.titleId && x.id != c.compId) {
            val on = if (x.status == 1) x.stages.withIndex().any { (i, s) -> i > x.current && s.startDay in from - 9..to } else x.leagueId >= 0 && x.startDay in from until to
            if (on) for (t in if (x.status == 1) x.teamIds else w.leagues[x.leagueId].teamIds) out.putIfAbsent(t, x)
        }
        return out
    }
    /** What your own team plays in on these days, or null. */
    fun clash(w: World, c: OwnCup): Competition? = host(w, c)?.let { busy(w, c)[it.id] }

    /** The clubs that can be asked, the best first: full teams of the game that are not yours, not asked yet and free on these days. */
    fun candidates(w: World, c: OwnCup): List<Team> {
        val size = Catalogue.get(c.titleId).teamSize
        val asked = c.guests.mapTo(HashSet()) { it.team }
        val busy = busy(w, c)
        return w.teams.filter { t -> t.titleId == c.titleId && t.active && t.parentId < 0 && t.nationalOf.isEmpty() && t.kind != Circuits.COLLEGIATE && t.kind != Circuits.GC && t.orgId != c.orgId && t.orgId != w.userOrg && t.id !in asked && t.id !in busy && t.roster.size >= size }.sortedByDescending { it.elo }
    }

    // ------------------------------------------------------------------ planning

    /** Why your organisation cannot hold a cup, or null. */
    fun blocked(w: World): String? = when {
        w.userOrg < 0 -> "You need a club first."
        !Roles.can(w, "finance") -> Roles.denyReason(w, "finance")
        games(w, w.orgs[w.userOrg]).isEmpty() -> "${w.orgs[w.userOrg].name} have no team to play in it."
        else -> null
    }

    /** A new cup with sensible choices for the organisation's size. */
    fun plan(w: World, titleId: String? = null): OwnCup? {
        if (blocked(w) != null) return null
        val o = w.orgs[w.userOrg]
        val game = titleId ?: games(w, o).let { g -> g.firstOrNull { id -> mine(w).none { it.titleId == id } } ?: g.first() }
        val c = OwnCup((w.ownCups.maxOfOrNull { it.id } ?: 0) + 1, o.id, name(w, o), game, renown = clamp(o.rep / 6, 2.0, 16.0))
        w.ownCups.add(c)
        // The next weekend that leaves a month for the invitations.
        c.date = DATES.indices.minBy { i -> next(w, c, i).let { if (it >= w.day + 28) it else it + 1000 } }
        // As much prize money as the cup can carry, then the hall and the ticket that bring people in without costing much.
        val most = -clamp(o.balance * 0.015, 3_000.0, 60_000.0)
        for (p in PRIZES.drop(1).reversed()) {
            c.prize = p
            val (h, ticket, sum) = halls(o).flatMap { h -> TICKETS.drop(1).map { h to it } }.map { (h, ticket) -> c.hall = h; c.ticket = ticket; Triple(h, ticket, estimate(w, c)) }.maxBy { it.third.result + it.third.visitors * 8 }
            c.hall = h; c.ticket = ticket
            if (sum.result >= most) break
        }
        return c
    }

    private fun name(w: World, o: Org): String {
        val town = w.ownClubs.firstOrNull { it.orgId == o.id }?.town.orEmpty()
        val used = w.ownCups.mapTo(HashSet()) { it.name }
        return (listOf("${o.name} Invitational", if (town.isEmpty()) "${o.short} Cup" else "$town Cup", "${o.name} Open") + (2..99).map { "${o.name} Cup $it" }).map { it.take(40) }.first { it !in used }
    }

    /** The cup's name, its game, weekend and size stand once clubs have been asked. */
    fun open(c: OwnCup) = c.status == PLANNED

    fun rename(w: World, c: OwnCup, text: String) { if (open(c)) c.name = typedName(text).take(40) }

    /** You ask a club, for the start money you chose. */
    fun invite(w: World, c: OwnCup, t: Team): Academies.Result {
        val no = refuses(w, c, t); if (no != null) return Academies.Result(false, no)
        begin(w, c)
        val rng = rng(w, c, t.id)
        c.guests.add(CupGuest(t.id, offered(w, c, t), answer = min(w.day + rng.int(2, 5), closes(w, c))))
        return Academies.Result(true, "${t.name} are asked. They answer in a few days.")
    }

    fun places(c: OwnCup): Int = c.size - 1 - c.guests.count { it.status != NOT }

    private fun refuses(w: World, c: OwnCup, t: Team): String? {
        val o = w.orgs[c.orgId]
        return when {
            c.status == SET -> "The field is complete."
            c.name.isBlank() -> "Give the cup a name first."
            places(c) <= 0 -> "All ${c.size} places are taken or asked for."
            c.guests.any { it.team == t.id } -> "${t.name} have been asked already."
            w.day >= closes(w, c) -> "It is too late for this edition."
            c.guests.isEmpty() && clash(w, c) != null -> "Your own team play in the ${clash(w, c)!!.short} on these days. Choose another weekend."
            c.guests.isEmpty() && estimate(w, c).costs > o.balance -> "${o.name} have ${formatMoney(o.balance)}. The cup would cost about ${formatMoney(estimate(w, c).costs)}."
            else -> null
        }
    }

    /** The first invitation goes out: the plan stands, and companies hear about it. */
    private fun begin(w: World, c: OwnCup) {
        if (c.status != PLANNED) return
        c.start = next(w, c); c.status = ASKING
        c.crowds.clear(); c.book.clear(); c.compId = -1; c.sponsor = null; c.offers.clear()
        c.offers.addAll(companies(w, c))
    }

    private fun rng(w: World, c: OwnCup, key: Any) = Rng.derive(w.seed, "own-cup", c.id, c.start, key)

    /** What companies pay: for the host's name and followers, and for a cup people know. */
    fun worth(w: World, c: OwnCup): Double = w.orgs[c.orgId].let { o -> (6_000 + 14 * o.fans.pow(0.62)) * (0.55 + c.renown / 80) * Audience.index(w, c.titleId, country(w, c)) * econ(o) * (if (c.size == 8) 1.25 else 1.0) }

    private fun companies(w: World, c: OwnCup): List<CupSponsor> {
        val rng = rng(w, c, "sponsors"); val v = worth(w, c)
        fun sum(x: Double) = max(1_000.0, round(x * v * rng.float(0.88, 1.12)))
        val names = generateSequence { Commerce.company(rng) }.distinctBy { it.first }.take(3).toList()
        return listOf(CupSponsor(names[0].first, names[0].second, sum(1.0)), CupSponsor(names[1].first, names[1].second, sum(0.7), bonus = sum(0.75)), CupSponsor(names[2].first, names[2].second, sum(1.35), title = true))
    }

    fun sign(w: World, c: OwnCup, s: CupSponsor): Academies.Result {
        if (c.status != ASKING || s !in c.offers) return Academies.Result(false, "This offer is gone.")
        c.sponsor = s; c.offers.clear()
        return Academies.Result(true, "${s.name} pay ${formatMoney(s.sum)} for the ${c.name}.")
    }

    /** The cup is not held this time. Once the field is complete, the clubs and the hall are paid for all the same. */
    fun callOff(w: World, c: OwnCup): Academies.Result {
        val comp = w.comps.getOrNull(c.compId)
        if (c.status == SET && comp?.status != 0) return Academies.Result(false, "It has begun.")
        val o = w.orgs[c.orgId]
        val coming = c.guests.filter { it.status == COMING }.map { it.team }
        if (c.status == SET) {
            comp!!.status = 2; comp.name += " (cancelled)"
            // The prize money and the sponsor's go back.
            val back = c.prize - (c.sponsor?.sum ?: 0.0)
            if (back != 0.0) Economy.ledger(w, o, LEDGER, back, "${c.name} called off: prize money kept, sponsor paid back")
            o.rep = clamp(o.rep - 1.0, 1.0, 99.0)
        }
        if (coming.isNotEmpty()) { c.renown = max(0.0, c.renown - 4); w.news.add(News(w.day, "${c.name} called off", "${o.name} do not hold the ${c.name} on ${Dates.format(c.start)}.", (listOfNotNull(host(w, c)?.id) + coming).take(6))) }
        reset(c)
        return Academies.Result(true, "The ${c.name} is called off.")
    }

    private fun reset(c: OwnCup) { c.status = PLANNED; c.start = 0; c.guests.clear(); c.offers.clear(); c.sponsor = null; c.compId = -1; c.crowds.clear(); c.book.clear(); c.staff = false }

    /** You give a cup up for good; its past editions stay in the clubs' records. */
    fun close(w: World, c: OwnCup): Academies.Result {
        if (c.status != PLANNED) return Academies.Result(false, "Call this edition off first.")
        w.ownCups.remove(c)
        return Academies.Result(true, "The ${c.name} is no more.")
    }

    // ------------------------------------------------------------------ the staff

    /** The staff ask the clubs, now and until the field is full; they take the best sponsor too. */
    fun leaveToStaff(w: World, c: OwnCup): Academies.Result {
        if (places(c) > 0) { val n = ask(w, c); if (n == 0 && c.guests.isEmpty()) return Academies.Result(false, candidates(w, c).firstOrNull()?.let { refuses(w, c, it) } ?: "No club is free on these days.") }
        c.staff = true
        return Academies.Result(true, "Your staff ask clubs until ${c.size - 1} have said yes.")
    }

    /** Asks clubs for the open places: the strongest ones that will probably come. How many were asked. */
    private fun ask(w: World, c: OwnCup): Int {
        var n = 0
        for (t in liked(w, c)) { if (places(c) <= 0) break; if (invite(w, c, t).ok) n++ else break }
        return n
    }

    /** The clubs the staff would ask, the first one first: strong ones that will probably come and do not cost too much for this organisation. */
    private fun liked(w: World, c: OwnCup, open: List<Team> = candidates(w, c)): List<Team> {
        val dear = clamp(1.3 * (2_000_000 / (max(0.0, w.orgs[c.orgId].balance) + 500_000)).pow(0.5), 0.3, 2.5)
        return open.filter { chance(w, c, it) >= 0.6 }.sortedByDescending { it.elo / 10 - offered(w, c, it) / 1000 * dear }.ifEmpty { open.sortedByDescending { chance(w, c, it) } }
    }

    // ------------------------------------------------------------------ money

    /** [visitors]: over all days. */
    class Estimate(val lines: List<CupLine>, val visitors: Double) {
        val income = lines.sumOf { max(0.0, it.sum) }
        val costs = -lines.sumOf { min(0.0, it.sum) }
        val result = income - costs
    }

    /** What an edition should cost and bring in, with the clubs that come so far and usual ones for the open places. */
    fun estimate(w: World, c: OwnCup): Estimate {
        val o = w.orgs[c.orgId]
        val sure = c.guests.filter { it.status != NOT }
        val open = c.size - 1 - sure.size
        val usual = if (open <= 0) emptyList() else liked(w, c).take(open)
        val fees = sure.sumOf { it.fee } + usual.sumOf { offered(w, c, it) }
        val field = sure.map { w.teams[it.team] } + usual
        val crowd = (1..days(c)).map { n -> visitors(w, c, field, n, playing = 0.75).let { min(hall(w, c).seats.toDouble(), it) } }
        return Estimate(listOf(
            CupLine("Start money for the clubs", -fees), CupLine("Hall, stage and broadcast", -dayCost(w, c) * days(c)), CupLine("Prize money", -c.prize),
            CupLine("Tickets", crowd.sum() * c.ticket), CupLine("Food, drinks and shirts", crowd.sum() * SHOP * econ(o)), CupLine("Broadcast", stream(w, c, field) * days(c)),
            CupLine("Sponsor", c.sponsor?.sum ?: c.offers.maxOfOrNull { it.sum } ?: worth(w, c)),
        ).filter { it.sum != 0.0 }, crowd.sum())
    }
    private const val SHOP = 6.0

    /** How many people would come on day [n] (the last one is the final's). [playing]: whether your own team is still in it, 0 to 1. */
    private fun visitors(w: World, c: OwnCup, field: List<Team>, n: Int, playing: Double): Double {
        val o = w.orgs[c.orgId]; val home = country(w, c)
        val own = o.fans * (0.0016 + o.rep / 30_000) * (0.45 + 0.55 * playing)
        val others = field.sumOf { t -> val from = Amateur.home(w, t); w.orgs[t.orgId].fans * (if (from == home) 0.0014 else if (GameData.countries[from]?.region == GameData.countries[home]?.region) 0.0006 else 0.00015) }
        val round = when (max(0, days(c) - n)) { 0 -> 1.0; 1 -> 0.8; else -> 0.55 }
        // A dearer ticket costs visitors: with seats left a cheap one brings in more, in a full hall a dear one.
        val price = if (c.ticket <= 0) 3.2 else (22 / (c.ticket + 2)).pow(1.25)
        return (own + others) * round * price * (0.8 + c.renown / 200) * Audience.index(w, c.titleId, home)
    }

    /** What the broadcast brings in on a day. */
    private fun stream(w: World, c: OwnCup, field: List<Team>): Double = round((w.orgs[c.orgId].fans + field.sumOf { w.orgs[it.orgId].fans }) * 0.0016 * econ(w.orgs[c.orgId]))

    private fun pay(w: World, c: OwnCup, what: String, sum: Double) {
        if (sum == 0.0) return
        c.book.add(CupLine(what, sum))
        Economy.ledger(w, w.orgs[c.orgId], LEDGER, sum, "${c.name}: ${what.replaceFirstChar { it.lowercase() }}")
    }

    // ------------------------------------------------------------------ day by day

    /** Each day before the matches: answers come in, the field is closed. */
    fun daily(w: World) {
        for (c in w.ownCups.toList()) {
            // (The cup of an organisation you have left lives on without you.)
            if (c.status == PLANNED && (c.yearly || c.orgId != w.userOrg && c.years.isNotEmpty()) && w.day >= next(w, c) - 45) again(w, c)
            if (c.status != ASKING) continue
            answers(w, c)
            if (w.day >= closes(w, c)) complete(w, c)
            else if (c.staff) { if (places(c) > 0) ask(w, c); if (c.sponsor == null && c.offers.isNotEmpty() && w.day >= closes(w, c) - 3) sign(w, c, best(c)) }
        }
    }

    /** Each evening of a cup: how many came, and what they spent. (The last day is counted when the final is over, see [onFinished].) */
    fun evening(w: World) { for (c in w.ownCups) if (c.status == SET) w.comps.getOrNull(c.compId)?.let { count(w, c, it, w.day) } }

    private fun best(c: OwnCup) = c.offers.maxBy { it.sum }

    /** The staff prepare this year's edition by themselves. */
    private fun again(w: World, c: OwnCup) {
        if (host(w, c) == null) return
        c.staff = true
        if (ask(w, c) == 0) c.staff = false
        else if (c.orgId == w.userOrg) w.inbox.add(Message(w.day, OFFICE, "${c.name}: the invitations are out", "Your staff prepare the ${c.name} from ${Dates.format(c.start)} as last time. You can still change the hall and the price of a ticket."))
    }

    private fun answers(w: World, c: OwnCup) {
        val busy by lazy(LazyThreadSafetyMode.NONE) { busy(w, c) }
        val yes = ArrayList<Team>(); val no = ArrayList<Pair<Team, String>>()
        for (g in c.guests) if (g.status == ASKED && g.answer <= w.day) {
            val t = w.teams[g.team]
            val why = busy[t.id]?.let { "they play in the ${it.short}" } ?: if (!t.active) "the club is gone" else if (rng(w, c, "answer ${t.id}").chance(chance(w, c, t))) null else reason(w, c, t)
            g.status = if (why == null) COMING else NOT; g.why = why.orEmpty()
            if (why == null) yes.add(t) else no.add(t to why)
        }
        if (yes.isEmpty() && no.isEmpty() || c.orgId != w.userOrg) return
        val left = places(c)
        w.inbox.add(Message(w.day, OFFICE, "${c.name}: " + (if (yes.isEmpty()) "${counted(no.size, "club")} ${if (no.size == 1) "says" else "say"} no" else "${list(yes.map { it.name })} ${if (no.isEmpty()) "come" else "come, ${counted(no.size, "club")} ${if (no.size == 1) "does" else "do"} not"}"),
            (yes.map { "${it.name} come for ${formatMoney(c.guests.first { g -> g.team == it.id }.fee)}." } + no.map { (t, why) -> "${t.name} do not come: $why." }).joinToString(" ") +
                if (left > 0) " ${counted(left, "place is", "places are")} open." else if (c.guests.all { it.status != ASKED }) " The field is complete." else ""))
    }

    private fun list(names: List<String>) = if (names.size < 2) names.joinToString() else names.dropLast(1).joinToString() + " and " + names.last()

    private fun reason(w: World, c: OwnCup, t: Team): String = when {
        c.purse == 0 -> "the start money is too low for them"
        stature(w, t) > pull(w, c) + 25 -> "your cup is too small for a club like them"
        Amateur.home(w, t).let { GameData.continentOf(it) != GameData.continentOf(country(w, c)) } -> "the journey is too long for them"
        else -> rng(w, c, "why ${t.id}").pick(listOf("they want to train at home before the split", "they give their players these days off", "they do not want to show their preparation"))
    }

    /** Five days before: whoever has not answered is not coming, open places go to clubs the staff find, and the bracket is made. */
    private fun complete(w: World, c: OwnCup) {
        val me = host(w, c); val o = w.orgs[c.orgId]
        val busy = busy(w, c)
        for (g in c.guests) {
            if (g.status == ASKED) { g.status = NOT; g.why = "they never answered" }
            else if (g.status == COMING) (busy[g.team]?.let { "they play in the ${it.short}" } ?: if (w.teams[g.team].active) null else "the club is gone")?.let { g.status = NOT; g.why = it }
        }
        // The staff find somebody: near and small enough to come at a few days' notice.
        val late = ArrayList<Team>()
        val open = candidates(w, c).filter { it.id != me?.id }.sortedWith(compareByDescending<Team> { chance(w, c, it) }.thenByDescending { it.elo })
        for (t in open) { if (places(c) <= 0) break; if (chance(w, c, t) < 0.35) break; c.guests.add(CupGuest(t.id, offered(w, c, t), COMING, w.day)); late.add(t) }
        if (places(c) > 0 && c.size == 8 && c.guests.count { it.status == COMING } >= 3) {
            // Not enough for eight: a cup of four with the best of them.
            c.size = 4
            for (g in c.guests.filter { it.status == COMING }.sortedByDescending { w.teams[it.team].elo }.drop(3)) { g.status = NOT; g.why = "the cup became smaller" }
        }
        val coming = c.guests.filter { it.status == COMING }
        val fees = coming.sumOf { it.fee }
        val bill = fees + dayCost(w, c) * days(c) + c.prize
        if (me == null || places(c) > 0 || bill > o.balance + (c.sponsor?.sum ?: 0.0)) {
            val why = if (me == null) "${o.name} have no team in the game any more." else if (places(c) > 0) "Too few clubs could come." else "It would have cost ${formatMoney(bill)}, and ${o.name} have ${formatMoney(o.balance)}."
            if (c.orgId == w.userOrg) w.inbox.add(Message(w.day, OFFICE, "${c.name}: not this time", "$why The ${c.name} is not held on ${Dates.format(c.start)}. Nobody has to be paid."))
            c.yearly = c.yearly && me != null
            reset(c); return
        }
        if (c.sponsor == null && c.offers.isNotEmpty() && (c.staff || c.orgId != w.userOrg)) sign(w, c, best(c))
        c.offers.clear()
        val t = Catalogue.get(c.titleId)
        val year = Dates.year(c.start)
        val field = (listOf(me) + coming.map { w.teams[it.team] }).sortedByDescending { it.elo }
        val name = (c.sponsor?.takeIf { it.title }?.let { "${it.name} " } ?: "") + "${c.name} $year"
        val stage = Stage("Knockout", StageType.SINGLE_ELIM, c.start, 3, listOf(0, 1, 2, 3, 4, 5, 6), daysBetween = 1)
        val comp = Season.mk(w, t, year, name, OwnClub.shortOf(c.name).ifEmpty { "CUP" }, CompTier.CUSTOM, null, listOf("ids:" + field.joinToString(",") { "${it.id}" }), listOf(stage), c.prize, (4 + c.renown * 0.45).roundToInt(), emptyList())
        comp.customId = BASE + c.id
        comp.finalBo = 5
        comp.host = "${town(w, c)}, ${country(w, c)}"
        comp.hostNote = "${o.name} hold it themselves: ${hall(w, c).let { if (it.venue > 0) "in their own ${it.name.removePrefix("Your ")}" else it.name.replaceFirstChar { x -> x.lowercase() }.let { x -> "in $x" } }}, ${"%,d".format(hall(w, c).seats)} seats."
        c.compId = comp.id; c.status = SET
        pay(w, c, "Start money for the clubs", -fees)
        pay(w, c, "Hall, stage and broadcast", -dayCost(w, c) * days(c))
        pay(w, c, "Prize money", -c.prize)
        c.sponsor?.let { pay(w, c, "Sponsor ${it.name}", it.sum) }
        w.news.add(News(w.day, "${c.name}: the field is complete", "${list(field.map { it.name })} play for the ${c.name} from ${Dates.format(c.start)} in ${comp.host.substringBeforeLast(',')}.", field.map { it.id }))
        if (c.orgId == w.userOrg) w.inbox.add(Message(w.day, OFFICE, "${c.name}: the field is complete", "${list(field.filter { it.id != me.id }.map { it.name })} come." +
            (if (late.isEmpty()) "" else " Your staff found ${list(late.map { it.name })} for the open ${if (late.size == 1) "place" else "places"}.") + " The first match is on ${Dates.format(c.start)}. You can still change the price of a ticket."))
    }

    private fun town(w: World, c: OwnCup): String = w.ownClubs.firstOrNull { it.orgId == c.orgId }?.town?.ifEmpty { null } ?: Cities.of(country(w, c)).first()

    /** The people in the hall on the days that are over, up to [day]. */
    private fun count(w: World, c: OwnCup, comp: Competition, day: Int) {
        val fixtures = comp.stages.firstOrNull()?.fixtureIds.orEmpty().map { w.fixtures[it] }.filter { it.done && it.day <= day }
        // The days on which something was played: a match that had to be moved makes the cup a day longer.
        val played = fixtures.map { it.day }.distinct().sorted()
        while (c.crowds.size < played.size) {
            val n = c.crowds.size + 1; val d = played[n - 1]
            val on = fixtures.filter { it.day == d }
            val here = on.flatMap { listOf(it.a, it.b) }.distinct().map { w.teams[it] }
            val own = here.any { it.orgId == c.orgId }
            val seats = hall(w, c).seats
            val people = min(seats.toDouble(), visitors(w, c, here.filter { it.orgId != c.orgId }, n, if (own) 1.0 else 0.0) * rng(w, c, "day $n").float(0.88, 1.12)).roundToInt()
            c.crowds.add(people)
            if (n == 1) comp.attendance = max(1, people)
            val o = w.orgs[c.orgId]
            pay(w, c, "Tickets on ${Dates.short(d)}", people * c.ticket)
            pay(w, c, "Food, drinks and shirts on ${Dates.short(d)}", round(people * SHOP * econ(o)))
            pay(w, c, "Broadcast on ${Dates.short(d)}", stream(w, c, here.filter { it.orgId != c.orgId }))
        }
    }

    /** The final is over: the accounts, what people think of the cup now, and next year. */
    fun onFinished(w: World, comp: Competition) {
        val c = cupOf(w, comp)?.takeIf { it.compId == comp.id && it.status == SET } ?: return
        count(w, c, comp, w.day)
        val o = w.orgs[c.orgId]; val seats = hall(w, c).seats
        val people = c.crowds.sum(); val usual = if (c.crowds.isEmpty()) 0.0 else c.crowds.average(); val full = usual / seats
        c.sponsor?.let { s -> if (s.bonus > 0 && full >= FULL) pay(w, c, "Full house, ${s.name}", s.bonus) }
        val champion = w.teams[comp.placements.first()]
        val won = comp.placements.withIndex().filter { w.teams[it.value].orgId == c.orgId }.sumOf { comp.prizePool * (Economy.prizeShares(comp.placements.size).getOrNull(it.index) ?: 0.0) }
        // How it went: who played, how many came, how long the cup has been around.
        val field = comp.teamIds.map { stature(w, w.teams[it]) }.average()
        val worth = clamp(0.62 * field + 22 * ln(1 + usual / 150) / ln(81.0) + 14 * ln(1 + c.prize / 20_000) / ln(51.0) + min(10, c.years.size * 2), 0.0, 100.0)
        val before = c.renown
        c.renown = clamp(c.renown + (worth - c.renown) * 0.4, 0.0, 100.0)
        val fans = people * 0.35 * Supporters.room(w, o).coerceAtLeast(0.05)
        Supporters.ensure(o)
        o.fanSeg[2] += fans * 0.6; o.fanSeg[1] += fans * 0.4; o.fans = o.fanSeg.sum()
        // A cup that is better known than its club lifts the club's name.
        o.rep = clamp(o.rep + 0.1 + max(0.0, c.renown - o.rep) * 0.03, 1.0, 99.0)
        val income = c.book.filter { it.sum > 0 }.sumOf { it.sum }; val costs = -c.book.filter { it.sum < 0 }.sumOf { it.sum }
        c.years.add(CupYear(comp.season, c.titleId, comp.id, comp.placements.toList(), people, seats * c.crowds.size, income, costs, c.prize, won, c.sponsor?.name.orEmpty(), fans, c.renown, c.book.toList()))
        // (Whoever follows a club without spoilers finds out in the final itself.)
        if (c.orgId == w.userOrg) w.inbox.add(Message(w.day, OFFICE, "${c.name}: " + if (Spoilers.settled(w, comp)) "${champion.name} win it" else "the accounts", "${counted(people, "visitor").replaceFirst("$people", "%,d".format(people))} in ${counted(c.crowds.size, "day")} (${(full * 100).roundToInt()} % of the seats). " +
            "${formatMoney(income)} came in, ${formatMoney(costs)} went out: ${if (income > costs) "a profit of ${formatMoney(income - costs)}" else if (income == costs) "it paid for itself" else "it cost you ${formatMoney(costs - income)}"}${if (won > 0) ", and ${formatMoney(won)} of the prize money stayed with you" else ""}. " +
            "The cup is ${if (c.renown > before + 0.5) "better known than before" else if (c.renown < before - 0.5) "less known than before" else "as well known as before"}: ${fame(c.renown)}. ${if (c.yearly) "Your staff prepare the next one." else "You can hold it again next year."}"))
        val again = c.yearly; reset(c); c.yearly = again
    }
    /** From this share of the seats on, a sponsor pays for the full house. */
    const val FULL = 0.8

    fun fame(x: Double): String = when { x < 15 -> "hardly anybody knows it"; x < 32 -> "known in the region"; x < 50 -> "well known"; x < 68 -> "a big date for many clubs"; else -> "one of the great cups" }

    /** The message that belongs to a cup. */
    fun wrote(w: World, m: Message): OwnCup? = if (m.from != OFFICE) null else w.ownCups.filter { m.subject.startsWith("${it.name}:") }.maxByOrNull { it.name.length }
    /** Whether one of your cups is under way: what the page's card says in short. */
    fun state(w: World, c: OwnCup): String = when {
        c.status == SET && (w.comps.getOrNull(c.compId)?.status ?: 0) > 0 && w.day >= c.start -> "being played"
        c.status == SET -> "from ${Dates.short(c.start)}, the field is complete"
        c.status == ASKING -> "from ${Dates.short(c.start)}, ${counted(c.guests.count { it.status == COMING } + 1, "club")} of ${c.size}"
        c.years.isEmpty() -> "being planned"
        else -> "last won by ${w.teams[c.years.last().clubs.first()].name}, ${c.years.last().season}"
    }
}
