package dev.uem.em.mgmt

import dev.uem.em.comp.Leagues
import dev.uem.em.core.Dates
import dev.uem.em.core.Rng
import dev.uem.em.core.clamp
import dev.uem.em.core.counted
import dev.uem.em.core.formatMoney
import dev.uem.em.model.CareerEntry
import dev.uem.em.model.League
import dev.uem.em.model.Message
import dev.uem.em.model.News
import dev.uem.em.model.Org
import dev.uem.em.model.Player
import dev.uem.em.model.Team
import dev.uem.em.model.Transfer
import dev.uem.em.model.World
import dev.uem.em.sim.Lineups
import dev.uem.em.titles.Catalogue
import kotlinx.serialization.Serializable
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** The players a club keeps out of an expansion draft. */
@Serializable
class KeptList(val team: Int, val players: MutableList<Int> = ArrayList())

/** One turn of an expansion draft: [team] took [player] from [from], which got [paid] from the league. [player] -1: the club passed. */
@Serializable
class DraftTurn(val team: Int, val player: Int = -1, val from: Int = -1, val paid: Double = 0.0)

/** The expansion draft of a league that takes in new clubs for [season] (see [ExpansionDraft]). */
@Serializable
class LeagueDraft(
    val leagueId: Int,
    val season: Int,
    var status: Int = 0,
    /** The day the lists closed. */
    var day: Int = 0,
    /** Whose turn it is, pick by pick. */
    val turns: MutableList<Int> = ArrayList(),
    val done: MutableList<DraftTurn> = ArrayList(),
    /** The clubs that can lose a player. */
    val members: MutableList<Int> = ArrayList(),
    /** Whom each of them keeps: yours as you choose, the others' from the day the lists close. */
    val kept: MutableList<KeptList> = ArrayList(),
    /** What your organisation offers for one of the new places (0: nothing). */
    var bid: Double = 0.0,
)

/**
 * The expansion draft: when a top league takes in new clubs ([dev.uem.em.comp.Leagues], "expandleague"), they do not start from nothing. Every club of the
 * league keeps all but one of a line-up (four of five); on New Year's Day the new ones pick from the others in turns, in an order that is drawn, there and back.
 * No club loses more than one player, and the league pays it for them. A player brings the contract they have. What the picks leave open, the new clubs
 * sign elsewhere. A club that comes up with its own players picks two at most.
 *
 * Yours can be on both sides: you name whom you keep until 31 December, and when yours is one of the new clubs, the draft waits for you on 1 January.
 */
object ExpansionDraft {
    const val OPEN = 0
    const val PICKING = 1
    const val DONE = 2
    /** The league did not grow after all. */
    const val OFF = 3

    /** What the league pays a club for the player it loses, as a share of the market value. */
    const val PAID = 1.2
    /** How many a club that comes with its own players may pick. */
    const val EXTRA = 2

    /** What careers, contracts and the list of transfers call such a move. */
    const val TAKEN = "expansion draft"

    /** How many players a club keeps. */
    fun keeps(titleId: String) = Catalogue.get(titleId).teamSize - 1

    fun of(w: World, l: League, season: Int): LeagueDraft? = w.drafts.lastOrNull { it.leagueId == l.id && it.season == season && it.status != OFF }

    /** The draft a league's page tells about: the coming one, the one that goes on, or this season's. */
    fun near(w: World, l: League): LeagueDraft? = w.drafts.lastOrNull { it.leagueId == l.id && it.status != OFF && (it.status != DONE || it.season == w.season) }

    private fun clubs(w: World, l: League) = l.teamIds.map { w.teams[it] }.filter { it.active && it.parentId < 0 }
    /** Your club among a league's. */
    fun mine(w: World, l: League): Team? = clubs(w, l).firstOrNull { w.isUserTeam(it.id) }

    /** The players of a club a draft is about: under contract for [season], and really theirs. */
    fun squad(w: World, team: Team, season: Int): List<Player> = team.roster.map { w.players[it] }
        .filter { it.teamId == team.id && !it.retired && it.loanFrom < 0 && it.callUpFrom < 0 && it.preContractTeam < 0 && it.contractEnd >= season }

