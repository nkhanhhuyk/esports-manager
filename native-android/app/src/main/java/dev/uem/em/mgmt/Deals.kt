package dev.uem.em.mgmt

import dev.uem.em.comp.Season
import dev.uem.em.core.Dates
import dev.uem.em.core.Rng
import dev.uem.em.core.clamp
import dev.uem.em.core.counted
import dev.uem.em.core.formatMoney
import dev.uem.em.core.whose
import dev.uem.em.model.CareerEntry
import dev.uem.em.model.Fixture
import dev.uem.em.model.Message
import dev.uem.em.model.News
import dev.uem.em.model.Player
import dev.uem.em.model.PreTerms
import dev.uem.em.model.Team
import dev.uem.em.model.Transfer
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue
import kotlin.math.abs
import kotlin.math.max

/**
 * More deals and team life (ported in spirit from the web version): loans, player-for-player trades,
 * pre-contracts, roster limits, delegated decisions, fans and rivalries, weekly scrims.
 */
object Deals {
    fun maxRoster(titleId: String) = Catalogue.get(titleId).teamSize + 5

    // ------------------------------------------------------------------ loans

    /** Loan a young bench player to a club in a lower league (or without a league place) until season end. */
    /** [to]: the club chosen (see [LoanCheck.places]); -1: the one nearest in level. */
    fun loanOut(w: World, playerId: Int, withOption: Boolean = false, to: Int = -1): Market.Reply {
        if (Market.frozen(w)) return Market.Reply(false, Market.FROZEN_TEXT)
        if (Season.over(w)) return Market.Reply(false, "The season is over: players can go out on loan again from 1 January.")
        val p = w.players[playerId]
        val from = w.teams.getOrNull(p.teamId) ?: return Market.Reply(false, "Not on a team.")
        if (p.loanFrom>=0 || p.retired) return Market.Reply(false,"Not available for loan.")
        if (dev.uem.em.core.Dates.ageAt(p.birth, w.day) > 22) return Market.Reply(false, "Only players aged 22 or younger can be loaned out.")
        if (p.id in from.lineup && !from.manualLineup && from.lineup.count { it >= 0 } <= Catalogue.get(from.titleId).teamSize) return Market.Reply(false, "${p.handle} is a starter.")
        val dest = borrowers(w, p, from).let { l -> if (to >= 0) l.firstOrNull { it.id == to } else l.minByOrNull { abs(it.elo - from.elo + 150) } } ?: return Market.Reply(false, if (to >= 0) "${w.teams[to].name} cannot take the player on loan." else "No club can take the player on loan.")
        from.roster.remove(p.id)
        from.lineup.replaceAll { if (it == p.id) -1 else it }
        p.loanPrice = if (withOption) Economy.marketValue(w,p)*1.1 else 0.0
        p.loanFrom = from.id
        p.loanUntil = w.season
        w.loansOut = null
        p.teamId = dest.id
        dev.uem.em.mgmt.Imports.onJoin(w, p, dest)
        dest.roster.add(p.id)
        p.career.add(CareerEntry(w.season, w.day, dest.id, "loan"))
        w.transfers.add(Transfer(w.day, w.season, p.id, from.id, dest.id, 0.0, "loan"))
        LoanCheck.begin(w, p)
        return Market.Reply(true, "${p.handle} joins ${dest.name} on loan until the end of ${w.season} (wages split 50/50).")
    }

    /** Clubs that could take a player of [from] on loan: another league of the game (a second team without one plays no official match), a free place, room for an import. */
    internal fun borrowers(w: World, p: Player, from: Team): List<Team> {
        val league = w.leagues.getOrNull(from.leagueId)
        return w.teams.filter { it.active && it.titleId == p.titleId && it.leagueId >= 0 && it.id != from.id && !w.isUserTeam(it.id) && it.nationalOf.isEmpty() && it.kind.isEmpty() && it.roster.size < maxRoster(it.titleId) && (league == null || it.leagueId != from.leagueId) && Imports.room(w, it, p) }
    }

    /** New Year: loaned players return home. */
    fun returnLoans(w: World) {
        for (p in w.players) if (p.loanFrom >= 0 && p.loanUntil < w.season) loanBack(w, p)
    }

