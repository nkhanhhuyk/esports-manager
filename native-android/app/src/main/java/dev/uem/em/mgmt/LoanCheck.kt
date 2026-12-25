package dev.uem.em.mgmt

import dev.uem.em.comp.Season
import dev.uem.em.core.Dates
import dev.uem.em.core.counted
import dev.uem.em.core.plusMinus
import dev.uem.em.game.BoxStore
import dev.uem.em.model.Message
import dev.uem.em.model.Player
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.sim.Lineups
import dev.uem.em.sim.Scale
import dev.uem.em.titles.Catalogue
import kotlinx.serialization.Serializable
import kotlin.math.abs

/** A month of a player out on loan (the first note: the day the loan began, no games): games of the club, games started, positions as "mid:3", ability at the end. */
@Serializable
class LoanNote(val player: Int, val team: Int, val day: Int, val ca: Double, val games: Int = 0, val started: Int = 0, val roles: List<String> = emptyList())

/**
 * Loan check-in (idea NF132, approved 25 Dec 2026): on the first of every month, how much the players you have out on loan
 * play, where, and whether they get better. One message for all of them; who sits on the bench month after month is named, and
 * in a transfer window they can be brought back and sent to a club where they would play.
 */
object LoanCheck {
    /** Fewer than this share of the games started: on the bench; from [LEAST] games in a month on. */
    private const val BENCH = 0.34
    private const val LEAST = 4
    private const val SUBJECT = "Loan check-in: "

    /** Players of your organisation at other clubs. */
    fun out(w: World): List<Player> = w.orgs.getOrNull(w.userOrg)?.teams.orEmpty().flatMap { id -> Imports.loansOut(w, w.teams[id]).map { w.players[it] }.filter { it.loanFrom == id && !it.retired } }.sortedByDescending { it.ca }

    /** A loan out of your organisation begins. */
    internal fun begin(w: World, p: Player) { if (w.isUserTeam(p.loanFrom)) { w.loanNotes.removeAll { it.player == p.id }; w.loanNotes.add(LoanNote(p.id, p.teamId, w.day, p.ca)) } }
    internal fun end(w: World, p: Player) { w.loanNotes.removeAll { it.player == p.id } }

    /**
     * A loan so far: the months behind it, the days since the last note, and the sums. [benched]: how many months in a row, the
     * present one included when it says something, the player started fewer than a third of the games. [whole]: the loan's first
     * day is known (loans of older careers count from their first check).
     */
    class View(val player: Int, val club: Int, val since: Int, val from: Double, val months: List<LoanNote>, val now: LoanNote, val benched: Int, val whole: Boolean) {
        val games: Int get() = months.sumOf { it.games } + now.games
        val started: Int get() = months.sumOf { it.started } + now.started
        val roles: List<Pair<String, Int>> get() = (months + now).flatMap { it.roles }.map { it.substringBeforeLast(':') to (it.substringAfterLast(':').toIntOrNull() ?: 0) }.groupBy { it.first }.map { (r, l) -> r to l.sumOf { it.second } }.sortedByDescending { it.second }
        val gain: Double get() = now.ca - from
    }

    private fun low(n: LoanNote) = n.games >= LEAST && n.started < n.games * BENCH

    fun read(w: World, p: Player): View {
        val notes = w.loanNotes.filter { it.player == p.id && it.team == p.teamId }
        val began = p.career.lastOrNull { it.teamId == p.teamId && it.type == "loan" }?.day
        val first = notes.firstOrNull() ?: LoanNote(p.id, p.teamId, began ?: Dates.day(w.season, 1, 1), p.ca)
        val now = span(w, p, notes.lastOrNull()?.day ?: first.day)
        val months = notes.drop(1)
        var low = 0; for (n in (months + now).filter { it.games >= LEAST }.asReversed()) if (low(n)) low++ else break
        return View(p.id, p.teamId, first.day, first.ca, months, now, low, notes.isNotEmpty())
    }

    /** What the loan club has played since the morning of [after], and what of it the player. */
    private fun span(w: World, p: Player, after: Int): LoanNote {
        var games = 0; var started = 0; val roles = LinkedHashMap<String, Int>()
        for (day in after..w.day) for (id in w.schedule[day].orEmpty()) {
            val f = w.fixtures[id]
            if (!f.done || (f.a != p.teamId && f.b != p.teamId)) continue
            games += f.scoreA + f.scoreB
            for (g in BoxStore.get(w, id)?.games.orEmpty()) g.lines.firstOrNull { it.playerId == p.id }?.let { started++; roles.merge(it.roleId, 1, Int::plus) }
        }
        return LoanNote(p.id, p.teamId, w.day, p.ca, games, started, roles.map { "${it.key}:${it.value}" })
    }