    /** What the league pays a club that loses this player. */
    fun pays(w: World, p: Player): Double = (Economy.marketValue(w, p) * PAID / 1000).roundToInt() * 1000.0

    /** What came of a pick: the player's games for the club that took them, and their average rating in those. */
    fun since(w: World, d: LeagueDraft, x: DraftTurn): Pair<Int, Double> {
        val lines = w.players[x.player].stats.filter { it.teamId == x.team && it.season >= d.season && it.titleId == w.teams[x.team].titleId }
        val games = lines.sumOf { it.gp }
        return games to if (games == 0) 0.0 else lines.sumOf { it.ratingSum } / games
    }

    /** What a player is worth to a club's plans: how good they are, and how much better they can get. */
    fun worth(w: World, p: Player): Double = p.ca + max(0.0, p.pa - p.ca) * clamp((25 - Dates.ageAt(p.birth, w.day)) / 8.0, 0.0, 0.7)

    /** Whom a club keeps: the ones you named as far as they are still there, then the best of the others. */
    fun kept(w: World, d: LeagueDraft, team: Team): List<Int> {
        val all = squad(w, team, d.season)
        val named = d.kept.firstOrNull { it.team == team.id }?.players.orEmpty().filter { id -> all.any { it.id == id } }
        return (named + all.filter { it.id !in named }.sortedWith(compareByDescending<Player> { worth(w, it) }.thenBy { it.id }).map { it.id }).take(keeps(team.titleId))
    }

    /** You name a player to keep, or take the name off your list. */
    fun name(w: World, d: LeagueDraft, team: Team, p: Player): Academies.Result {
        if (d.status != OPEN) return Academies.Result(false, "The lists are closed.")
        val list = d.kept.firstOrNull { it.team == team.id } ?: KeptList(team.id).also { d.kept.add(it) }
        val all = squad(w, team, d.season).mapTo(HashSet()) { it.id }
        list.players.removeAll { it !in all }
        return when {
            list.players.remove(p.id) -> Academies.Result(true, "${p.handle} can be picked.")
            p.id !in all -> Academies.Result(false, "${p.handle} has no contract for ${d.season}.")
            list.players.size >= keeps(team.titleId) -> Academies.Result(false, "You keep ${keeps(team.titleId)}. Take somebody off the list first.")
            else -> { list.players.add(p.id); Academies.Result(true, "You keep ${p.handle}.") }
        }
    }

    /** The staff's list: the best ones. */
    fun leaveToStaff(d: LeagueDraft, team: Team) { d.kept.removeAll { it.team == team.id } }

    // ------------------------------------------------------------------ a place for your organisation

    /** Whether your organisation could have one of the new places: it has no team in the game and is at home where the league is. */
    fun mayBid(w: World, l: League): Boolean = w.orgs.getOrNull(w.userOrg)?.let { country(w, it, l) } != null
    private fun country(w: World, o: Org, l: League): String? =
        if (Expansion.free(w, o, l.titleId)) Expansion.homes(w, o).firstOrNull { PastPlaces.fits(l, it) } else null

    /** You offer [sum] for a place (0: you take the offer back). It is paid on 1 January, if nobody offers more. */
    fun offer(w: World, d: LeagueDraft, sum: Double): Academies.Result {
        val l = w.leagues[d.leagueId]; val o = w.orgs.getOrNull(w.userOrg)
        if (sum <= 0) { d.bid = 0.0; return Academies.Result(true, "The offer is withdrawn.") }
        return when {
            d.status != OPEN || o == null || !mayBid(w, l) -> Academies.Result(false, "There is no place to bid for.")
            !Roles.can(w, "expansion") -> Academies.Result(false, Roles.denyReason(w, "expansion"))
            sum < Leagues.entryFee(l) -> Academies.Result(false, "The league asks for ${formatMoney(Leagues.entryFee(l))} at least.")
            sum > o.balance -> Academies.Result(false, "${o.name} have ${formatMoney(o.balance)}.")
            else -> { d.bid = sum; Academies.Result(true, "Offered: ${formatMoney(sum)} for a place in ${l.short}.") }
        }
    }