    /** A player on loan goes home. */
    internal fun loanBack(w: World, p: Player) {
        val home = w.teams[p.loanFrom]
        w.teams.getOrNull(p.teamId)?.let { it.roster.remove(p.id); it.lineup.replaceAll { x -> if (x == p.id) -1 else x } }
        val loanTeam = p.teamId
        p.teamId = home.id
        home.roster.add(p.id)
        p.career.add(CareerEntry(w.season, w.day, home.id, "loan return"))
        w.transfers.add(dev.uem.em.model.Transfer(w.day, w.season, p.id, loanTeam, home.id, 0.0, "loan return"))
        if (w.isUserTeam(home.id)) w.inbox.add(Message(w.day, "Loans", "${p.handle} returns from loan", "${p.handle} is back (CA ${dev.uem.em.sim.Scale.text(p.ca)}, potential ${dev.uem.em.sim.Scale.text(p.pa)})."))
        p.loanFrom = -1
        w.loansOut = null
        LoanCheck.end(w, p)
        val price=p.loanPrice
        p.loanPrice=0.0
        if(price>0) TransferTerms.exercise(w,p,loanTeam,price)
    }

    // ------------------------------------------------------------------ trades

    /** Swap one of your players (plus cash either way) for another club's player. Decided at once. */
    fun trade(w: World, myPlayer: Int, theirPlayer: Int, cash: Double): Market.Reply {
        val mine = w.players[myPlayer]
        val theirs = w.players[theirPlayer]
        if (mine.loanFrom >= 0 || theirs.loanFrom >= 0 || mine.retired || theirs.retired ||
            mine.teamId == theirs.teamId || !cash.isFinite()) return Market.Reply(false, "Players unavailable for trade.")
        val myTeam = w.teams.getOrNull(mine.teamId) ?: return Market.Reply(false, "Not on your team.")
        val other = w.teams.getOrNull(theirs.teamId) ?: return Market.Reply(false, "${theirs.handle} is a free agent.")
        if (Market.frozen(w)) return Market.Reply(false, Market.FROZEN_TEXT)
        if (!Market.inWindow(w,myTeam) || !Market.inWindow(w,other)) return Market.Reply(false, "Trades are only possible while a transfer window is open.")
        if (mine.titleId != theirs.titleId) return Market.Reply(false, "Both players must play the same game.")
        if (cash > 0 && w.orgs[myTeam.orgId].balance < cash) return Market.Reply(false, "Not enough money.")
        val give = Economy.marketValue(w, mine) + cash
        val get = Economy.marketValue(w, theirs) * (if (theirs.id in other.lineup) 1.1 else 0.95)
        val needs = other.roster.count { w.players[it].mainRole == mine.mainRole } <= 1 || mine.ca >= theirs.ca - 2
        if (Holds.held(w, theirs)) return Market.Reply(false, "${other.name} are not looking to move ${theirs.handle}.")
        if (Holds.held(w, mine)) return Market.Reply(false, "${other.name} are not interested in ${mine.handle} right now.")
        if (give < get || !needs) return Market.Reply(false, "${other.name} decline: they value ${theirs.handle} at about ${formatMoney(get)} and want a fair exchange.")
        // Salary caps: neither club may go over a hard cap by taking on the bigger wage.
        SalaryCap.blocks(w, myTeam, theirs.salary, mine.salary)?.let { return Market.Reply(false, it) }
        SalaryCap.blocks(w, other, mine.salary, theirs.salary)?.let { return Market.Reply(false, "${other.name} decline: ${whose(mine.handle)} wage would take them over their league's hard salary cap.") }
        // Import limits (whole rosters): counted after the swap on both sides.
        Imports.blocks(w, myTeam, theirs, leaving = listOf(mine.id))?.let { return Market.Reply(false, it) }
        Imports.blocks(w, other, mine, leaving = listOf(theirs.id))?.let { return Market.Reply(false, "${other.name} decline: $it") }
        // Swap. No resale fee applies to a player swap.
        mine.saleRights=null; theirs.saleRights=null
        myTeam.roster.remove(mine.id); other.roster.remove(theirs.id)
        myTeam.lineup.replaceAll { if (it == mine.id) -1 else it }; other.lineup.replaceAll { if (it == theirs.id) -1 else it }
        mine.teamId = other.id; theirs.teamId = myTeam.id
        dev.uem.em.mgmt.Imports.onJoin(w, mine, other); dev.uem.em.mgmt.Imports.onJoin(w, theirs, myTeam)
        other.roster.add(mine.id); myTeam.roster.add(theirs.id)
        Holds.onJoin(w, mine, other); Holds.onJoin(w, theirs, myTeam)
        Contracts.record(w, mine, "traded"); Contracts.record(w, theirs, "traded")
        mine.career.add(CareerEntry(w.season, w.day, other.id, "traded")); theirs.career.add(CareerEntry(w.season, w.day, myTeam.id, "traded"))
        if (cash != 0.0) { Economy.ledger(w, w.orgs[myTeam.orgId], "trade", -cash, "Trade: ${mine.handle} for ${theirs.handle}"); Economy.ledger(w, w.orgs[other.orgId], "trade", cash, "Trade: ${theirs.handle} for ${mine.handle}") }
        w.transfers.add(Transfer(w.day, w.season, mine.id, myTeam.id, other.id, cash, "trade"))
        w.transfers.add(Transfer(w.day, w.season, theirs.id, other.id, myTeam.id, 0.0, "trade"))
        w.news.add(News(w.day, "Trade: ${mine.handle} for ${theirs.handle}", "${myTeam.name} and ${other.name} swap ${mine.handle} and ${theirs.handle}${if (cash > 0) " (+${formatMoney(cash)})" else ""}."))
        myTeam.manualLineup = false
        return Market.Reply(true, "Trade done: ${theirs.handle} joins ${myTeam.name}.")
    }

