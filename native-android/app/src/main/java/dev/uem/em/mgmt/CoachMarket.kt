package dev.uem.em.mgmt

import dev.uem.em.comp.Season
import dev.uem.em.core.Dates
import dev.uem.em.core.Pace
import dev.uem.em.core.Rng
import dev.uem.em.core.formatMoney
import dev.uem.em.model.CompTier
import dev.uem.em.model.Message
import dev.uem.em.model.News
import dev.uem.em.model.Staff
import dev.uem.em.model.StaffMove
import dev.uem.em.model.Team
import dev.uem.em.model.World
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The market for coaches (the owner, 30 Dec 2026: "add like transfers for coaches so they can bought out like players but ofc not as often as players.
 * also contract ending or getting sacked. ofc they can renew contracts as well").
 *
 * A head coach is judged by what the club could expect ([pressure]): where its line-up ranks in the league against where it stands, and how often it
 * wins. Clubs part with a coach who stays far below that, during the season or after it; contracts that end are extended from May on when both sides are
 * happy with each other, or run out on 31 December; and a club without a head coach, or one that can do better, looks around ([appoint]): its own
 * assistant, somebody without a club, or somebody under contract at a smaller one, whose club wants compensation. That club looks for somebody in turn.
 * Every move of the coaches and general managers is written down (World.staffMoves; the page: Transfers → Coaches).
 */
object CoachMarket {
    const val BOUGHT = "bought out"
    const val SIGNED = "signed"
    const val PROMOTED = "promoted"
    const val MOVED = "moved"
    const val SACKED = "sacked"
    const val REPLACED = "replaced"
    const val RELEASED = "released"
    const val ENDED = "contract ended"
    const val LEFT = "left"
    const val EXTENDED = "extended"
    const val RETIRED = "retired"
    /** Every kind of move with how it reads, arrivals first. */
    val KINDS = linkedMapOf(BOUGHT to "Bought out", SIGNED to "Free agent signing", PROMOTED to "Promoted", MOVED to "New job in the organisation", EXTENDED to "Contract extended",
        SACKED to "Sacked", REPLACED to "Replaced", ENDED to "Contract ended", RELEASED to "Released", LEFT to "Left", RETIRED to "Retired")

    // ------------------------------------------------------------------ the record

    /** Whose moves are written down: coaches and general managers of professional clubs, head coaches of their academies, known names anywhere, everybody of yours. */
    private fun counts(w: World, s: Staff, team: Team?, role: String): Boolean {
        if (team == null || team.nationalOf.isNotEmpty()) return false
        if (w.isUserTeam(team.id)) return true
        if (role !in Staffing.COACHING && role != "general-manager") return false
        return s.rep >= 45 || (team.kind.isEmpty() && (team.parentId < 0 || role == "head-coach"))
    }

    internal fun note(w: World, s: Staff, from: Int, to: Int, role: String, kind: String, fee: Double = 0.0) {
        if (w.staffVersion < 2 || w.staffMoves.isEmpty() && w.day <= firstDay(w)) return // (a career being set up: they were always there)
        if (!counts(w, s, w.teams.getOrNull(if (to >= 0) to else from), role) && !counts(w, s, w.teams.getOrNull(from), role)) return
        w.staffMoves.add(StaffMove(w.day, s.id, from, to, role, kind, fee, if (to >= 0) s.contractEnd else 0))
    }

    /** The kind of a departure, from what the person's own record says about it (Staffing.release). */
    internal fun kindOf(why: String): String = when {
        why.startsWith("sacked") -> SACKED
        why == "replaced" -> REPLACED
        why.startsWith("contract ended") -> ENDED
        why == "retired" -> RETIRED
        why.startsWith("released") -> RELEASED
        else -> LEFT
    }

    /** A career from before the record: what everybody's own list of clubs says (without the money, which nobody wrote down). */
    fun backfill(w: World) {
        if (w.staffMoves.isNotEmpty() || w.staffVersion < 2) return
        val out = ArrayList<StaffMove>(); val first = firstDay(w)
        for (s in w.staff) for ((k, x) in s.spells.withIndex()) {
            val team = w.teams.getOrNull(x.teamId) ?: continue
            if (!counts(w, s, team, x.role)) continue
            val before = s.spells.getOrNull(k - 1); val next = s.spells.getOrNull(k + 1)
            val follows = before != null && straight(before, x)
            // The first stint of a career began before it: that is no move. (Coaches made later start with one that is.)
            if (k > 0 || x.from > first) out.add(StaffMove(x.from, s.id, if (follows) before!!.teamId else -1, x.teamId, x.role, when {
                !follows -> SIGNED
                before!!.why == "bought out" -> BOUGHT
                before.teamId == x.teamId -> if (Staffing.rank(x.role) > Staffing.rank(before.role)) PROMOTED else MOVED
                w.teams.getOrNull(before.teamId)?.orgId == team.orgId -> MOVED
                else -> SIGNED
            }))
            if (x.to > first && !(next != null && straight(x, next))) out.add(StaffMove(x.to, s.id, x.teamId, -1, x.role, kindOf(x.why)))
        }
        out.sortBy { it.day }
        w.staffMoves.addAll(out)
    }

    /** One stint ended because the next began ([Staffing.hire]). After any other end somebody was without a club, if only for a day. */
    private fun straight(x: dev.uem.em.model.StaffSpell, next: dev.uem.em.model.StaffSpell) = next.from == x.to && (x.why == "left" || x.why == "bought out" || x.why == "new role" || x.why == "new contract" || x.why.startsWith("moved"))

    private fun firstDay(w: World): Int = w.staff.asSequence().mapNotNull { it.spells.firstOrNull()?.from }.minOrNull() ?: w.day

    /** The game a move was made in. */
    fun title(w: World, m: StaffMove): String = w.teams[if (m.toTeam >= 0) m.toTeam else m.fromTeam].titleId

    // ------------------------------------------------------------------ how secure a job is

    /** The last two months of every club, against what its line-up promises. [shown]: for a page, without results somebody does not want to be told (Spoilers). */
    class Form(val w: World, private val shown: Boolean = false) {
        val won = IntArray(w.teams.size); val lost = IntArray(w.teams.size)
        private val titles = HashMap<Int, Int>()
        private val tables = HashMap<Int, Map<Int, IntArray>>()
        init {
            for (f in w.fixtures) if (f.done && f.day > w.day - 60 && f.a >= 0 && f.b >= 0 && !(shown && Spoilers.hidden(w, f.id))) { if (f.winner == f.a) { won[f.a]++; lost[f.b]++ } else { won[f.b]++; lost[f.a]++ } }
            for (c in w.comps) if (c.done && c.placements.isNotEmpty() && c.endDay > w.day - 330 && c.tier in listOf(CompTier.WORLDS, CompTier.INTERNATIONAL, CompTier.LEAGUE)) titles.merge(c.placements[0], 1, Int::plus)
        }
        fun games(team: Int) = won[team] + lost[team]
        /** Titles of the last eleven months. */
        fun titles(team: Int) = titles[team] ?: 0
        /** Where a club stands on the results of these weeks, where its line-up belongs (from 1), and how many clubs were compared; null: too few matches or clubs. */
        fun places(team: Team): IntArray? {
            val l = w.leagues.getOrNull(team.leagueId) ?: return null
            return tables.getOrPut(l.id) {
                val clubs = l.teamIds.filter { games(it) >= 4 }
                if (clubs.size < 4) emptyMap() else {
                    val should = clubs.sortedByDescending { worth(w, w.teams[it]) }; val stands = clubs.sortedByDescending { won[it].toDouble() / games(it) }
                    clubs.associateWith { intArrayOf(stands.indexOf(it) + 1, should.indexOf(it) + 1, clubs.size) }
                }
            }[team.id]
        }
        /** Places below (above 0) or above (below 0) what the line-up promises, as a share of the table. */
        fun gap(team: Team): Double? = places(team)?.let { (it[0] - it[1]).toDouble() / (it[2] - 1) }
    }

    /** What a club's players promise: its line-up's ability and, a little, its name. */
    private fun worth(w: World, team: Team): Double {
        val five = team.lineup.filter { it in w.players.indices }.ifEmpty { team.roster.sortedByDescending { w.players[it].ca }.take(5) }
        return (if (five.isEmpty()) 30.0 else five.sumOf { w.players[it].ca } / five.size) + w.orgs[team.orgId].rep * 0.08
    }

    /** How much a head coach has to fear for the job: 0 (safe) to 100 (the next defeat may be the last). */
    fun pressure(w: World, s: Staff, team: Team, f: Form): Int {
        val g = f.games(team.id); val share = if (g == 0) 0.5 else f.won[team.id].toDouble() / g
        val sure = (g / 8.0).coerceAtMost(1.0)
        var p = 34 + Rng.derive(w.seed, "patience", team.orgId).float(-6.0, 6.0)
        f.gap(team)?.let { p += (if (it > 0) 62 else 34) * it * sure }
        p += (max(0.0, 0.42 - share) * 125 - max(0.0, share - 0.62) * 60) * sure
        p -= 18.0 * min(2, f.titles(team.id))
        // Whoever has just come gets time.
        if (w.day - s.joinedDay < 150) p = min(p, 46.0)
        return p.roundToInt().coerceIn(0, 100)
    }

    /** What [pressure] is called. */
    fun security(p: Int): String = if (p < 25) "very safe" else if (p < 42) "safe" else if (p < 56) "watched closely" else if (p < 72) "under pressure" else "on the brink"

    /** A head coach's place at the club, with what it rests on (see [Form]). */
    class Seat(val s: Staff, val team: Team, val pressure: Int, val place: Int, val should: Int, val of: Int, val won: Int, val lost: Int, val titles: Int)

    private fun seat(w: World, s: Staff, team: Team, f: Form): Seat = f.places(team).let { p ->
        Seat(s, team, pressure(w, s, team, f), p?.get(0) ?: 0, p?.get(1) ?: 0, p?.get(2) ?: 0, f.won[team.id], f.lost[team.id], f.titles(team.id)) }

    /** One head coach's, or null while there is nothing to judge (few matches, the season is over). */
    fun seat(w: World, s: Staff, team: Team): Seat? {
        if (s.role != "head-coach" || team.nationalOf.isNotEmpty() || Season.over(w)) return null
        val f = Form(w, shown = true)
        return if (f.games(team.id) < 4) null else seat(w, s, team, f)
    }

    /** The head coaches of a game's top leagues (or of the others), whoever is closest to being sacked first. */
    fun seats(w: World, titleId: String, top: Boolean): List<Seat> {
        if (Season.over(w)) return emptyList()
        val f = Form(w, shown = true)
        return w.teams.asSequence().filter { it.titleId == titleId && club(w, it) && it.kind.isEmpty() && it.parentId < 0 && it.leagueId in w.leagues.indices && (w.leagues[it.leagueId].tier == 1) == top && f.games(it.id) >= 4 }
            .mapNotNull { t -> headCoach(w, t)?.let { seat(w, it, t, f) } }.sortedWith(compareByDescending<Seat> { it.pressure }.thenBy { it.s.id }).take(80).toList()
    }

    /** The chance of a month that the club has had enough. */
    private fun ends(p: Int): Double = if (p < 58) 0.0 else ((p - 54) / 46.0).let { it * it * 0.55 + it * 0.05 }

    // ------------------------------------------------------------------ who could do it

    private val LEADERS = setOf("head-coach", "strategic-coach", "assistant-coach")

    /** Everybody who could be a head coach, by game. */
    internal class Index(w: World) {
        private val byTitle = HashMap<String, ArrayList<Staff>>()
        init { for (s in w.staff) if (!s.retired && s.role in LEADERS) byTitle.getOrPut(s.titleId) { ArrayList() }.add(s) }
        fun of(title: String): List<Staff> = byTitle[title].orEmpty()
    }

    fun headCoach(w: World, team: Team): Staff? = Staffing.members(w, team).firstOrNull { it.role == "head-coach" }

    private fun lead(s: Staff) = if (s.role == "head-coach" || s.attrs.size != Staffing.ATTRS.size) s.quality else Staffing.qualityOf("head-coach", s.attrs)

    /**
     * [team] looks for a head coach: its own assistant, somebody without a club, or, when it may [buy], one who works for another club. Better than the present
     * one by a clear margin, or, for a club without one, good enough for its level. The club somebody was bought from (it looks next), or null; whether anybody
     * was found shows in the staff.
     */
    internal fun appoint(w: World, team: Team, rng: Rng, index: Index, free: MutableList<Staff>, buy: Boolean): Team? {
        val org = w.orgs[team.orgId]; val cur = headCoach(w, team)
        val level = Staffing.level(team)
        val need = if (cur != null) cur.quality + 6 else level - 11
        class Option(val s: Staff, val q: Double, val fee: Double, val score: Double)
        val options = ArrayList<Option>()
        for (s in index.of(team.titleId)) {
            if (s.retired || s === cur) continue
            val at = w.teams.getOrNull(s.teamId)
            // Their own assistant knows the team: a little less will do.
            val q = lead(s); if (q < (if (at?.id == team.id && cur == null) need - 6 else need)) continue
            if (at == null) {
                // (A small club does not get one far above it, whoever is free.)
                if (q > level + 14 || Staffing.refusal(w, s, team, "head-coach") != null) continue
                options.add(Option(s, q, 0.0, q + min(s.rep, org.rep + 10) * 0.06 + (if (s.role == "head-coach") 2.0 else 0.0) + rng.normal(0.0, 3.0)))
            } else if (at.id == team.id) options.add(Option(s, q, 0.0, q + (if (buy) 3 else 8) + rng.normal(0.0, 3.0)))
            else {
                val promotion = s.role != "head-coach"
                if (!buy || w.isUserTeam(at.id) || at.nationalOf.isNotEmpty() || w.day - s.joinedDay < 240) continue
                val now = w.orgs[at.orgId].rep
                if (if (promotion) now > org.rep + 30 else now > org.rep - 3) continue
                if (Staffing.refusal(w, s, team, "head-coach") != null) continue
                val fee = (Staffing.compensation(w, s) * rng.float(1.0, 1.4) * Staffing.feeFactor(w, at, team) / 1000).roundToInt() * 1000.0
                if (fee + Staffing.demand(w, s, team.region, "head-coach") * 0.5 > org.balance * 0.3) continue
                options.add(Option(s, q, fee, q + min(s.rep, org.rep + 10) * 0.06 - (if (promotion) 5.0 else 6.0) - fee / max(1.0, org.balance) * 15 + rng.normal(0.0, 3.0)))
            }
        }
        for (o in options.sortedByDescending { it.score }.take(4)) {
            val s = o.s; val from = w.teams.getOrNull(s.teamId)
            // Their club may want to keep them, and some do not leave what they have built.
            if (from != null && from.id != team.id && rng.chance((if (s.role == "head-coach") 0.6 else 0.35) + (if (Staffing.amb(w, s, "loyalty") >= 24) 0.2 else 0.0))) continue
            if (cur != null) { Staffing.release(w, cur, "replaced"); cur.rep = (cur.rep - 1).coerceAtLeast(1.0); put(free, cur) }
            val pay = Staffing.demand(w, s, team.region, "head-coach") * rng.float(1.0, 1.15)
            if (from != null && from.id == team.id) {
                s.salary = max(s.salary, pay); s.contractEnd = max(s.contractEnd, Market.firstSeason(w) + rng.int(0, 1))
                Staffing.become(w, s, team, "head-coach")
                if (s.real || s.rep >= 45 || org.rep >= 60) w.news.add(News(w.day, "${s.name()} takes over at ${team.name}", "${team.name} make ${s.name()} from their own staff the head coach."))
                return null
            }
            free.remove(s)
            Staffing.hire(w, s, team, "head-coach", if (from != null) rng.int(2, 3) else rng.int(1, 3), pay, o.fee)
            return from
        }
        return null
    }

    /**
     * Whether a club would pay another one for its next head coach. Most look among the people without a club and their own staff first, so coaches are bought
     * out far less often than players; one that already has a head coach only makes a change for somebody it really wants.
     */
    private fun buys(w: World, rng: Rng, vacancy: Boolean, window: Boolean): Boolean = !Market.frozen(w) && rng.chance(if (!vacancy) 0.4 else if (window) 0.12 else 0.03)

    /** Back in the pool of people without a club, in the order of the world's list. */
    private fun put(free: MutableList<Staff>, s: Staff) { free.binarySearchBy(s.id) { it.id }.let { k -> if (k < 0) free.add(-k - 1, s) } }

    // ------------------------------------------------------------------ the year

    private fun managed(w: World, team: Team) = w.isUserTeam(team.id)
    private fun club(w: World, team: Team) = team.active && team.nationalOf.isEmpty()

    /**
     * The first of a month (not in December, when everybody stays where they are until New Year): who has to go, contracts that end this season extended, clubs
     * without a head coach looking for one, other vacancies filled. In parts, club by club (core.Pace).
     */
    fun monthlyParts(w: World): Sequence<Unit> = sequence {
        if (Season.over(w)) return@sequence
        val pace = Pace()
        val rng = Rng.derive(w.seed, "staff-month", w.day)
        val form = Form(w); val index = Index(w)
        val free = Staffing.unattached(w)
        val month = Dates.month(w.day)
        val vacant = ArrayDeque<Team>()
        yield(Unit); pace.go()
        for (i in w.teams.indices) {
            val team = w.teams[i]
            if (!club(w, team)) continue
            if (pace.due()) { yield(Unit); pace.go() }
            if (managed(w, team)) { if (!Roles.handles(w, "staff")) extend(w, team, form, rng, month, tell = true); continue }
            var hc = headCoach(w, team)
            val window = Market.inWindow(w, team)
            if (hc != null && form.games(team.id) >= 6) {
                val p = pressure(w, hc, team, form)
                if (rng.chance(ends(p) * (if (team.kind.isEmpty()) 1.0 else 0.4))) {
                    Staffing.release(w, hc, Staffing.SACKED)
                    hc.rep = (hc.rep - 3).coerceAtLeast(1.0)
                    put(free, hc)
                    hc = null
                }
            }
            if (team.kind.isEmpty()) {
                extend(w, team, form, rng, month, tell = false)
                // In the summer some look for better, whoever is in charge; a club left without one may buy at any time, but rarely does during a split.
                if (hc == null || (window && month == 6 && team.parentId < 0 && rng.chance(if (w.orgs[team.orgId].rep >= 55) 0.06 else 0.02)))
                    appoint(w, team, rng, index, free, buy = buys(w, rng, vacancy = hc == null, window))?.let { vacant.add(it) }
            }
            if (month % 3 == 1 || headCoach(w, team) == null) Staffing.fill(w, team, rng, pool = free, news = true)
        }
        // The clubs somebody was bought from.
        succession(w, vacant, rng, index, free, buy = false)
        yield(Unit)
        approaches(w, rng)
        w.staffBids.removeAll { it.status != "pending" && it.day < w.day - 120 }
        for (b in w.staffBids) if (b.status == "pending" && w.day - b.day > 21) b.status = "expired"
    }

    /** Clubs that lost their head coach to another one find a successor, who may be bought in turn. */
    private fun succession(w: World, vacant: ArrayDeque<Team>, rng: Rng, index: Index, free: MutableList<Staff>, buy: Boolean) {
        var n = 0
        while (vacant.isNotEmpty() && n++ < 200) {
            val t = vacant.removeFirst()
            if (!managed(w, t) && headCoach(w, t) == null) appoint(w, t, rng, index, free, buy && buys(w, rng, vacancy = true, window = true))?.let { vacant.add(it) }
            if (!managed(w, t)) Staffing.fill(w, t, rng, pool = free, news = true)
        }
    }

    /** From May to November: contracts that run out on 31 December are extended one by one, when the club is happy and the person does not want to go. */
    private fun extend(w: World, team: Team, form: Form, rng: Rng, month: Int, tell: Boolean) {
        if (month !in 5..11) return
        val org = w.orgs[team.orgId]; val level = Staffing.level(team)
        for (s in Staffing.members(w, team)) {
            if (s.contractEnd != w.season || s.teamId != team.id || !rng.chance(if (tell) 0.5 else if (s.role == "head-coach") 0.09 else 0.11)) continue
            if (s.role == "head-coach" && pressure(w, s, team, form) >= 50 || s.quality < level - 16 || Staffing.wantsMore(w, s, org)) continue
            s.contractEnd = w.season + rng.pick(listOf(1, 1, 2, 2, 2, 3))
            s.salary = max(s.salary, Staffing.demand(w, s, team.region) * rng.float(0.95, 1.08))
            Staffing.epoch++
            note(w, s, team.id, team.id, s.role, EXTENDED)
            if (tell) w.inbox.add(Message(w.day, "Director", "Renewal: ${s.name()}", "${s.name()} (${Staffing.label(s).lowercase()}, ${team.name}) extends until the end of ${s.contractEnd}."))
            else if (s.role == "head-coach" && (s.real || s.rep >= 55)) w.news.add(News(w.day, "${s.name()} stays at ${team.name}", "${team.name} extend the contract of their head coach until the end of ${s.contractEnd}."))
        }
    }

    /** A bigger club without a head coach, or with a weaker one, asks for yours: in the windows more often than during a split. */
    private fun approaches(w: World, rng: Rng) {
        if (w.userOrg < 0) return
        for (tid in w.orgs[w.userOrg].teams) {
            val mine = w.teams[tid]
            for (s in Staffing.members(w, mine)) {
                if (s.role !in LEADERS || lead(s) < 60 || !rng.chance(if (Market.inWindow(w, mine)) 0.12 else 0.03)) continue
                if (w.staffBids.any { it.staffId == s.id && it.status == "pending" }) continue
                val club = w.teams.filter { it.active && it.titleId == mine.titleId && !w.isUserTeam(it.id) && it.parentId < 0 && it.kind.isEmpty() && it.nationalOf.isEmpty() && w.orgs[it.orgId].rep > w.orgs[mine.orgId].rep + (if (s.role == "head-coach") 5 else -15) &&
                    (headCoach(w, it)?.quality ?: 0.0) < lead(s) - 4 }.maxByOrNull { w.orgs[it.orgId].rep + rng.float(0.0, 12.0) } ?: continue
                val fee = (Staffing.compensation(w, s) * rng.float(0.9, 1.4) / 1000).roundToInt() * 1000.0
                w.staffBids.add(dev.uem.em.model.StaffBid(w.nextStaffBid++, s.id, club.id, mine.id, fee, "head-coach", w.day, salary = Staffing.demand(w, s, club.region, "head-coach") * 1.15, years = 2))
                w.inbox.add(Message(w.day, club.name, "${club.name} want ${s.name()}", "${club.name} offer ${formatMoney(fee)} compensation to make ${s.name()} their head coach. Answer in Squad → Staff."))
            }
        }
    }

    /** Places below (above 0) what the club's name promised in the season that is over, as a share of the table. */
    private fun verdict(w: World, team: Team, tables: Map<Int, List<Int>>): Double {
        val h = team.history.lastOrNull { it.season == w.season - 1 && it.compId < 0 } ?: return 0.0
        val clubs = tables[h.leagueId] ?: return 0.0
        if (clubs.size < 4 || h.position <= 0) return 0.0
        return (h.position - 1 - clubs.indexOf(team.id)).toDouble() / (clubs.size - 1)
    }

    /** The clubs of every league of the season that is over, the biggest names first. */
    private fun tables(w: World): Map<Int, List<Int>> {
        val out = HashMap<Int, MutableList<Int>>()
        for (t in w.teams) t.history.lastOrNull { it.season == w.season - 1 && it.compId < 0 }?.let { out.getOrPut(it.leagueId) { ArrayList() }.add(t.id) }
        for (l in out.values) l.sortByDescending { w.orgs[w.teams[it].orgId].rep + w.teams[it].elo / 60 }
        return out
    }

    /** New Year, contracts: the season is looked back on, and what ran out on 31 December is extended or over. */
    internal fun contracts(w: World, rng: Rng) {
        val tables = tables(w)
        for (s in w.staff) {
            if (s.retired || s.teamId < 0) continue
            val team = w.teams[s.teamId]; val org = w.orgs[team.orgId]
            val boss = s.role == "head-coach" && team.kind.isEmpty()
            val gap = if (boss && !managed(w, team)) verdict(w, team, tables) else 0.0
            if (s.contractEnd >= w.season) {
                // Still under contract after a season far below what was expected.
                if (gap >= 0.3 && w.day - s.joinedDay > 200 && rng.chance(0.25 + gap * 0.35)) { s.rep = (s.rep - 3).coerceAtLeast(1.0); Staffing.release(w, s, Staffing.SACKED) }
                continue
            }
            val stepUp = Staffing.amb(w, s, "role") >= 30 && Staffing.rank(s.role) < 5 && s.quality >= 64 && rng.chance(0.5)
            val wantsOut = (s.ambition >= 70 && s.rep > org.rep + 12 && rng.chance(0.6)) || stepUp
            val loyal = Staffing.amb(w, s, "loyalty") >= 28
            // Yours leave unless you extended the contract; your staff do that for you where you leave it to them.
            val stays = if (managed(w, team)) !Roles.handles(w, "staff") && s.quality >= Staffing.level(team) - 16
                else if (boss) gap < 0.25 && rng.chance(if (loyal) 0.65 else 0.36)
                else s.quality >= 35 && (loyal || rng.chance(0.8))
            if (wantsOut || !stays) Staffing.release(w, s, if (stepUp) "left to look for a bigger role" else if (wantsOut) "left for a bigger challenge" else "contract ended", severance = false)
            else { s.contractEnd = w.season + rng.int(0, 2); note(w, s, team.id, team.id, s.role, EXTENDED) }
        }
    }

    /** New Year, the carousel: from the biggest club down, whoever has no head coach or can do better looks around. */
    internal fun winterParts(w: World, rng: Rng): Sequence<Unit> = sequence {
        val pace = Pace(); val index = Index(w); val free = Staffing.unattached(w); val vacant = ArrayDeque<Team>()
        val clubs = w.teams.filter { club(w, it) && !managed(w, it) && it.parentId < 0 && it.kind.isEmpty() }.sortedByDescending { w.orgs[it.orgId].rep }
        for (team in clubs) {
            if (pace.due()) { yield(Unit); pace.go() }
            val vacancy = headCoach(w, team) == null
            if (!vacancy && !rng.chance(if (w.orgs[team.orgId].rep >= 55) 0.15 else 0.06)) continue
            appoint(w, team, rng, index, free, buy = buys(w, rng, vacancy, window = true))?.let { vacant.add(it) }
        }
        succession(w, vacant, rng, index, free, buy = true)
    }
}