    /** 1 January: who gets the place your organisation offered for, and for how much (null: you made no offer that counts). [others]: what the others offer. */
    internal fun settle(w: World, l: League, season: Int, others: Map<Org, Double>): Pair<Org, Double>? {
        val d = w.drafts.lastOrNull { it.leagueId == l.id && it.season == season && it.status == OPEN && it.bid > 0 } ?: return null
        val me = w.orgs.getOrNull(w.userOrg) ?: return null
        fun no(why: String) { w.inbox.add(Message(w.day, OFFICE, "${l.short} expansion draft: no place for ${me.name}", "$why Nothing was paid.")) }
        if (!mayBid(w, l)) { no("${me.name} have a team in the game already."); return null }
        if (d.bid > me.balance) { no("${me.name} could not pay the ${formatMoney(d.bid)} they offered on 1 January."); return null }
        val best = others.filterKeys { it.id != me.id }.maxByOrNull { it.value }?.takeIf { it.value > d.bid } ?: return me to d.bid
        no("${best.key.name} offered ${formatMoney(best.value)}, more than your ${formatMoney(d.bid)}.")
        return best.toPair()
    }

    // ------------------------------------------------------------------ the draft

    /** A league will take in new clubs: the clubs in it hear about the draft. */
    fun announce(w: World, l: League, season: Int) {
        if (w.drafts.any { it.leagueId == l.id && it.season == season && it.status != OFF }) return
        w.drafts.add(LeagueDraft(l.id, season))
        val team = mine(w, l) ?: return
        val n = keeps(l.titleId)
        w.inbox.add(Message(w.day, OFFICE, "${l.short} expansion draft: name $n players to keep", "Two clubs join ${l.name} in $season. On 1 January $season they pick players from the clubs that are in it. " +
            "${team.name} keep $n; of the others, one at most can go, and the league pays ${(PAID * 100).roundToInt()} % of the market value for them. You can change your list until 31 December. " +
            "Without one your staff keep the $n best."))
    }

    private const val OFFICE = "Competition office"
    fun wrote(w: World, m: Message): LeagueDraft? = if (m.from != OFFICE || "expansion draft" !in m.subject) null else w.drafts.lastOrNull { d -> w.leagues.getOrNull(d.leagueId)?.let { m.subject.startsWith(it.short) } == true }

    /** The league does not grow after all. */
    fun off(w: World, leagueId: Int, season: Int) {
        for (d in w.drafts) if (d.leagueId == leagueId && d.season <= season && d.status == OPEN) {
            d.status = OFF
            val l = w.leagues[leagueId]
            if (d.bid > 0 || mine(w, l) != null) w.inbox.add(Message(w.day, OFFICE, "${l.short} expansion draft: called off", "${l.name} do not grow in ${d.season} after all. Everybody stays where they are${if (d.bid > 0) ", and nothing was paid" else ""}."))
        }
    }

    /** New Year's Day: the lists are closed, and the new clubs ([fresh], already in the league) pick. */
    fun hold(w: World, l: League, fresh: List<Team>, season: Int) {
        if (fresh.isEmpty()) return
        val d = w.drafts.lastOrNull { it.leagueId == l.id && it.season == season && it.status == OPEN } ?: LeagueDraft(l.id, season).also { w.drafts.add(it) }
        val old = clubs(w, l).filter { it !in fresh }
        for (t in old) { val k = kept(w, d, t); d.kept.removeAll { it.team == t.id }; d.kept.add(KeptList(t.id, k.toMutableList())); d.members.add(t.id) }
        d.status = PICKING; d.day = w.day
        for (t in fresh) if (t.country.isEmpty()) w.orgs[t.orgId].let { o -> t.country = Expansion.homes(w, o).firstOrNull { PastPlaces.fits(l, it) } ?: o.country }
        val order = rng(w, d).shuffle(fresh.toMutableList())
        val size = Catalogue.get(l.titleId).teamSize
        val most = old.size / fresh.size
        val wants = order.associate { it.id to min(if (it.roster.size < size) size else EXTRA, most) }
        for (round in 0 until size) for (t in if (round % 2 == 0) order else order.reversed()) if (round < wants.getValue(t.id)) d.turns.add(t.id)
        order.firstOrNull { w.isUserTeam(it.id) }?.let { team ->
            w.inbox.add(Message(w.day, OFFICE, "${l.short} expansion draft: ${team.name} pick today", "${team.name} are one of the new clubs of ${l.name}. You have ${counted(wants.getValue(team.id), "pick")} among the players the other clubs did not keep. " +
                "Whoever you take brings the contract they have. If you go on to the next day, your staff pick for you."))
        }
        play(w, d)
    }