    // ------------------------------------------------------------------ pre-contracts

    /**
     * A player in the last year of their contract (from September), or a free agent once the season is over, agrees to join on
     * 1 January for [years] seasons with the clauses of [terms].
     */
    fun preContract(w: World, playerId: Int, teamId: Int, salary: Double, years: Int = 2, terms: Clauses.Terms = Clauses.Terms.usual(salary)): Market.Reply {
        val p = w.players[playerId]
        val team = w.teams[teamId]
        if (p.titleId != team.titleId || !team.active || p.retired || p.loanFrom >= 0 || p.teamId == team.id ||
            p.preContractTeam >= 0 || !salary.isFinite() || salary <= 0)
            return Market.Reply(false, "This pre-contract is unavailable.")
        if (p.teamId < 0) return Market.Reply(false, "${p.handle} is a free agent: offer a contract instead.")
        if (!mayAgree(w, p)) return Market.Reply(false, "Pre-contracts are possible from September with players whose contract ends this season or whose team is given up.")
        full(w, team)?.let { return Market.Reply(false, it) }
        val ask = Market.asking(w, team, p) * 1.05
        if (Clauses.ratio(w, p, team, salary, years, ask, terms) < 1.0) return Market.Reply(false, "${p.handle} wants about ${formatMoney(ask)} to commit now.")
        limits(w, team, p, salary, w.season + 1)?.let { return Market.Reply(false, it) }
        agree(p, team, salary, years, terms)
        return Market.Reply(true, "${p.handle} agrees to join ${team.name} on 1 January, until the end of ${w.season + years}.")
    }

    /**
     * Whether a player under contract may agree terms with another club now: from 1 September of the contract's last year, and at once when the team is
     * given up at the end of the year ([Exits]).
     */
    fun mayAgree(w: World, p: Player): Boolean = p.teamId >= 0 && p.preContractTeam < 0 && p.contractEnd >= w.season && w.day >= Dates.day(w.season, 9, 1) &&
        (p.contractEnd == w.season || Exits.leaving(w, p.teamId))

    internal fun agree(p: Player, team: Team, salary: Double, years: Int, terms: Clauses.Terms) {
        p.preContractTeam = team.id
        p.preContractSalary = salary
        p.preTerms = PreTerms(years, terms.signing, terms.perf, terms.buyout)
    }

    /** Why a club has no place on next season's roster for another player who joins on 1 January, or null. */
    internal fun full(w: World, team: Team): String? {
        val stay = team.roster.count { id -> w.players[id].let { p -> !p.retired && p.contractEnd > w.season && p.loanFrom < 0 } }
        val back = w.players.count { it.loanFrom == team.id && it.contractEnd > w.season }
        val coming = w.players.filter { it.preContractTeam == team.id }
        return if (stay + back + coming.size < maxRoster(team.titleId)) null
            else "${team.name} already have ${stay + back + coming.size} players for ${w.season + 1} (maximum ${maxRoster(team.titleId)}" + (if (coming.isEmpty()) ")." else ", ${coming.joinToString { it.handle }} among them).")
    }

    /** A free agent: no club, and nobody they have promised to come to on 1 January. */
    fun free(p: Player): Boolean = p.teamId < 0 && !p.retired && p.preContractTeam < 0

