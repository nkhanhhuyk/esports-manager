package dev.uem.em.mgmt

import dev.uem.em.comp.RegionalCalendar
import dev.uem.em.comp.Season
import dev.uem.em.core.Dates
import dev.uem.em.core.Pace
import dev.uem.em.core.Rng
import dev.uem.em.core.clamp
import dev.uem.em.core.formatMoney
import dev.uem.em.core.runAll
import dev.uem.em.core.whose
import dev.uem.em.model.CareerEntry
import dev.uem.em.model.Message
import dev.uem.em.model.News
import dev.uem.em.model.Offer
import dev.uem.em.model.Player
import dev.uem.em.model.Team
import dev.uem.em.model.Transfer
import dev.uem.em.model.World
import dev.uem.em.sim.Lineups
import dev.uem.em.titles.Catalogue
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Transfer market (ported in spirit from the web version's transfers and negotiations): windows (from 1 January to the day
 * before the league's split 1, and June: see comp.RegionalCalendar), free agents for short rosters at any time, club bids for
 * contracted players then personal terms, releases, renewals, AI clubs improving their rosters and bidding for the user's
 * players (answered from the inbox). Contracts end on 31 December: until then a finished season's rosters stay as they were
 * (comp.Season.over), and whoever signs in those weeks joins on 1 January (Deals.preContract).
 */
object Market {
    /** The first season keeps every roster as the real snapshot had it: no window, no AI signings. */
    fun frozen(w: World) = w.firstSeason > 0 && w.season == w.firstSeason
    const val FROZEN_TEXT = "No transfers in the first season: every roster stays as it started (an emergency signing is allowed only when a team cannot field a lineup). The first window opens on 1 January, when the second season begins."

    fun inWindow(w: World): Boolean = !frozen(w) && RegionalCalendar.open(w)
    fun inWindow(w: World, t: Team): Boolean = !frozen(w) && RegionalCalendar.open(w, t)

    /** Whether the transfer window is open and until when, or when the next one opens. */
    fun windowLabel(w: World, t: Team? = null): String = when {
        frozen(w) -> "No transfers before 1 Jan ${w.season + 1}"
        t != null && inWindow(w, t) -> "Open until ${Dates.short(RegionalCalendar.closes(w, t))}"
        t == null && inWindow(w) -> if (Dates.month(w.day) == 1) "Open until the day before split 1" else "Open until 30 Jun"
        Dates.month(w.day) < 6 -> "Opens on 1 Jun"
        else -> "Opens on 1 Jan"
    }

    /** The first season a contract signed today counts for: the next one once this season is over. */
    fun firstSeason(w: World) = if (Season.over(w)) w.season + 1 else w.season

    /** Days the winter window used to last (23 November to 12 January, until 24 Dec 2026). */
    private const val WINTER = 50.0
    /** The winter window now lasts one or two weeks: AI clubs are as much busier in it, so about as many moves are made. */
    fun rush(w: World, team: Team): Double = if (Dates.month(w.day) != 1) 1.0 else WINTER / (RegionalCalendar.closes(w, team) - Dates.day(w.season, 1, 1) + 1)

    /** Would this player start for the team (at his main position)? */
    fun wouldStart(w: World, team: Team, p: Player): Boolean {
        val t = Catalogue.get(team.titleId)
        val slot = t.lineup.indexOf(p.mainRole).takeIf { it >= 0 } ?: return false
        val cur = team.lineup.getOrNull(slot)?.takeIf { it >= 0 && it != p.id } ?: return true
        return p.ca >= w.players[cur].ca - 1
    }

    /**
     * Salary the player asks from this team: the market rate, more for a money-minded player, less from a
     * team that gives him what else he wants (winning, a starting place, prestige... see [Ambitions]).
     */
    fun asking(w: World, team: Team, p: Player): Double {
        // An amateur club of yours pays expenses, near a salary only for someone who could be a professional.
        if (AmateurJobs.runs(w, team)) return AmateurJobs.asking(w, team, p)
        val base = Economy.expectedSalary(p, team.titleId, team.region)
        // The club's general manager talks wages down (Staffing.wageFactor).
        val manager = if (w.isUserTeam(team.id)) 1.0-.002*ManagerRecord.fit(w,team) else 1.0
        return (base * Ambitions.askFactor(w, p, team) * Staffing.wageFactor(w, team) * manager / 500).roundToInt() * 500.0
    }

    /** A player who joined a club recently is not sold on again (no flipping within the same months). */
    const val SETTLE_DAYS = 150
    /** A club signs nobody more than this much weaker than the starter they would replace, however well their skills complete the lineup. */
    private const val WEAKER = 1.5
    /** How much better than the starter somebody without a club has to be before a club with a full lineup signs them. */
    private const val UPGRADE = 3.5
    /** How much better than the players of a club somebody may be whom its coaches sign when it cannot field a lineup. */
    private const val REACH = 6.0
    /** How many players a club signs at most on its last look of a window, and how many it asks for one position. */
    private const val LAST_SIGNINGS = 2
    private const val LAST_CHOICES = 12
    fun settled(w: World, p: Player) = !Holds.held(w, p) && (w.day - p.joinedDay >= SETTLE_DAYS || (p.listed && w.day - p.joinedDay >= 60))

    class Reply(val ok: Boolean, val text: String)

    /**
     * Contract offer to a free agent or own player (renewal), with its clauses ([terms]: signing bonus, performance
     * bonus, release clause; see [Clauses]). Decided at once.
     */
    /** [keen]: they have come to play for this very club (a guest of an open trial): only the terms are left to settle. */
    fun offerContract(w: World, playerId: Int, teamId: Int, salary: Double, years: Int, terms: Clauses.Terms = Clauses.Terms.usual(salary), keen: Boolean = false): Reply {
        val p = w.players[playerId]
        val team = w.teams[teamId]
        val org = w.orgs[team.orgId]
        if (p.teamId >= 0 && p.teamId != teamId) return Reply(false, "${p.handle} is under contract with ${w.teams[p.teamId].name}: make a bid to their club first.")
        if (p.titleId != team.titleId) return Reply(false, "${p.handle} plays ${Catalogue.get(p.titleId).short}.")
        val renewal = p.teamId == teamId
        if (p.preContractTeam >= 0) return Reply(false, "${p.handle} has agreed to join ${w.teams[p.preContractTeam].name} on 1 January.")
        if (renewal && p.contractEnd >= w.season && firstSeason(w) + years - 1 <= w.season) return Reply(false, "That contract would end on 31 December ${w.season} as well: offer at least two seasons.")
        // Between the season's end and New Year nobody changes clubs: terms are agreed now, the player joins on 1 January.
        val later = !renewal && !AmateurJobs.runs(w, team) && Season.over(w) && team.roster.count { !w.players[it].retired } >= Catalogue.get(team.titleId).teamSize
        if (later) Deals.full(w, team)?.let { return Reply(false, it) }
        if (!renewal && !later && team.roster.size >= Deals.maxRoster(team.titleId)) return Reply(false, "${team.name} already have ${team.roster.size} players (maximum ${Deals.maxRoster(team.titleId)}).")
        // Amateur clubs have no transfer window: unsigned players join on any day, in the first season too.
        val amateur = AmateurJobs.runs(w, team)
        if (!renewal && amateur) AmateurJobs.blocks(w, p)?.let { return Reply(false, it) }
        if (!renewal && !amateur && !later && frozen(w) && team.roster.count { !w.players[it].retired } >= Catalogue.get(team.titleId).teamSize) return Reply(false, FROZEN_TEXT)
        if (!renewal && !amateur && !later && !inWindow(w,team) && team.roster.size >= Catalogue.get(team.titleId).teamSize + 2) return Reply(false, "Outside a transfer window you can only sign free agents when your roster is short.")
        if (!renewal && org.balance < salary * 0.25) return Reply(false, "Not enough money for the signing.")
        if (terms.signing > org.balance) return Reply(false, "Not enough money for ${dev.uem.em.core.aOrAn(formatMoney(terms.signing))} signing bonus.")
        if (later) Deals.limits(w, team, p, salary, w.season + 1)?.let { return Reply(false, it) }
        else {
            SalaryCap.blocks(w, team, salary, if (renewal) p.salary else 0.0)?.let { return Reply(false, it) }
            Imports.blocks(w, team, p)?.let { return Reply(false, it) }
        }
        val ask = asking(w, team, p) * (if (renewal) (1.0 + p.unhappy / 300) else 1.0)
        // The bonuses count as money for what the player wants (Clauses.extraPerSeason).
        if (!keen) Ambitions.refusal(w, p, team, salary + Clauses.extraPerSeason(salary, years, terms), renewal)?.let { return Reply(false, it) }
        val rng = Rng.derive(w.seed, "contract", playerId, teamId, w.day, salary.toInt())
        val ratio = Clauses.ratio(w, p, team, salary, years, ask, terms)
        val accept = ratio >= 1.0 || (ratio >= 0.85 && rng.chance((ratio - 0.85) / 0.15 * 0.8))
        if (!accept) return Reply(false, "${p.handle} turns the offer down (asking about ${formatMoney(ask)} per season).")
        if (later) {
            Deals.agree(p, team, salary, years, terms)
            return Reply(true, "${p.handle} agrees terms with ${team.name} until the end of ${w.season + years} and joins on 1 January.")
        }
        sign(w, p, team, salary, years, 0.0, if (renewal) "renewed" else "signed", terms)
        return Reply(true, if (renewal) "${p.handle} extends until the end of ${p.contractEnd}." else "${p.handle} joins ${team.name} until the end of ${p.contractEnd}.")
    }

    /** Bid for a player under contract; the club answers the next day (inbox). */
    fun bid(w: World, playerId: Int, teamId: Int, fee: Double, packageId: Int = 0): Reply {
        val p = w.players[playerId]
        if (p.teamId < 0) return Reply(false, "${p.handle} is a free agent: offer a contract instead.")
        if (p.retired || p.titleId != w.teams[teamId].titleId) return Reply(false, "Player unavailable for this division.")
        if (frozen(w)) return Reply(false, FROZEN_TEXT)
        if (!inWindow(w,w.teams[teamId])) return Reply(false, "Bids are only possible while a transfer window is open.")
        if (w.orgs[w.teams[teamId].orgId].balance < fee) return Reply(false, "Not enough money for that fee.")
        SalaryCap.blocks(w, w.teams[teamId], asking(w, w.teams[teamId], p))?.let { return Reply(false, it) }
        Imports.blocks(w, w.teams[teamId], p)?.let { return Reply(false, it) }
        if (!fee.isFinite() || fee < 0 || p.loanFrom >= 0 || w.teams[p.teamId].orgId == w.teams[teamId].orgId) return Reply(false,"Invalid bid.")
        if (w.offers.any { it.playerId == playerId && it.fromTeam == teamId && BidRace.active(it) })
            return Reply(false, "Improve the existing bid in Market.")
        w.offers.add(Offer(newOfferId(w), w.day, playerId, teamId, p.teamId, "bid", fee, 0.0, 0, expiresDay = w.day + 1, packageId=packageId.coerceIn(0,3)))
        return Reply(true, "Bid of ${formatMoney(fee)} sent to ${w.teams[p.teamId].name}. They will answer tomorrow.")
    }

    /** What a club would let a player go for, whatever their release clause says. */
    private fun wants(w: World, p: Player, seller: Team, buyer: Team?, packageId: Int = 0): Double {
        val key = p.id in seller.lineup && Lineups.strength(w, seller) > 0
        return Economy.marketValue(w, p) * (if (packageId != 0) .95 else 1.0) * (if (key) 1.25 else 0.95) * (if (p.listed) 0.8 else 1.0) * Staffing.feeFactor(w, seller, buyer)
    }

    /** What a player of another club would cost today: the bid their club accepts, or the release clause when that is less. */
    fun price(w: World, p: Player, seller: Team, buyer: Team): Double = wants(w, p, seller, buyer).let { if (p.buyout > 0) minOf(it, p.buyout) else it }

    /**
     * A new transfer offer's id, unique in the career. Ids used to be the offer's place in the list, which is trimmed
     * in long careers: a button could then act on another offer, or on none. Older saves continue after their highest
     * id (offers and inbox messages both).
     */
    fun newOfferId(w: World): Int {
        if (w.nextBidId <= 0) w.nextBidId = maxOf(w.offers.maxOfOrNull { it.id } ?: -1, w.inbox.maxOfOrNull { it.offerId } ?: -1) + 1
        return w.nextBidId++
    }

    /**
     * The offer an inbox message is about: by id, made on or before the message's day (an older save can hold two
     * offers with one id; the latest before the message is the one).
     */
    fun offerOf(w: World, m: Message): Offer? =
        if (m.offerId < 0) null else w.offers.filter { it.id == m.offerId && it.day <= m.day }.maxByOrNull { it.day }

    /**
     * Personal terms after an accepted bid or a paid release clause, with the contract's clauses ([terms]; after a
     * transfer the player expects no signing bonus: the fee goes to the selling club).
     */
    fun completeTransfer(w: World, o: Offer, salary: Double, years: Int, terms: Clauses.Terms = Clauses.Terms.NONE): Reply {
        if (o.status != "accepted" || o !in w.offers) return Reply(false, "This deal is no longer open.")
        val p = w.players[o.playerId]
        val team = w.teams[o.fromTeam]
        // The player moved elsewhere (or left) since the deal was agreed: the fee would go to the wrong club.
        if (p.teamId != o.toTeam) { o.status = "withdrawn"; return Reply(false, "${p.handle} is no longer at ${w.teams.getOrNull(o.toTeam)?.name ?: "that club"}: the deal is off.") }
        if (p.loanFrom>=0 || p.retired || p.titleId != team.titleId || team.roster.size>=Deals.maxRoster(team.titleId)) return Reply(false,"Player unavailable or roster full.")
        if (o.kind != "clause" && !(p.buyout > 0 && o.fee >= p.buyout) &&
            w.offers.any { it.playerId == p.id && it.kind == "race" && BidRace.active(it) })
            return Reply(false, "They are comparing bids. Check Market for the decision date.")
        val ask = asking(w, team, p)
        Ambitions.refusal(w, p, team, salary + Clauses.extraPerSeason(salary, years, terms, 0.0), false)?.let { return Reply(false, it) }
        if (Clauses.ratio(w, p, team, salary, years, ask, terms, usualSigning = 0.0) < 0.92) return Reply(false, "${p.handle} wants about ${formatMoney(ask)} per season.")
        if (w.orgs[team.orgId].balance < o.fee + terms.signing) return Reply(false, "Not enough money for the fee${if (terms.signing > 0) " and the signing bonus" else ""}.")
        SalaryCap.blocks(w, team, salary)?.let { return Reply(false, it) }
        Imports.blocks(w, team, p)?.let { return Reply(false, it) }
        transfer(w, p, team, o.fee, salary, years, terms, viaClause = o.kind == "clause", packageId = o.packageId)
        o.status = "done"
        return Reply(true, "${p.handle} signs for ${team.name} (${formatMoney(o.fee)}${if (o.kind == "clause") ", the release clause" else ""}).")
    }

    /**
     * The user pays a player's release clause: the selling club has no say (the deal stands at the clause's fee) and
     * the player must still agree personal terms. Only in a transfer window, and not for a player who joined their
     * club less than a season ago (the clause applies after a season there).
     */
    fun payClause(w: World, playerId: Int, teamId: Int): Reply {
        val p = w.players[playerId]
        val team = w.teams[teamId]
        val seller = w.teams.getOrNull(p.teamId) ?: return Reply(false, "${p.handle} is a free agent: offer a contract instead.")
        if (p.buyout <= 0) return Reply(false, "${p.handle} has no release clause.")
        if (seller.orgId == team.orgId) return Reply(false, "${p.handle} already plays for your organisation.")
        if (p.titleId != team.titleId) return Reply(false, "${p.handle} plays ${Catalogue.get(p.titleId).short}.")
        if (p.loanFrom >= 0) return Reply(false, "${p.handle} is on loan at ${seller.name}.")
        if (frozen(w)) return Reply(false, FROZEN_TEXT)
        if (!inWindow(w,team)) return Reply(false, "A release clause can only be paid while a transfer window is open.")
        if (Holds.held(w, p)) return Reply(false, "${whose(p.handle)} release clause is not active yet: it applies after a season at ${seller.name}.")
        if (w.offers.any { it.playerId == p.id && it.fromTeam == teamId && it.status == "accepted" }) return Reply(false, "A deal for ${p.handle} is already agreed: agree personal terms.")
        if (w.orgs[team.orgId].balance < p.buyout) return Reply(false, "Not enough money for the ${formatMoney(p.buyout)} release clause.")
        SalaryCap.blocks(w, team, asking(w, team, p))?.let { return Reply(false, it) }
        Imports.blocks(w, team, p)?.let { return Reply(false, it) }
        val oid = newOfferId(w)
        w.offers.add(Offer(oid, w.day, p.id, teamId, seller.id, "clause", p.buyout, 0.0, 0, status = "accepted", expiresDay = w.day))
        w.inbox.add(Message(w.day, seller.name, "Release clause met: ${p.handle}", "${seller.name} confirm that ${formatMoney(p.buyout)} meets ${whose(p.handle)} release clause. Agree personal terms from the player's page.", offerId = oid))
        return Reply(true, "You meet ${whose(p.handle)} release clause (${formatMoney(p.buyout)}). Agree personal terms from their page.")
    }

    fun release(w: World, playerId: Int): Reply {
        val p = w.players[playerId]
        val team = w.teams.getOrNull(p.teamId) ?: return Reply(false, "Not on a team.")
        val cost = releaseCost(w, p)
        Economy.ledger(w, w.orgs[team.orgId], "release", -cost, "Released ${p.handle}")
        leave(w, p, "released")
        return Reply(true, "${p.handle} is released (paid ${formatMoney(cost)}).")
    }

    /** What releasing a player costs: half of the contract's remaining pay (of this season half on average; nothing once it is over). */
    fun releaseCost(w: World, p: Player): Double = p.salary * (max(0, p.contractEnd - w.season) + (if (Season.over(w)) 0.0 else 0.5)) * 0.5

    /** User answers an AI bid for one of his players. */
    fun answerBid(w: World, o: Offer, accept: Boolean): Reply {
        if (o.status != "pending" || o !in w.offers) return Reply(false, "This offer has expired.")
        val p = w.players[o.playerId]
        if (!accept) { o.status = "rejected"; return Reply(true, "Offer for ${p.handle} rejected.") }
        val buyer = w.teams[o.fromTeam]
        if (!BidRace.eligible(w,o,Economy.expectedSalary(p,buyer.titleId,buyer.region))) {
            o.status = "withdrawn"
            return Reply(false, "This transfer is no longer possible.")
        }
        // The buyer's import limit may have changed since the offer (or its roster filled up).
        Imports.blocks(w, buyer, p)?.let { o.status = "withdrawn"; return Reply(false, "${buyer.name} can no longer complete the deal: $it") }
        transfer(w, p, buyer, o.fee, Economy.expectedSalary(p, buyer.titleId, buyer.region), 2, packageId=o.packageId)
        o.status = "done"
        return Reply(true, "${p.handle} sold to ${buyer.name} for ${formatMoney(o.fee)}.")
    }

    // ------------------------------------------------------------------------ mechanics

    internal fun leave(w: World, p: Player, type: String) {
        val team = w.teams.getOrNull(p.teamId) ?: return
        CareerChoices.stop(p)
        team.roster.remove(p.id)
        team.lineup.replaceAll { if (it == p.id) -1 else it }
        p.career.add(CareerEntry(w.season, w.day, team.id, type))
        Clauses.clear(p)
        p.saleRights=null
        // Departures to free agency are part of the transfer history (moves to clubs are recorded by the signing).
        if (type != "transferred") { w.transfers.add(Transfer(w.day, w.season, p.id, team.id, -1, 0.0, type)); Contracts.ended(w, p, team.id, type) }
        p.teamId = -1
        p.salary = 0.0
        p.listed = false
    }

    /** An academy signs a young player off the solo queue ladder: a youth deal (a low wage, one or two seasons). */
    fun signYouth(w: World, p: Player, academy: Team, years: Int) {
        val salary = Economy.expectedSalary(p, region = academy.region) * 0.6
        sign(w, p, academy, salary, years, 0.0, "signed", Clauses.Terms.usual(salary))
        p.joinedDay = w.day
        p.career.indexOfLast { it.teamId==academy.id && it.day==w.day }.takeIf { it >= 0 }?.let { i ->
            val e = p.career[i]
            p.career[i] = CareerEntry(e.season, e.day, e.teamId, e.type, p.pa.roundToInt())
        }
        if (academy.roster.size > Deals.maxRoster(academy.titleId)) releaseWorst(w, academy)
    }

    /** A signing with its clauses: the user's agreed [terms], else an AI club's (Clauses.ai); the user's cover signings get the usual terms. */
    /** For the news of a signing: the skill the newcomer brings that nobody in the club's lineup covers, or nothing. */
    private fun brings(w: World, team: Team, p: Player): String =
        dev.uem.em.sim.LineupFit.of(w, team)?.change(p)?.covers?.let { " ${p.handle} brings ${it.lowercase()}, which nobody in the lineup covered." } ?: ""

    private fun sign(w: World, p: Player, team: Team, salary: Double, years: Int, fee: Double, type: String,
                     terms: Clauses.Terms = if (w.isUserTeam(team.id)) Clauses.Terms.usual(salary) else Clauses.ai(w, p, team, salary, years)) {
        if (p.teamId != team.id) {
            val fromTeam = p.teamId
            Identity.move(w,p,w.teams.getOrNull(fromTeam),team,fee)
            Graduates.pay(w,p,team,w.teams.getOrNull(fromTeam),fee)
            if (p.teamId >= 0) leave(w, p, "transferred")
            p.teamId = team.id
            dev.uem.em.mgmt.Imports.onJoin(w, p, team)
            // (A player registered with your amateur club is on its roster already.)
            if (p.id !in team.roster) team.roster.add(p.id)
            if (team.kind.isNotEmpty()) Amateur.replace(w, p)
            Holds.onJoin(w, p, team)
            p.career.add(CareerEntry(w.season, w.day, team.id, type))
            w.transfers.add(Transfer(w.day, w.season, p.id, fromTeam, team.id, fee, type))
        }
        p.salary = salary
        p.contractEnd = firstSeason(w) + years - 1
        p.unhappy = 0.0
        p.wantsOutDay = 0
        p.listed = false
        Contracts.record(w, p, type, terms)
        if (terms.signing > 0) Economy.ledger(w, w.orgs[team.orgId], "signing", -terms.signing, "Signing bonus: ${p.handle}")
        if (w.isUserTeam(team.id) || p.rep >= 60) w.news.add(News(w.day, "${p.handle} ${if (type == "renewed") "renews with" else "joins"} ${team.name}", "${p.handle} (${Catalogue.get(p.titleId).short}) ${if (type == "renewed") "extends" else "signs"} until the end of ${p.contractEnd}." + (if (type == "renewed") "" else brings(w, team, p)), listOf(team.id)))
    }

    /**
     * A move between clubs for [fee], with the buyer's contract and its clauses ([terms]; an AI buyer's own when null,
     * without a signing bonus). [viaClause]: the fee is the player's release clause (the seller had no say).
     */
    internal fun transfer(w: World, p: Player, buyer: Team, fee: Double, salary: Double, years: Int, terms: Clauses.Terms? = null, viaClause: Boolean = false, packageId: Int = 0) {
        val seller = w.teams.getOrNull(p.teamId)
        val brings = brings(w, buyer, p)
        for (offer in w.offers) if (offer.playerId == p.id && BidRace.active(offer)) offer.status = "withdrawn"
        Identity.move(w,p,seller,buyer,fee)
        Graduates.pay(w,p,buyer,seller,fee)
        if (seller != null) {
            Deals.playerMove(w,seller,buyer,viaClause,p.id in seller.lineup)
            Economy.ledger(w, w.orgs[seller.orgId], "transfer-in", fee, "Sold ${p.handle} to ${buyer.name}")
            p.saleRights?.let { if (it.buyer==seller.id && it.kind==1) TransferTerms.pay(w,it,fee*.15) }
            leave(w, p, "transferred")
            if(packageId in 1..3 && fee>0) p.saleRights=SaleRights(seller.id,buyer.id,fee,w.season,packageId)
        }
        Economy.ledger(w, w.orgs[buyer.orgId], "transfer-out", -fee, "Bought ${p.handle}${seller?.let { " from ${it.name}" } ?: ""}")
        p.teamId = buyer.id
        dev.uem.em.mgmt.Imports.onJoin(w, p, buyer)
        buyer.roster.add(p.id)
        Holds.onJoin(w, p, buyer)
        p.salary = salary
        p.contractEnd = w.season + years - 1
        p.unhappy = 0.0
        p.wantsOutDay = 0
        p.listed = false
        val agreed = terms ?: Clauses.ai(w, p, buyer, salary, years).copy(signing = 0.0)
        Contracts.record(w, p, "transfer", agreed)
        if (agreed.signing > 0) Economy.ledger(w, w.orgs[buyer.orgId], "signing", -agreed.signing, "Signing bonus: ${p.handle}")
        p.career.add(CareerEntry(w.season, w.day, buyer.id, "transferred"))
        w.transfers.add(Transfer(w.day, w.season, p.id, seller?.id ?: -1, buyer.id, fee, "transfer"))
        if (seller != null && w.isUserTeam(seller.id)) seller.manualLineup = false
        if(seller!=null && !w.isUserTeam(seller.id) && seller.parentId<0 && seller.kind.isEmpty() &&
            seller.roster.none { w.players[it].mainRole==p.mainRole }) {
            val reserve=Academies.of(w,seller)?.roster?.any { w.players[it].mainRole==p.mainRole }==true
            w.news.add(News(w.day,"Opening at ${seller.name}",if(reserve) "An academy promotion could fill the vacancy." else "Recruitment is looking for cover.",listOf(seller.id)))
        }
        // Keep the completed transfer as the headline, including release clauses.
        if (viaClause) w.news.add(News(w.day, "${buyer.name} trigger ${whose(p.handle)} release clause", "${buyer.name} pay ${whose(p.handle)} ${formatMoney(fee)} release clause${seller?.let { ": ${it.name} could not refuse" } ?: ""}.$brings", listOfNotNull(buyer.id, seller?.id)))
        else w.news.add(News(w.day, "${p.handle} moves to ${buyer.name}", "${buyer.name} sign ${p.handle}${seller?.let { " from ${it.name}" } ?: ""} for ${formatMoney(fee)}.$brings", listOfNotNull(buyer.id, seller?.id)))
    }

    /**
     * An expansion team (a new organisation's division, or a team revived from the history database) starts with no
     * players: it buys up to two players other clubs can spare (substitutes, listed players) and signs free agents
     * for the rest, position by position (it never takes a past roster).
     */
    fun buildExpansion(w: World, team: Team, rng: Rng) {
        val t = Catalogue.get(team.titleId)
        val org = w.orgs[team.orgId]
        var bought = 0
        for (role in rng.shuffle(t.lineup.toMutableList())) {
            if (bought >= 2) break
            val budget = org.balance * 0.4
            val fits = Imports.fitter(w, team)
            val p = w.players.asSequence().filter { p -> fits(p) &&
                p.teamId >= 0 && p.titleId == team.titleId && p.mainRole == role && p.loanFrom < 0 && !p.retired && settled(w, p) &&
                    w.teams[p.teamId].let { s -> s.active && s.kind.isEmpty() && s.nationalOf.isEmpty() && s.orgId != team.orgId && !w.isUserTeam(s.id) && (p.id !in s.lineup || p.listed) && s.roster.size > t.teamSize }
            }.sortedByDescending { it.ca }.take(8).firstOrNull { Economy.marketValue(w, it) <= budget && Ambitions.refusal(w, it, team, asking(w, team, it), false) == null } ?: continue
            val fee = (Economy.marketValue(w, p) * rng.float(1.0, 1.15) / 1000).roundToInt() * 1000.0
            transfer(w, p, team, fee, asking(w, team, p), rng.int(1, 2))
            bought++
        }
        var guard = 0
        while (team.roster.count { !w.players[it].retired } < t.teamSize + 1 && guard++ < 12) {
            val before = team.roster.size
            aiTeamMarket(w, team, rng, true)
            if (team.roster.size == before) break
        }
        team.lineup = Lineups.auto(w, team)
        team.lineupSig = 0
    }

    /**
     * The first players of an organisation that starts in a new league place ([Expansion]): for every position the best free agent whose wage fits, so
     * that the squad costs about [wages] a year. The substitute comes with the other clubs' ([dev.uem.em.game.Advance.fillRosters]).
     */
    fun firstSquad(w: World, team: Team, wages: Double, rng: Rng) {
        val t = Catalogue.get(team.titleId)
        val free = w.players.filter { Deals.free(it) && it.titleId == t.id }.sortedByDescending { it.ca }
        var left = wages
        val roles = rng.shuffle(t.lineup.toMutableList())
        for ((i, role) in roles.withIndex()) {
            val fits = Imports.fitter(w, team)
            val most = left / (roles.size - i) * 1.5
            val able = free.filter { it.teamId < 0 && it.mainRole == role && fits(it) }
            val p = able.firstOrNull { val s = asking(w, team, it); s <= most && Ambitions.refusal(w, it, team, s, false) == null } ?: able.minByOrNull { asking(w, team, it) } ?: continue
            sign(w, p, team, asking(w, team, p), rng.int(1, 2), 0.0, "signed")
            left -= p.salary
        }
        team.lineup = Lineups.auto(w, team)
        team.lineupSig = 0
    }

    // The daily market only needs to know if there is a gap. Avoid creating a
    // roster and three filtered lists for every check. As before, injured players
    // still cover a contracted position but retired players do not.
    private fun covered(w: World, team: Team, role: String): Boolean {
        for (i in team.roster.indices) {
            val p = w.players[team.roster[i]]
            if (!p.retired && p.mainRole == role) return true
        }
        return false
    }

    internal fun hasMissingRole(w: World, team: Team): Boolean =
        Catalogue.get(team.titleId).lineup.any { !covered(w, team, it) }

    /** Positions nobody on the roster plays as their main role, in lineup order. */
    fun missingRoles(w: World, team: Team): List<String> =
        Catalogue.get(team.titleId).lineup.filterNot { covered(w, team, it) }

    /** Best available free agent for a position: main role first, then players who list it second ([fits]: the club's import limit, say). */
    fun bestForRole(w: World, titleId: String, role: String, exclude: Set<Int> = emptySet(), fits: (Player) -> Boolean = { true }): Player? {
        val pool = w.players.asSequence().filter { Deals.free(it) && it.titleId == titleId && it.id !in exclude && fits(it) }
        return pool.filter { it.mainRole == role }.maxByOrNull { it.ca } ?: pool.filter { it.roles.getOrNull(1) == role }.maxByOrNull { it.ca }
    }

    /** The best free agent of a game a club may sign under its import limit (any position). */
    private fun bestFitting(w: World, team: Team): Player? {
        val fits = Imports.fitter(w, team)
        return w.players.asSequence().filter { Deals.free(it) && it.titleId == team.titleId && fits(it) }.maxByOrNull { it.ca }
    }

    fun daily(w: World) = dailyParts(w).runAll()

    /** [daily] in parts (see [Pace]): the offers, the clubs one after another, the academies' scouts; a pause wherever a part has taken its share. */
    fun dailyParts(w: World): Sequence<Unit> = sequence {
        val pace = Pace()
        val rng = Rng.derive(w.seed, "market", w.day)
        for (o in w.offers) {
            if(o.kind=="bid" && o.status=="accepted" && w.day>o.expiresDay+5) o.status="withdrawn"
            if (o.status != "pending" || o.kind == "race") continue
            if (o.kind == "bid" && w.isUserTeam(o.fromTeam) && (w.day >= o.expiresDay || w.offers.any { it.kind == "race" && it.playerId == o.playerId && BidRace.active(it) && it.expiresDay <= w.day })) {
                // AI club answers the user's bid.
                val p = w.players[o.playerId]
                val seller = w.teams.getOrNull(p.teamId)
                if (seller == null || seller.id != o.toTeam) { o.status = "withdrawn"; continue }
                if (Holds.held(w, p)) {
                    o.status = "rejected"
                    w.inbox.add(Message(w.day, seller.name, "Bid rejected: ${p.handle}", "${seller.name} are not looking to sell ${p.handle}."))
                    continue
                }
                // A bid that meets the player's release clause cannot be refused.
                if (p.buyout > 0 && o.fee >= p.buyout) {
                    o.status = "accepted"
                    w.inbox.add(Message(w.day, seller.name, "Bid accepted: ${p.handle}", "${formatMoney(o.fee)} meets ${whose(p.handle)} release clause (${formatMoney(p.buyout)}): ${seller.name} cannot refuse. Agree personal terms from the player's page.", offerId = o.id))
                    continue
                }
                val need = wants(w, p, seller, w.teams.getOrNull(o.fromTeam), o.packageId)
                if (o.fee >= need || (o.fee >= need * 0.9 && rng.chance(0.4))) {
                    o.status = "accepted"
                    w.inbox.add(Message(w.day, seller.name, "Bid accepted: ${p.handle}", "${seller.name} accept ${formatMoney(o.fee)} for ${p.handle}. Agree personal terms from the player's page.", offerId = o.id))
                } else {
                    o.status = "rejected"
                    w.inbox.add(Message(w.day, seller.name, "Bid rejected: ${p.handle}", "${seller.name} turn down ${formatMoney(o.fee)} for ${p.handle}, valued at about ${formatMoney(need)}."))
                }
            } else if (o.expiresDay < w.day && o.status == "pending") o.status = "withdrawn"
        }
        if (w.offers.size > 3000) w.offers.removeAll { it.status != "pending" && it.status != "accepted" && it.day < w.day - 120 }
        val globalWindow = inWindow(w)
        // Ratings change together after monthly development. Check for ready
        // internal promotions that day as well as on the club's weekly turn.
        // The teams of one organisation in one game look at their squads together, once in every window (the first one can close on 5 January, before a league begins).
        if (Dates.dom(w.day) == 4 && Dates.month(w.day).let { it == 1 || it == 6 }) { Abroad.share(w); yield(Unit) }
        val growthDay = Dates.dom(w.day) == 1
        // The season is over: every club's roster stays as it is until New Year (yours can still sign for a full lineup).
        val rest = Season.over(w)
        // Build once per day in team order, matching Academies.of without a
        // separate scan of the whole world for each reviewing club.
        val academies = if (frozen(w) || rest) null else arrayOfNulls<Team>(w.teams.size).also { index ->
            for (a in w.teams) if (a.active && a.parentId in index.indices && index[a.parentId] == null)
                index[a.parentId] = a
        }
        // Everyone by position, once a day: each club that looks for a player went through all of them twice.
        val at = dev.uem.em.gen.Positions(w)
        val winter = globalWindow && Dates.month(w.day) == 1
        // (What the players are judged at today, for the clubs that take their last look of the window.)
        val judged = HashMap<Int, Double>()
        if (!rest) for (i in w.teams.indices) {
            val team = w.teams[i]
            if (pace.due()) { yield(Unit); pace.go() }
            // Development clubs (amateur, university, Game Changers) do not sign contracts: their rosters refill from unsigned players.
            if (!team.active || w.isUserTeam(team.id) || team.nationalOf.isNotEmpty() || team.kind.isNotEmpty()) continue
            // Academies (second teams) have no transfer window and sign only young players, off the solo queue
            // ladders (Academies.scoutDaily, below): never a senior free agent.
            if (Academies.isAcademy(team)) continue
            val t = Catalogue.get(team.titleId)
            // First season: only a team that cannot field a lineup signs (an emergency).
            if (frozen(w) && team.roster.count { !w.players[it].retired && w.players[it].injuryUntil <= w.day } >= t.teamSize) continue
            val window = globalWindow && RegionalCalendar.open(w, team)
            if (window && lastLookDay(w, team)) lastLook(w, team, rng, at, judged)
            val missing = hasMissingRole(w, team)
            val short = team.roster.count { !w.players[it].retired } < t.teamSize + 1
            val academy = academies?.get(team.id)
            // (Each club goes through its academy once a week; every other day in the short winter window.)
            val weekly = (w.day + team.id) % (if (winter && window) 2 else 7) == 0
            if (academy != null && (weekly || growthDay)) {
                // Only the regular window review lists players for other clubs.
                val internalOnly = !window || !weekly
                Academies.review(w, team, academy, if (internalOnly) 3.0 else 2.5, midSeason = internalOnly)
            }
            var browse = if (window) Ambitions.marketChance(w, team) * rush(w, team) * LeagueBalance.chase(w, team) else 0.0
            if (!short && !missing && !rng.chance(browse)) continue
            if (missing && Academies.aiPromote(w, team)) continue
            aiTeamMarket(w, team, rng, short || missing, at)
            // (A club that rebuilds in the winter window looks more than once a day.)
            while (--browse > 0) if (rng.chance(browse)) aiTeamMarket(w, team, rng, hasMissingRole(w, team), at)
        }
        if (pace.due()) { yield(Unit); pace.go() }
        if(globalWindow) BidRace.challenge(w)
        BidRace.resolve(w) { bid ->
            val buyer = w.teams[bid.fromTeam]
            transfer(w, w.players[bid.playerId], buyer, bid.fee, bid.salary, bid.years, packageId=bid.packageId)
            if (buyer.roster.size > Catalogue.get(buyer.titleId).teamSize + 3) releaseWorst(w, buyer)
        }
        // (Academies.scoutDaily, a team at a time.)
        val scouts = Academies.scoutPass(w, rng, perDay = 2)
        if (!rest) for (i in w.teams.indices) { if (pace.due()) { yield(Unit); pace.go() }; scouts(i..i) }
        coverUserRosters(w)
        Clauses.daily(w)
        if (globalWindow && w.userOrg >= 0 && rng.chance(if (winter) 0.35 else 0.06)) aiBidForUserPlayer(w, rng)
    }

    /** The user's coach covers an unplayable roster with emergency signings (daily, and when contracts end at the season's end). */
    fun coverUserRosters(w: World) {
        for (team in w.teams) {
            if (!team.active || !w.isUserTeam(team.id)) continue
            val t = Catalogue.get(team.titleId)
            // Your academy: its staff fill a position left empty from the solo queue ladder (Academies.scoutDaily).
            if (Academies.isAcademy(team)) continue
            if (AmateurJobs.runs(w, team)) {
                if (team.roster.count { !w.players[it].retired } >= t.teamSize) continue
                val new = Circuits.help(w, team)
                if (new.isNotEmpty()) w.inbox.add(Message(w.day, team.name, "New players: ${new.joinToString { it.handle }}", "${team.name} could not field a full lineup, so people around the club found ${if (new.size == 1) "a player" else "players"} for the open position${if (new.size == 1) "" else "s"}."))
                continue
            }
            while (team.roster.count { !w.players[it].retired } < t.teamSize) {
                val need = missingRoles(w, team).firstOrNull()
                if (need != null && Academies.aiPromote(w, team)) {
                    w.inbox.add(Message(w.day, "Coaching staff", "Academy call-up", "${team.name} were missing ${dev.uem.em.core.aOrAn(t.role(need).who)}, so the coaching staff promoted one from the academy."))
                    continue
                }
                // At short notice comes somebody about as good as the players who are there, not the best player without a club anywhere: a club
                // just promoted from an amateur league found itself with one of the stars of the game.
                val fits = Imports.fitter(w, team)
                val most = team.roster.map { w.players[it] }.filter { !it.retired }.ifEmpty { null }?.let { r -> r.sumOf { it.ca } / r.size + REACH } ?: 100.0
                val p = need?.let { r -> bestForRole(w, team.titleId, r) { it.ca <= most && fits(it) } ?: bestForRole(w, team.titleId, r, fits = fits) } ?: bestFitting(w, team) ?: break
                sign(w, p, team, asking(w, team, p), 1, 0.0, "signed")
                w.inbox.add(Message(w.day, "Coaching staff", "Emergency signing: ${p.handle}", "${team.name} could not field a full lineup, so the coaching staff signed ${p.handle} on a one-season deal."))
            }
        }
    }

    /** [at]: everyone by position, when many clubs look one after another. */
    fun aiTeamMarket(w: World, team: Team, rng: Rng, short: Boolean, at: dev.uem.em.gen.Positions? = null) {
        val t = Catalogue.get(team.titleId)
        val org = w.orgs[team.orgId]
        val lineup = team.lineup.ifEmpty { Lineups.auto(w, team) }
        // Players are judged on ability and recent seasons (form, games, the level they played at): see Extras.selectionScore.
        val judged = HashMap<Int, Double>()
        fun judge(p: dev.uem.em.model.Player) = judged.getOrPut(p.id) { Extras.selectionScore(w, p) }
        // ... and, unless the roster is short, on what their skills are worth to the rest of the lineup: a club that lacks a skill
        // looks for somebody who brings it instead of only for the highest rating (the owner, 24 Dec 2026; see LineupFit.worth).
        val fit = if (short) null else dev.uem.em.sim.LineupFit.of(w, team, lineup)
        // Weakest position (a starter out of position counts as a hole there).
        var weakSlot = -1
        var weakCa = 999.0
        var bare = 0.0
        t.lineup.forEachIndexed { i, r ->
            val pl = w.players.getOrNull(lineup.getOrNull(i) ?: -1)
            val there = pl != null && (pl.mainRole == r || pl.roles.getOrNull(1) == r)
            val own = if (there) judge(pl!!) else 0.0
            val ca = if (there) own + (fit?.worth(pl!!, i) ?: 0.0) else 0.0
            if (ca < weakCa) { weakCa = ca; weakSlot = i; bare = own }
        }
        // A position nobody plays as his main role comes first; otherwise the weakest starter's.
        val missing = missingRoles(w, team)
        val role = missing.firstOrNull() ?: if (weakSlot >= 0) t.lineup[weakSlot] else rng.pick(t.lineup)
        if (missing.isNotEmpty()) { weakCa = 0.0; bare = 0.0; weakSlot = t.lineup.indexOf(role) }
        val worth = HashMap<Int, Double>()
        fun value(p: Player) = judge(p) + if (fit == null || weakSlot < 0) 0.0 else worth.getOrPut(p.id) { fit.worth(p, weakSlot) }
        // (Nobody clearly weaker than the starter, whatever they bring; it also keeps the search short.)
        fun better(p: Player, by: Double) = judge(p) > (if (fit == null) weakCa + by else bare - WEAKER) && value(p) > weakCa + by
        val budget = org.balance * Ambitions.budgetShare(w, team)
        // Free agents first.
        val academy = Academies.isAcademy(team)
        // Only players the league's import limit allows (the whole roster counts, substitutes included).
        val fits = Imports.fitter(w, team)
        val people = at?.at(team.titleId, role) ?: w.players
        val fa = people.asSequence().filter { Deals.free(it) && it.titleId == team.titleId && it.mainRole == role && (!academy || dev.uem.em.core.Dates.ageAt(it.birth, w.day) <= 21) && fits(it) }
            .filter { better(it, if (short) -15.0 else UPGRADE) }.sortedByDescending { value(it) }.take(5).toList()
        // A full roster signs only when somebody can make room (see releasable).
        if (!short && fa.isNotEmpty() && team.roster.size >= t.teamSize + 3 && releasable(w, team) == null) return
        if (signFirst(w, team, fa, budget, short, rng)) return
        if (short) {
            // A player of the needed position (main role, else second role); only then anyone.
            val any = bestForRole(w, team.titleId, role, fits = fits) ?: bestFitting(w, team) ?: return
            sign(w, any, team, asking(w, team, any), 1, 0.0, "signed")
            if (team.roster.size > t.teamSize + 3) releaseWorst(w, team)
            return
        }
        if (!inWindow(w,team) || academy) return
        if (team.roster.size >= t.teamSize + 3 && releasable(w, team) == null) return
        // Bid for a better player at a weaker club (never a club of the same organisation).
        val myElo = team.elo
        // A club that keeps winning its league no longer buys other clubs' players (they will not sell to it unless
        // a player is listed; it still signs free agents and promotes from its academy); other clubs, at home and
        // abroad, may tempt its players who want money, a new challenge or more playing time.
        val dom = HashMap<Int, Int>()
        fun dominance(tm: Team) = dom.getOrPut(tm.id) { leagueDominance(w, tm) }
        val dominant = dominance(team) >= 2
        fun tempted(p: Player) = Ambitions.weight(w, p, "money") >= 20 || Ambitions.weight(w, p, "growth") >= 15 || Ambitions.weight(w, p, "playtime") >= 15
        // Second divisions and academies included (their best players move up, whatever the rating of a club that wins there
        // every week); a listed player even from a stronger club; nobody who joined his club only recently.
        val targets = people.asSequence().filter { p -> p.teamId >= 0 && p.loanFrom < 0 && fits(p) && w.teams[p.teamId].orgId != team.orgId && w.teams[p.teamId].kind.isEmpty() && w.teams[p.teamId].nationalOf.isEmpty() &&
                !(w.isUserTeam(team.id) && w.isUserTeam(p.teamId)) && p.titleId == team.titleId && p.mainRole == role && settled(w, p) &&
                !(dominant && !p.listed) &&
                (w.teams[p.teamId].elo < myElo + 40 || LeagueBalance.above(w, team, w.teams[p.teamId]) || p.listed || (tempted(p) && dominance(w.teams[p.teamId]) >= 2)) }
            .filter { better(it, 4.5) }.sortedByDescending { Ambitions.targetScore(w, team, it) + (value(it) - it.ca) + if (Ambitions.rebuilding(w,team)) (23 - Dates.ageAt(it.birth,w.day)).coerceIn(0,6) else 0 }.take(4).toList()
        for (p in targets) {
            val value = Economy.marketValue(w, p)
            if (value > budget) continue
            val seller = w.teams[p.teamId]
            val salary = asking(w, team, p)
            if (SalaryCap.blocks(w, team, salary) != null || value + SalaryCap.taxCost(w, team, salary) > budget) continue
            // He must want the move: the new team suits him, and better than his club unless he asked to leave.
            if (Ambitions.refusal(w, p, team, salary, false) != null) continue
            if (p.wantsOutDay == 0 && !p.listed && Ambitions.fit(w, p, team, salary).total < (Ambitions.mood(w, p)?.total ?: 0.0) - 3) continue
            val fee = (value * rng.float(0.95, 1.2) / 1000).roundToInt() * 1000.0
            // Drawn only when a deal happens (as before clauses: the market's random numbers stay in the same order).
            val years by lazy { if (Ambitions.weight(w, p, "loyalty") >= 25) rng.int(2, 3) else rng.int(1, 2) }
            // A release clause the club can afford and finds fair (at most 1.6 times the value): paid when it costs no
            // more than the fee, when the seller is the user (no bid to answer: the clause decides), or when the
            // selling club would say no. The player has already agreed to the move (above).
            val clause = Clauses.aiWouldPay(w, p, budget - SalaryCap.taxCost(w, team, salary))
            if (clause > 0 && (clause <= fee || w.isUserTeam(seller.id))) {
                payClauseAi(w, p, team, seller, clause, salary, years)
                if (team.roster.size > t.teamSize + 3) releaseWorst(w, team)
                return
            }
            if (w.isUserTeam(seller.id)) {
                val oid = newOfferId(w)
                w.offers.add(Offer(oid, w.day, p.id, team.id, seller.id, "bid", fee, 0.0, 2, expiresDay = w.day + 5))
                w.inbox.add(Message(w.day, team.name, "Offer for ${p.handle}", "${team.name} offer ${formatMoney(fee)} for ${p.handle} (value about ${formatMoney(value)}). Answer within 5 days.", offerId = oid))
                return
            }
            val starter = p.id in seller.lineup
            val keen = (if (p.listed) 0.8 else 1.0) * (if (Ambitions.rebuilding(w, seller)) 0.85 else 1.0) * (if (Ambitions.strategy(w, seller) == "moneyball") 0.9 else 1.0)
            if (fee >= value * (if (starter) 1.15 else 0.9) * keen || rng.chance(if (p.listed) 0.35 else 0.12)) {
                BidRace.submit(w, p, team, fee, salary, years)
                return
            }
            if (clause > 0) {
                payClauseAi(w, p, team, seller, clause, salary, years)
                if (team.roster.size > t.teamSize + 3) releaseWorst(w, team)
                return
            }
        }
    }

    /** Signs the first of [free] whom the club can pay, whose salary fits under the league's cap and who wants to come (somebody a short roster needs always does). */
    private fun signFirst(w: World, team: Team, free: List<Player>, budget: Double, short: Boolean, rng: Rng): Boolean {
        for (p in free) {
            val sal = asking(w, team, p)
            // A hard cap stops the signing; a soft cap's luxury tax is part of its cost.
            if (!short && SalaryCap.blocks(w, team, sal) != null) continue
            if ((sal * 1.2 + SalaryCap.taxCost(w, team, sal)) > budget && !short) continue
            // A free agent waits for a team that suits him (less and less choosy the longer he is unsigned).
            if (!short && !Ambitions.acceptsOffer(w, p, team, sal)) continue
            val winner = if (!short && p.path?.breakout != null) Unsigned.contest(w,p,team,sal) else team to sal
            sign(w, p, winner.first, winner.second, rng.int(1, 3), 0.0, "signed")
            if (winner.first.id != team.id) continue
            if (team.roster.size > Catalogue.get(team.titleId).teamSize + 3) releaseWorst(w, team)
            return true
        }
        return false
    }

    /** The day a club takes its last look: one of the last three of its window, so that not all of them call at once. */
    private fun lastLookDay(w: World, team: Team) = RegionalCalendar.closes(w, team) - w.day == team.id % 3

    /**
     * Before its window closes a club goes through all its positions once more, the weakest first, and signs whoever is still without
     * a club, clearly better than its starter there, affordable and willing to come. On the other days a club looks at its weakest
     * position only, and does that two to four times in a January window of one or two weeks: some of a game's best players stayed
     * without a club until June, though there were clubs they would have improved and that could pay them.
     */
    private fun lastLook(w: World, team: Team, rng: Rng, at: dev.uem.em.gen.Positions, judged: HashMap<Int, Double>) {
        val t = Catalogue.get(team.titleId)
        fun judge(p: Player) = judged.getOrPut(p.id) { Extras.selectionScore(w, p) }
        val lineup = team.lineup.ifEmpty { Lineups.auto(w, team) }
        val fit = dev.uem.em.sim.LineupFit.of(w, team, lineup)
        class Starter(val slot: Int, val own: Double, val worth: Double)
        // (A position without a player of its own is filled the usual way, from the academy or at once.)
        val starters = t.lineup.mapIndexedNotNull { i, r ->
            w.players.getOrNull(lineup.getOrNull(i) ?: -1)?.takeIf { it.mainRole == r || it.roles.getOrNull(1) == r }?.let { p -> Starter(i, judge(p), judge(p) + (fit?.worth(p, i) ?: 0.0)) }
        }.sortedBy { it.worth }
        val budget = w.orgs[team.orgId].balance * Ambitions.budgetShare(w, team)
        var signed = 0
        for (s in starters) {
            val role = t.lineup[s.slot]
            val fits = Imports.fitter(w, team)
            val free = at.at(team.titleId, role).filter { it.teamId < 0 && !it.retired && it.preContractTeam < 0 && judge(it) > s.own - WEAKER && fits(it) }
                .map { it to judge(it) + (fit?.worth(it, s.slot) ?: 0.0) }.filter { it.second > s.worth + UPGRADE }.sortedByDescending { it.second }.take(LAST_CHOICES).map { it.first }
            if (free.isEmpty()) continue
            if (team.roster.size >= t.teamSize + 3 && releasable(w, team) == null) return
            if (signFirst(w, team, free, budget, false, rng) && ++signed == LAST_SIGNINGS) return
        }
    }

    /** An AI club pays [p]'s release clause: the move goes through; a user club losing the player hears about it. */
    private fun payClauseAi(w: World, p: Player, buyer: Team, seller: Team, clause: Double, salary: Double, years: Int) {
        transfer(w, p, buyer, clause, salary, years, viaClause = true)
        if (w.isUserTeam(seller.id)) w.inbox.add(Message(w.day, buyer.name, "Release clause paid: ${p.handle}", "${buyer.name} pay ${whose(p.handle)} ${formatMoney(clause)} release clause, which ${seller.name} cannot refuse: ${p.handle} joins ${buyer.name}."))
    }

    /** League titles a club won in its league's last three completed splits. */
    fun leagueDominance(w: World, team: Team): Int {
        if (team.leagueId < 0) return 0
        var n = 0; var seen = 0
        for (c in w.comps.asReversed()) {
            if (c.leagueId != team.leagueId || !c.done || c.placements.isEmpty()) continue
            if (c.placements.first() == team.id) n++
            if (++seen == 3) break
        }
        return n
    }

    /**
     * The player an AI club would let go to make room: never the only player of a position, a loanee, or someone
     * who joined less than a season ago (no signing and releasing the same player within days).
     */
    private fun releasable(w: World, team: Team): Player? {
        val mains = team.roster.map { w.players[it].mainRole }
        return team.roster.map { w.players[it] }.filter { it.id !in team.lineup && it.loanFrom < 0 && mains.count { r -> r == it.mainRole } > 1 && w.day - it.joinedDay >= Holds.HOLD_DAYS && !Holds.held(w, it) }.minByOrNull { it.ca }
    }

    private fun releaseWorst(w: World, team: Team) {
        val worst = releasable(w, team) ?: return
        leave(w, worst, "released")
    }

    private fun aiBidForUserPlayer(w: World, rng: Rng) {
        val userTeams = w.teams.filter { it.active && w.isUserTeam(it.id) }
        if (userTeams.isEmpty()) return
        val mine = userTeams.flatMap { t -> t.roster.map { w.players[it] } }.filter { it.ca >= 60 && it.loanFrom < 0 && !Holds.held(w, it) }
        if (mine.isEmpty()) return
        val p = rng.weighted(mine) { it.ca - 50 + (if (it.listed) 30.0 else 0.0) + (if (it.wantsOutDay > 0) 25.0 else 0.0) }
        val buyers = w.teams.filter { it.active && inWindow(w,it) && !w.isUserTeam(it.id) && it.titleId == p.titleId && it.kind.isEmpty() && it.nationalOf.isEmpty() && w.orgs[it.orgId].balance > Economy.marketValue(w, p) && Imports.room(w, it, p) }
        if (buyers.isEmpty()) return
        val buyer = rng.pick(buyers)
        val value = Economy.marketValue(w, p)
        val fee = (value * rng.float(0.8, 1.3) / 1000).roundToInt() * 1000.0
        val seller = w.teams[p.teamId]
        val oid = newOfferId(w)
        val until = minOf(w.day + 5, RegionalCalendar.closes(w, buyer))
        w.offers.add(Offer(oid, w.day, p.id, buyer.id, seller.id, "bid", fee, 0.0, 2, expiresDay = until))
        w.inbox.add(Message(w.day, buyer.name, "Offer for ${p.handle}", "${buyer.name} offer ${formatMoney(fee)} for ${p.handle} (value about ${formatMoney(value)}). Answer by ${Dates.short(until)}.", offerId = oid))
    }

    /** New Year: contracts that ended on 31 December are renewed or the players leave; AI clubs refill. */
    fun seasonEnd(w: World, rng: Rng) = seasonEndParts(w, rng).runAll()

    /** [seasonEnd] in parts (see [Pace]), player by player. */
    fun seasonEndParts(w: World, rng: Rng): Sequence<Unit> = sequence {
        val pace = Pace()
        // The best first: a club over a stricter import limit renews its best imports while there is room.
        for (p in w.players.filter { !it.retired && it.teamId >= 0 && it.contractEnd < w.season }.sortedByDescending { it.ca }) {
            if (pace.due()) { yield(Unit); pace.go() }
            val team = w.teams[p.teamId]
            if (w.isUserTeam(team.id)) {
                // The user's expiring players leave unless renewed (inbox warned them in September and December).
                leave(w, p, "contract ended")
                continue
            }
            // The club must want him and he must want to stay (ambitions); loyal players sign longer deals. An import
            // is renewed only within the league's import limit (whole roster).
            val years = if (Imports.room(w, team, p)) Ambitions.renewal(w, p, team, rng) else 0
            if (years > 0) {
                p.contractEnd = w.season + years - 1
                p.career.add(CareerEntry(w.season, w.day, team.id, "renewed"))
                Contracts.record(w, p, "renewed")
            } else leave(w, p, "contract ended")
        }
        // Staff contracts are handled with the rest of the staff year (Staffing.seasonEnd).
    }

    /** September and December: warn the user about expiring contracts. */
    fun contractReminders(w: World) {
        for (team in w.teams) if (team.active && w.isUserTeam(team.id)) for (pid in team.roster) {
            val p = w.players[pid]
            if (p.contractEnd == w.season && p.loanFrom < 0) w.inbox.add(Message(w.day, "Contracts", "${whose(p.handle)} contract ends on 31 December", "Offer ${p.handle} an extension from their page, or they leave as a free agent on 1 January."))
        }
    }
}