    private fun rng(w: World, d: LeagueDraft) = Rng.derive(w.seed, "expansion-draft", d.season, d.leagueId)

    fun turn(w: World, d: LeagueDraft): Team? = if (d.status == PICKING) d.turns.getOrNull(d.done.size)?.let { w.teams[it] } else null
    /** The draft in which it is your turn. */
    fun waits(w: World): LeagueDraft? = if (w.drafts.isEmpty()) null else w.drafts.firstOrNull { d -> turn(w, d)?.let { yours(w, it) } == true }
    private fun yours(w: World, t: Team) = w.isUserTeam(t.id) && !w.autopilot && Roles.can(w, "transfers")
    /** The new clubs of drafts that go on: they sign nobody else until they have picked. */
    fun picking(w: World): Set<Int> = if (w.drafts.none { it.status == PICKING }) emptySet() else w.drafts.filter { it.status == PICKING }.flatMapTo(HashSet()) { it.turns }

    /** Who can be picked: the players nobody kept, of the clubs that have not lost one yet. */
    fun pool(w: World, d: LeagueDraft): List<Player> {
        val lost = d.done.mapTo(HashSet()) { it.from }
        return d.members.filter { it !in lost }.flatMap { id ->
            val k = d.kept.firstOrNull { it.team == id }?.players.orEmpty()
            squad(w, w.teams[id], d.season).filter { it.id !in k }
        }
    }

    /** Why a club cannot take a player, or null. */
    fun refuses(w: World, team: Team, p: Player): String? =
        Imports.blocks(w, team, p) ?: SalaryCap.blocks(w, team, p.salary) ?: if (team.roster.size >= Deals.maxRoster(team.titleId)) "${team.name} have a full roster." else null

    /** Your pick (null: you pass); the others pick until it is your turn again. */
    fun pick(w: World, d: LeagueDraft, p: Player?): Academies.Result {
        val team = turn(w, d)?.takeIf { w.isUserTeam(it.id) } ?: return Academies.Result(false, "It is not your turn.")
        if (p != null) {
            if (pool(w, d).none { it.id == p.id }) return Academies.Result(false, "${p.handle} can no longer be picked.")
            refuses(w, team, p)?.let { return Academies.Result(false, it) }
        }
        take(w, d, team, p)
        play(w, d)
        return Academies.Result(true, if (p == null) "${team.name} pass." else "${p.handle} plays for ${team.name} now.")
    }

    /** Your staff pick this time. */
    fun staffPick(w: World, d: LeagueDraft): Academies.Result = turn(w, d)?.let { pick(w, d, choice(w, d, it)) } ?: Academies.Result(false, "The draft is over.")

    /** The next day begins: whoever has not picked has the staff do it. */
    fun close(w: World) { for (d in w.drafts) if (d.status == PICKING) play(w, d, all = true) }

    private fun play(w: World, d: LeagueDraft, all: Boolean = false) {
        while (true) {
            val team = turn(w, d) ?: break
            if (!all && yours(w, team)) return
            take(w, d, team, choice(w, d, team))
        }
        if (d.status == PICKING) finish(w, d)
    }

    /** Whom a club takes: for the positions it still needs the best one it can pay, otherwise somebody clearly better than who plays there. */
    fun choice(w: World, d: LeagueDraft, team: Team): Player? {
        val t = Catalogue.get(team.titleId)
        val fits = Imports.fitter(w, team)
        val here = team.roster.map { w.players[it] }.filter { !it.retired }
        val pool = pool(w, d).filter { fits(it) && refuses(w, team, it) == null }
        val open = t.lineup.toMutableList().also { for (p in here) it.remove(p.mainRole) }
        val gaps = pool.filter { it.mainRole in open }
        if (gaps.isNotEmpty()) {
            // The wages of a usual club of the league, shared out over the places that are still open (one star may cost more).
            val usual = d.members.map { Economy.wages(w, w.teams[it]) }.sorted().let { it[it.size / 2] }
            val most = max(0.0, usual * 1.15 - here.sumOf { it.salary }) / open.size * 1.8
            return gaps.filter { it.salary <= most }.maxWithOrNull(compareBy<Player> { worth(w, it) }.thenByDescending { it.id }) ?: gaps.minByOrNull { it.salary }
        }
        return pool.map { p -> p to p.ca - (here.filter { it.mainRole == p.mainRole }.maxOfOrNull { it.ca } ?: 0.0) }.filter { it.second >= 2.0 }.maxByOrNull { it.second }?.first
    }