    /** The players a club has in [season] as things stand: contracts that go on, and before the season begins also who comes back from a loan or has agreed to come. */
    private fun squadOf(w: World, team: Team, season: Int): List<Player> {
        val stay = team.roster.map { w.players[it] }.filter { !it.retired && it.teamId == team.id && it.loanFrom < 0 && it.contractEnd >= season }
        return if (season == w.season) stay else stay + w.players.filter { !it.retired && ((it.loanFrom == team.id && it.contractEnd >= season) || it.preContractTeam == team.id) }
    }

    /**
     * Why [p] cannot come on 1 January of [season] at [salary] under the league's hard cap or its import limit (null: they can). Only who is there then counts, not
     * the players whose contracts end the evening before. When the agreement is carried out, it is kept if it fitted the rules it was made under: like every
     * contract signed before a new cap, and a club over a new import limit has its season of grace (until 30 Dec 2026 a cap decided for the new season undid it).
     */
    internal fun limits(w: World, team: Team, p: Player, salary: Double, season: Int): String? {
        if (Exits.leaving(w, team.id)) return "${team.name} are given up at the end of the year."
        if (team.leagueId < 0 || team.nationalOf.isNotEmpty() || team.kind.isNotEmpty()) return null
        val others = squadOf(w, team, season).filter { it.id != p.id }
        val now = SalaryCap.rules(w, team.leagueId, season) ?: SalaryCap.current(w, team)
        val then = if (season == w.season) SalaryCap.rules(w, team.leagueId, season - 1) ?: now else now
        val lg = w.leagues.getOrNull(team.leagueId)?.short ?: "The league"
        if (now?.cap == SalaryCap.HARD && then?.cap == SalaryCap.HARD && now.capAmount > 0 && then.capAmount > 0) {
            val cap = maxOf(now.capAmount, then.capAmount)
            val wages = others.sumOf { if (it.teamId == team.id) it.salary else if (it.preContractTeam == team.id) it.preContractSalary else it.salary } + salary
            if (wages > cap) return "$lg has a hard salary cap of ${formatMoney(cap)}: ${whose(team.name)} player wages for $season would be ${formatMoney(wages)}. Free up ${formatMoney(wages - cap)} first."
        }
        val a = now?.imports ?: Imports.cap(w, team); val b = then?.imports ?: a
        if (a < 0 || b < 0 || !Imports.isImport(w, p, team)) return null
        val limit = maxOf(a, b); val imports = others.count { Imports.isImport(w, it, team) }
        return if (imports < limit) null else "$lg allows ${counted(limit, "import")} on a roster, substitutes included: ${team.name} already have $imports for $season. ${p.handle} would be an import there."
    }

    fun executePreContracts(w: World) {
        for (p in w.players) {
            if (p.preContractTeam < 0) continue
            val team = w.teams[p.preContractTeam]
            // Rollover has advanced the season and returned loans. Respect contracts signed since September.
            val why = when {
                p.retired || p.loanFrom >= 0 || !team.active || p.titleId != team.titleId -> "Player or team unavailable."
                p.teamId >= 0 && p.contractEnd >= w.season && !Exits.leaving(w, p.teamId) -> "They are still under contract."
                p.teamId == team.id || p.id in team.roster -> "They have already joined."
                else -> limits(w, team, p, p.preContractSalary, w.season)
            }
            if (why != null) {
                if (w.isUserTeam(team.id)) w.inbox.add(Message(w.day, "Player affairs", "Pre-contract void: ${p.handle}", "${p.handle} cannot join: $why"))
                p.preContractTeam = -1
                p.preContractSalary = 0.0
                p.preTerms = null
                continue
            }
            val terms = p.preTerms
            w.teams.getOrNull(p.teamId)?.let { it.roster.remove(p.id); it.lineup.replaceAll { x -> if (x == p.id) -1 else x } }
            p.teamId = team.id
            dev.uem.em.mgmt.Imports.onJoin(w, p, team)
            team.roster.add(p.id)
            p.salary = p.preContractSalary
            p.preContractSalary = 0.0
            p.contractEnd = w.season + (terms?.years ?: 2) - 1
            Holds.onJoin(w, p, team)
            Contracts.record(w, p, "pre-contract", terms?.let { Clauses.Terms(it.signing, it.perf, it.buyout) })
            if (terms != null && terms.signing > 0) Economy.ledger(w, w.orgs[team.orgId], "signing", -terms.signing, "Signing bonus: ${p.handle}")
            p.preTerms = null
            p.career.add(CareerEntry(w.season, w.day, team.id, "pre-contract"))
            w.transfers.add(Transfer(w.day, w.season, p.id, -1, team.id, 0.0, "pre-contract"))
            w.news.add(News(w.day, "${p.handle} joins ${team.name}", "${p.handle} arrives on a pre-contract."))
            p.preContractTeam = -1
        }
    }