    /** The first of the month: the notes, and one message when there is something to tell. */
    fun daily(w: World) {
        if (w.userOrg < 0 || Dates.date(w.day).dayOfMonth != 1) return
        val out = out(w)
        if (out.isEmpty()) { if (w.loanNotes.isNotEmpty()) w.loanNotes.clear(); return }
        val lines = ArrayList<String>(); val sat = ArrayList<String>()
        for (p in out) {
            val known = w.loanNotes.any { it.player == p.id && it.team == p.teamId }
            if (!known) w.loanNotes.add(LoanNote(p.id, p.teamId, w.day, p.ca)) else w.loanNotes.add(span(w, p, w.loanNotes.last { it.player == p.id }.day))
            val n = w.loanNotes.last { it.player == p.id }
            if (!known || n.games == 0) continue
            val club = w.teams[p.teamId]; val was = w.loanNotes.filter { it.player == p.id }.dropLast(1).last().ca
            lines.add("${p.handle} (${club.short}): ${n.started} of ${counted(n.games, "game")}" + (n.roles.maxByOrNull { it.substringAfterLast(':').toInt() }?.let { " in the ${role(p, it.substringBeforeLast(':'))} position" } ?: "") + change(was, n.ca) + ".")
            if (read(w, p).benched >= 2) sat.add(p.handle)
        }
        if (lines.isEmpty()) return
        val month = Dates.date(w.day - 1).month.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH)
        w.inbox.add(Message(w.day, "Loans", "$SUBJECT$month", lines.joinToString("\n") + (if (sat.isEmpty()) "" else "\n\n${sat.joinToString(" and ")} ${if (sat.size == 1) "has" else "have"} hardly played for two months or longer. " +
            (if (Market.inWindow(w)) "The window is open: look for a club where they would start." else "The next window (${Market.windowLabel(w).lowercase()}) is the time to find a club where they would start."))))
    }
    fun wrote(m: Message) = m.subject.startsWith(SUBJECT)

    private fun role(p: Player, id: String) = Catalogue.get(p.titleId).roles.firstOrNull { it.id == id }?.name ?: id
    private fun change(was: Double, now: Double) = Scale.delta(was, now).let { if (abs(it) < 0.05) ", no better or worse" else ", ability ${plusMinus(it, 1)}" }

    // ------------------------------------------------------------------ a better place

    /** Why a loan cannot end today (null: it can): a transfer window has to be open, and the club must not be left short of players. */
    fun held(w: World, p: Player): String? {
        val home = w.teams.getOrNull(p.loanFrom)?.takeIf { w.isUserTeam(it.id) } ?: return "Not on loan from your organisation."
        val club = w.teams[p.teamId]
        return when {
            !Market.inWindow(w, home) -> "A loan can end early in a transfer window only. ${Market.windowLabel(w, home)}."
            club.roster.count { !w.players[it].retired } <= Catalogue.get(club.titleId).teamSize -> "${club.name} would be left without a full lineup."
            else -> null
        }
    }

    /** Ends a loan early: the player comes home. An agreed price for a move at the end of the loan falls with it. */
    fun recall(w: World, p: Player): Market.Reply {
        held(w, p)?.let { return Market.Reply(false, it) }
        val home = w.teams[p.loanFrom]
        if (home.roster.count { !w.players[it].retired } >= Deals.maxRoster(home.titleId)) return Market.Reply(false, "${home.name} have no free place on the roster.")
        p.loanPrice = 0.0
        Deals.loanBack(w, p)
        return Market.Reply(true, "${p.handle} is back at ${home.name}.")
    }

    /** From one loan club to another in a window: straight on, whether or not your own roster has a free place. */
    fun move(w: World, p: Player, to: Int): Market.Reply {
        held(w, p)?.let { return Market.Reply(false, it) }
        if (Season.over(w)) return Market.Reply(false, "The season is over: players can go out on loan again from 1 January.")
        if (Dates.ageAt(p.birth, w.day) > 22) return Market.Reply(false, "Only players aged 22 or younger can be loaned out. ${p.handle} can only come home.")
        val home = w.teams[p.loanFrom]
        if (Deals.borrowers(w, p, home).none { it.id == to && it.id != p.teamId }) return Market.Reply(false, "${w.teams[to].name} cannot take the player on loan.")
        p.loanPrice = 0.0
        Deals.loanBack(w, p)
        return Deals.loanOut(w, p.id, to = to)
    }

    /** A club that could take a player on loan: whether they would start there, and who has the position now (-1: nobody). */
    class Place(val team: Int, val starts: Boolean, val rival: Int)

    /** Where a player of [home] could go: clubs where they would start first, the strongest of them on top. */
    fun places(w: World, p: Player, home: Team): List<Place> {
        val slot = Catalogue.get(p.titleId).lineup.indexOf(p.mainRole)
        return Deals.borrowers(w, p, home).filter { it.id != p.teamId }
            .map { c -> Place(c.id, Market.wouldStart(w, c, p), c.lineup.getOrNull(slot) ?: -1) to Lineups.strength(w, c) }
            .sortedWith(compareByDescending<Pair<Place, Double>> { it.first.starts }.thenByDescending { it.second }).map { it.first }
    }
}