    private fun take(w: World, d: LeagueDraft, team: Team, p: Player?) {
        if (p == null) { d.done.add(DraftTurn(team.id)); return }
        val from = w.teams[p.teamId]
        val paid = pays(w, p)
        for (o in w.offers) if (o.playerId == p.id && (o.status == "pending" || o.status == "accepted")) o.status = "withdrawn"
        from.roster.remove(p.id); from.lineup.replaceAll { if (it == p.id) -1 else it }
        w.transfers.add(Transfer(w.day, w.season, p.id, from.id, team.id, paid, TAKEN))
        p.teamId = team.id; p.joinedDay = w.day; p.listed = false; p.saleRights = null
        Imports.onJoin(w, p, team)
        team.roster.add(p.id)
        Holds.onJoin(w, p, team)
        p.career.add(CareerEntry(w.season, w.day, team.id, TAKEN))
        if (w.isUserTeam(team.id)) w.scouting[p.id] = 100
        Contracts.record(w, p, TAKEN)
        Economy.ledger(w, w.orgs[from.orgId], "expansion", paid, "${w.leagues[d.leagueId].short} expansion draft: ${p.handle} to ${team.name}")
        d.done.add(DraftTurn(team.id, p.id, from.id, paid))
    }

    /** Everybody has picked: the new clubs sign whom they still need, the clubs that lost a player look for another one. */
    private fun finish(w: World, d: LeagueDraft) {
        d.status = DONE
        val l = w.leagues[d.leagueId]
        val rng = rng(w, d)
        val fresh = d.turns.distinct().map { w.teams[it] }
        val taken = d.done.filter { it.player >= 0 }
        for (t in fresh) { if (!w.isUserTeam(t.id)) Market.complete(w, t, rng); ready(w, t) }
        for (x in taken) w.teams[x.from].let { t -> if (!w.isUserTeam(t.id) && Market.hasMissingRole(w, t)) Market.complete(w, t, rng, 0); ready(w, t) }
        fun picks(t: Team) = taken.filter { it.team == t.id }.joinToString(", ") { "${w.players[it.player].handle} (${w.teams[it.from].name})" }
        w.news.add(News(w.day, "${l.short} expansion draft: ${counted(taken.size, "player")} change clubs", fresh.joinToString(" ") { t -> picks(t).let { if (it.isEmpty()) "${t.name} take nobody." else "${t.name} pick $it." } } +
            " No club loses more than one player, and the league pays for each of them.", (fresh.map { it.id } + taken.map { it.from }).distinct().take(8)))
        val mine = d.members.map { w.teams[it] }.firstOrNull { w.isUserTeam(it.id) } ?: return
        val lost = taken.firstOrNull { it.from == mine.id }
        w.inbox.add(if (lost == null) Message(w.day, OFFICE, "${l.short} expansion draft: ${mine.name} lose nobody", "The new clubs have picked, and none of them took a player of ${mine.name}.")
            else Message(w.day, OFFICE, "${l.short} expansion draft: ${w.players[lost.player].handle} goes to ${w.teams[lost.team].name}", "The league pays ${mine.name} ${formatMoney(lost.paid)}." +
                if (Market.hasMissingRole(w, mine)) " The transfer window is open. If the line-up has a gap tomorrow, your staff sign a free agent for one season." else ""))
    }

    private fun ready(w: World, t: Team) { t.lineup = Lineups.auto(w, t); t.lineupSig = 0; if (w.isUserTeam(t.id)) t.manualLineup = false }
}