    // ------------------------------------------------------------------ delegation

    /** Staff decisions the user delegated: answering bids and renewing key players. */
    // ------------------------------------------------------------------ fans and rivalries

    private fun key(a: Int, b: Int) = if (a < b) "$a|$b" else "$b|$a"
    fun rivalry(w: World, a: Int, b: Int) = w.rivalries[key(a, b)] ?: 0.0

    fun playerMove(w:World,seller:dev.uem.em.model.Team,buyer:dev.uem.em.model.Team,clause:Boolean,starter:Boolean) {
        if (seller.orgId==buyer.orgId || !starter && !clause) return
        val k=key(seller.id,buyer.id)
        val heat=w.rivalries[k] ?: 0.0
        if (clause || heat>0 || seller.region==buyer.region)
            w.rivalries[k]=(heat + if (clause) 14 else 6).coerceAtMost(100.0)
    }

    /** After a series: rivalries grow with close and important meetings; fans follow results. */
    fun afterSeries(w: World, f: Fixture) {
        val close = abs(f.scoreA - f.scoreB) <= 1 && f.bestOf > 1
        val playoff = f.nodeId.isNotEmpty()
        val k = key(f.a, f.b)
        val final = playoff && w.comps.getOrNull(f.compId)?.stages?.getOrNull(f.stageIdx)?.bracket?.any { it.fixtureId==f.id && it.isFinal }==true
        val added = 2 + (if (close) 3 else 0) + (if (playoff) 5 else 0) +
            (if (final) 8 else 0) + (if (f.winnerOdds in 1..300) 6 else 0) +
            (if (w.teams[f.a].region==w.teams[f.b].region) 1 else 0)
        w.rivalries[k] = clamp((w.rivalries[k] ?: 0.0) + added,0.0,100.0)
        val winOrg = w.orgs[w.teams[f.winner].orgId]
        val loseOrg = w.orgs[w.teams[if (f.winner == f.a) f.b else f.a].orgId]
        val heat = 1 + (w.rivalries[k] ?: 0.0) / 50
        Supporters.scale(w, winOrg, 0.0015 * heat * (if (playoff) 2 else 1))
        Supporters.scale(w, loseOrg, -0.0006 * heat)
        if ((w.rivalries[k] ?: 0.0) >= 60 && playoff && (w.isUserTeam(f.a) || w.isUserTeam(f.b))) w.news.add(News(w.day, "Rivalry: ${w.teams[f.a].short} vs ${w.teams[f.b].short}", "${w.teams[f.winner].name} win the latest chapter of the rivalry ${f.scoreA}-${f.scoreB}."))
    }

    /** Monthly: rivalries cool down. */
    fun monthly(w: World) {
        val it = w.rivalries.entries.iterator()
        while (it.hasNext()) { val e = it.next(); e.setValue(e.value * 0.93); if (e.value < 3) it.remove() }
    }

    fun rivalsOf(w: World, teamId: Int, n: Int = 3): List<Pair<Int, Double>> = w.rivalries.entries.mapNotNull { (k, v) ->
        val (a, b) = k.split('|').map { it.toInt() }
        when (teamId) { a -> b to v; b -> a to v; else -> null }
    }.sortedByDescending { it.second }.take(n)

    // ------------------------------------------------------------------ scrims

    /** Weekly: scrims build chemistry and sharpness but tire players. */
    fun weeklyScrims(w: World) {
        scrimLoads(w)
        // The blocks themselves: picks, results, what works on this patch.
        Scrims.weekly(w)
    }

    /** The week's scrim load on every team: chemistry and meta adaptation from practice, fatigue for the players. */
    fun scrimLoads(w: World) {
        for (team in w.teams) {
            if (!team.active || team.nationalOf.isNotEmpty()) continue
            val n = team.scrims.coerceIn(0, 6)
            team.chemistry = clamp(team.chemistry + n * 0.12, 20.0, 99.0)
            // Scrims and the staff who read the patch (analysts, draft coach) bring the team back up to speed.
            team.metaAdapt = clamp(team.metaAdapt + (n - 2) * 0.4 + 0.5 * ((Staffing.adaptLevel(w, team) - 30) / 70).coerceAtLeast(0.0), 30.0, 99.0)
            for (pid in team.lineup) if (pid >= 0) w.players[pid].fatigue = clamp(w.players[pid].fatigue + n * 1.4, 0.0, 100.0)
        }
    }
}
