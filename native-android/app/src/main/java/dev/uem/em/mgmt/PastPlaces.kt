package dev.uem.em.mgmt

import dev.uem.em.comp.Season
import dev.uem.em.core.Rng
import dev.uem.em.core.counted
import dev.uem.em.core.whose
import dev.uem.em.data.GameData
import dev.uem.em.gen.PastTeams
import dev.uem.em.model.CareerEntry
import dev.uem.em.model.CompTier
import dev.uem.em.model.League
import dev.uem.em.model.Message
import dev.uem.em.model.News
import dev.uem.em.model.Offer
import dev.uem.em.model.QualEntry
import dev.uem.em.model.StaffBid
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue

/**
 * Real teams of the past in the places of made-up clubs (the owner, 23 Dec 2026: "why are past teams still inactive instead
 * of populating the leagues like the amateur ones or those who have fake teams currently?").
 *
 * Where no roster source covers a professional league, its clubs are made up. A real team of the past from the league's own
 * part of the world ([PastTeams]) has the place first: the best known ones in the places of the strongest made-up clubs,
 * top leagues before the leagues below them. A place stays with a made-up club only where the list has no team from there.
 *
 * New worlds start that way (gen.WorldGen, with [fits]). In a career from an older version the made-up clubs sell, once,
 * between two seasons ([ensure]): league place, players, staff and second team go to the past team, which is a club of its
 * own in the records already. The made-up club closes and keeps its page, seasons and titles: what was played stays as it
 * was played. Your own club, the clubs you follow and the clubs of a scene that turned professional are left alone.
 */
object PastPlaces {
    /** Whether a past team from [country] can play in a league: its own country's, or one of the league's regions. */
    fun fits(l: League, country: String): Boolean {
        if (l.country.isNotEmpty()) return l.isHome(country)
        return GameData.lies(country, GameData.expand(l.region) + l.region)
    }

    /** What a player's career and a contract say about the move. */
    const val TYPE = "club taken over"

    /** When a career from an older version is opened between two seasons, what follows from that shows at once. */
    fun open(w: World) {
        dev.uem.em.gen.ClubHomes.correct(w)
        dev.uem.em.gen.Brands.join(w)
        CoachMarket.backfill(w)
        dev.uem.em.comp.Hosts.correct(w)
        if (w.pastPlaces >= 1 && w.amateurNat >= 2) return
        Circuits.ensure(w); Circuits.ensureCountries(w)
        ensure(w)
        if (w.pastPlaces >= 1) Amateur.ensure(w)
    }

    /** No league event of the season has begun (its calendar stands): places can change hands without touching a result. */
    private fun betweenSeasons(w: World): Boolean {
        var planned = false
        for (c in w.comps) if (c.season == w.season && c.tier == CompTier.LEAGUE && c.leagueId >= 0) { if (c.status != 0) return false; planned = true }
        return planned
    }

    /** The clubs you follow by choice. A list followed as a whole ("Follow all", more than thirty clubs of a game) says nothing about one of them. */
    internal fun chosen(w: World): Set<Int> = w.followed.filter { it in w.teams.indices }.groupBy { w.teams[it].titleId }.values.filter { it.size <= 30 }.flatMapTo(HashSet()) { it }

    /** A followed club that gave its place away (old club to new) is followed no more, the new one is. */
    internal fun followInstead(w: World, moved: Map<Int, Int>) {
        if (w.followed.none { it in moved }) return
        val now = w.followed.map { moved[it] ?: it }.distinct()
        w.followed.clear(); w.followed.addAll(now)
    }

    /** A made-up club that can sell: not your organisation's, no club you follow ([keep]), bought into or gave a picture or a crest. */
    internal fun madeUp(w: World, t: Team, keep: Set<Int>) = t.active && !t.real && t.parentId < 0 && t.kind.isEmpty() && t.nationalOf.isEmpty() && t.squadFor < 0 &&
        t.orgId != w.userOrg && w.orgs[t.orgId].ownerOrg < 0 && t.id !in keep && t.orgId !in w.crests && "team:${t.id}" !in w.images && "org:${t.orgId}" !in w.images

    /** Careers from older versions, once ([World.pastPlaces]), between two seasons. */
    fun ensure(w: World) {
        if (w.pastPlaces >= 1) return
        if (w.fictional) { w.pastPlaces = 1; return }
        if (w.histTeams < 2 || !betweenSeasons(w)) return
        // Leagues that scenes founded when they turned professional: their clubs earned the place.
        val own = w.amScenes.mapNotNullTo(HashSet()) { s -> s.leagueId.takeIf { it >= 0 } }
        val leagues = w.leagues.filter { it.until == 0 && !it.academy && it.id !in own }
            .sortedWith(compareBy<League> { it.tier }.thenByDescending { Season.leagueStrength(it) }.thenBy { it.id })
        // A club in an off-season cup plays it first (tomorrow is another day).
        val busy = w.comps.filter { it.status == 1 }.flatMapTo(HashSet()) { it.teamIds }
        val keep = chosen(w)
        if (leagues.any { l -> l.teamIds.any { it in busy && madeUp(w, w.teams[it], keep) } }) return
        w.pastPlaces = 1
        val moved = HashMap<Int, Int>()
        val told = ArrayList<String>()
        for (id in w.titles) {
            val waiting = PastTeams.waiting(w, id).toMutableList()
            if (waiting.isEmpty()) continue
            val lines = ArrayList<String>(); val ids = ArrayList<Int>(); val seen = HashSet<Int>()
            for (l in leagues) {
                if (l.titleId != id) continue
                val pairs = ArrayList<Pair<Team, Team>>()
                for (from in l.teamIds.map { w.teams[it] }.filter { madeUp(w, it, keep) }.sortedWith(compareByDescending<Team> { it.elo }.thenBy { it.id })) {
                    val k = waiting.indexOfFirst { fits(l, it.second.country) }
                    if (k < 0) break
                    val (to, e) = waiting.removeAt(k)
                    handOver(w, l, from, to, e)
                    moved[from.id] = to.id; seen.add(to.id)
                    pairs.add(from to to)
                }
                if (pairs.isEmpty()) continue
                ids.addAll(pairs.take(3).map { it.second.id })
                lines.add("${l.name}: " + pairs.joinToString(", ") { (a, b) -> "${b.name} (for ${a.name})" })
            }
            if (lines.isEmpty()) continue
            val t = Catalogue.get(id)
            w.news.add(News(w.day, "${counted(seen.size, "team")} of the past ${if (seen.size == 1) "is" else "are"} back in professional ${t.short}",
                "Made-up clubs sold their league places before the ${w.season} season. The new owners are real teams of the past; they keep the players, the staff and the second teams.\n" + lines.joinToString("\n"), ids.take(8)))
            told.add("${t.short} ${seen.size}")
        }
        if (moved.isNotEmpty()) follow(w, moved)
        val circuits = Circuits.pastFirst(w)
        if (w.userOrg >= 0 && (moved.isNotEmpty() || circuits > 0)) w.inbox.add(Message(w.day, "Director", "Real teams of the past are back",
            (if (moved.isEmpty()) "" else "${counted(moved.size, "made-up club")} in professional leagues sold ${if (moved.size == 1) "its place" else "their places"} to real teams of the past (${told.joinToString(", ")}). " +
                "The players, staff and second teams stay with the place; the old clubs keep their pages and results. The news lists every one.\n\n") +
                "The other past teams play in their countries' amateur leagues: Events, pick a game, then Amateur."))
    }

    /**
     * Leagues that just joined a running career ([dev.uem.em.gen.WorldGen.joinLeagues]): teams of the past take the places of
     * their generated clubs before a match is played, as in a new career. The generated clubs leave no trace but a record.
     */
    fun fill(w: World, leagues: List<League>) {
        if (w.fictional || w.histTeams < 2) return
        val moved = HashMap<Int, Int>()
        for ((id, ls) in leagues.groupBy { it.titleId }) {
            val waiting = PastTeams.waiting(w, id).toMutableList()
            for (l in ls) for (from in l.teamIds.map { w.teams[it] }.filter { madeUp(w, it, emptySet()) }.sortedWith(compareByDescending<Team> { it.elo }.thenBy { it.id })) {
                val k = waiting.indexOfFirst { fits(l, it.second.country) }
                if (k < 0) break
                val (to, e) = waiting.removeAt(k)
                handOver(w, l, from, to, e)
                to.dataNote = PastTeams.note(e) + ". It has played in ${l.name} since the league began in ${l.since}"
                moved[from.id] = to.id
            }
        }
        if (moved.isNotEmpty()) follow(w, moved)
    }

    /**
     * The team's part of a sale: the league place, the squad, the staff and the second team go from [from] to [to], which plays on as [from]
     * did (also for an organisation that buys its way into a game, see [Expansion]). Whatever still names the old club follows with [follow].
     */
    internal fun giveOver(w: World, l: League, from: Team, to: Team) {
        val seller = w.orgs[from.orgId]; val buyer = w.orgs[to.orgId]
        Amateur.leaveFor(w, to)
        // The club as a team.
        to.active = true; to.kind = ""; to.region = from.region
        to.style = from.style; to.aggression = from.aggression; to.chemistry = from.chemistry; to.elo = from.elo; to.metaAdapt = from.metaAdapt; to.coach = from.coach
        to.focus = from.focus; to.intensity = from.intensity; to.scrims = from.scrims; to.soloFocus = from.soloFocus
        to.scrimStats = from.scrimStats; to.scrimPatch = from.scrimPatch; to.shown = from.shown
        from.scrimStats = dev.uem.em.model.Tallies(); from.shown = dev.uem.em.model.Tallies()
        to.rebuildUntil = from.rebuildUntil; to.rebuildNote = from.rebuildNote
        to.importGrace = from.importGrace; to.importGraceLimit = from.importGraceLimit; to.importGraceCap = from.importGraceCap
        to.captain = from.captain; to.caller = from.caller; to.playbooks = from.playbooks; to.rotation = from.rotation; to.academyPlan = from.academyPlan
        to.affiliate = from.affiliate; to.partnerUntil = from.partnerUntil; from.affiliate = -1; from.partnerUntil = 0
        // The league place.
        val at = l.teamIds.indexOf(from.id)
        if (at >= 0) l.teamIds[at] = to.id else l.teamIds.add(to.id)
        to.leagueId = l.id; from.leagueId = -1
        // The squad (players on loan at the club come along; those on loan elsewhere follow in [follow]).
        to.roster.clear(); to.roster.addAll(from.roster); to.lineup = from.lineup.toMutableList(); to.manualLineup = from.manualLineup; to.lineupSig = 0
        from.roster.clear(); from.lineup = MutableList(from.lineup.size) { -1 }
        for (pid in to.roster) {
            val p = w.players[pid]
            if (p.teamId != from.id) continue
            p.teamId = to.id
            p.career.add(CareerEntry(w.season, w.day, to.id, TYPE))
            if (p.loanFrom < 0) Contracts.record(w, p, TYPE)
        }
        Staffing.takeOver(w, from, to, TYPE)
        // The second team is the new club's.
        for (a in w.teams) if (a.parentId == from.id) {
            a.parentId = to.id; a.orgId = to.orgId
            seller.teams.remove(a.id); if (a.id !in buyer.teams) buyer.teams.add(a.id)
            a.name = Academies.secondName(to); a.short = to.short.substringBefore('.').take(4) + (if (a.name.endsWith(" Youth")) ".Y" else ".A")
            for (sid in a.staffIds) w.staff.getOrNull(sid)?.orgId = to.orgId
        }
        from.active = false
    }

    /**
     * A team of the past, at home where the league is, takes over what an organisation gives up ([Exits]): the place, the players and the staff, who stay
     * together under its name. The league helps with the first months. Null when nobody waits there.
     */
    internal fun inherit(w: World, l: League, from: Team, rng: Rng): Team? {
        val (to, e) = PastTeams.waiting(w, l.titleId).filter { (t, e) -> t.orgId != from.orgId && fits(l, e.country) }.take(6).let { if (it.isEmpty()) return null else rng.pick(it) }
        val buyer = w.orgs[to.orgId]
        giveOver(w, l, from, to)
        buyer.balance = maxOf(buyer.balance, 0.0)
        Economy.ledger(w, buyer, "expansion", maxOf(150_000.0, Economy.payroll(w, to) * .8), "Backing for ${to.name}")
        buyer.closedSeason = 0; buyer.distress = 0
        to.country = e.country
        to.dataNote = "${PastTeams.note(e)}. It took over ${whose(from.name)} place in ${l.name}, with players and staff, before the ${w.season} season"
        return to
    }

    /** One sale to a team of the past: the club ([giveOver]) and the organisation's means. */
    private fun handOver(w: World, l: League, from: Team, to: Team, e: PastTeams.Entry) {
        val seller = w.orgs[from.orgId]; val buyer = w.orgs[to.orgId]
        val small = PastTeams.small(w, buyer)
        giveOver(w, l, from, to)
        // The organisation: what the made-up club was worth goes with it, unless the seller plays on in another game.
        if (PastTeams.small(w, seller)) {
            if (small) {
                buyer.rep = maxOf(buyer.rep, seller.rep); buyer.fans = maxOf(buyer.fans, seller.fans); buyer.prestige = maxOf(buyer.prestige, seller.prestige)
                buyer.facilities = IntArray(maxOf(buyer.facilities.size, seller.facilities.size)) { i -> maxOf(buyer.facilities.getOrElse(i) { 0 }, seller.facilities.getOrElse(i) { 0 }) }
                if (seller.fanSeg.isNotEmpty()) buyer.fanSeg = seller.fanSeg.copyOf()
                buyer.streamPolicy = seller.streamPolicy; buyer.merchLevel = maxOf(buyer.merchLevel, seller.merchLevel); buyer.venue = maxOf(buyer.venue, seller.venue)
                if (buyer.strategy.isEmpty()) buyer.strategy = seller.strategy
            } else buyer.fans += seller.fans * 0.5
            buyer.sponsors.addAll(seller.sponsors.filter { s -> buyer.sponsors.none { it.name == s.name } }); seller.sponsors.clear()
            if (seller.balance > 0) { buyer.balance = maxOf(buyer.balance, 0.0) + seller.balance; seller.balance = 0.0 }
            seller.closedSeason = w.season
        } else {
            // One division of several: sold for its value, with a backing for the first months.
            val fee = Economy.divisionValue(w, to) * 0.65
            Economy.ledger(w, seller, "ownership", fee, "Division sale")
            buyer.balance = maxOf(buyer.balance, 0.0) + fee
        }
        buyer.closedSeason = 0; buyer.distress = 0
        to.country = e.country
        to.dataNote = "${PastTeams.note(e)}. It took over ${whose(from.name)} place in ${l.name}, with players and staff, before the ${w.season} season"
        from.dataNote = "Made-up club. It sold its place in ${l.name} to ${to.name} before the ${w.season} season"
    }

    /** Everything that is still open for the season ahead and names a club that sold: loans, agreements, offers, partners, invitations, planned events. */
    internal fun follow(w: World, moved: Map<Int, Int>) {
        fun to(id: Int) = moved[id] ?: id
        followInstead(w, moved)
        for (p in w.players) {
            if (p.loanFrom in moved) p.loanFrom = to(p.loanFrom)
            if (p.preContractTeam in moved) p.preContractTeam = to(p.preContractTeam)
        }
        w.loansOut = null
        for (t in w.teams) { if (t.affiliate in moved) t.affiliate = to(t.affiliate); if (t.campHost in moved) t.campHost = to(t.campHost) }
        for (o in w.orgs) if (o.slotTarget in moved) o.slotTarget = to(o.slotTarget)
        for ((i, o) in w.offers.withIndex()) if (o.status == "pending" && (o.fromTeam in moved || o.toTeam in moved))
            w.offers[i] = Offer(o.id, o.day, o.playerId, to(o.fromTeam), to(o.toTeam), o.kind, o.fee, o.salary, o.years, o.status, o.expiresDay, o.packageId)
        for ((i, b) in w.staffBids.withIndex()) if (b.status == "pending" && (b.fromTeam in moved || b.toTeam in moved))
            w.staffBids[i] = StaffBid(b.id, b.staffId, to(b.fromTeam), to(b.toTeam), b.fee, b.role, b.day, b.status, b.salary, b.years)
        for ((k, v) in w.rivalries.toList()) {
            val (a, b) = k.split('|').mapNotNull { it.toIntOrNull() }.takeIf { it.size == 2 } ?: continue
            if (a !in moved && b !in moved) continue
            val x = to(a); val y = to(b)
            w.rivalries.putIfAbsent(if (x < y) "$x|$y" else "$y|$x", v)
        }
        for (c in w.customComps) for (i in c.teams.indices) if (c.teams[i] in moved) c.teams[i] = to(c.teams[i])
        for (c in w.comps) {
            if (c.status != 0) continue
            for (i in c.teamIds.indices) if (c.teamIds[i] in moved) c.teamIds[i] = to(c.teamIds[i])
            for (i in c.entries.indices) c.entries[i].let { e -> if (e.teamId in moved) c.entries[i] = QualEntry(to(e.teamId), e.route, e.src, e.place, e.how, e.note, e.status, e.day) }
            if (c.entrants.any { it.startsWith("ids:") }) c.entrants = c.entrants.map { r -> if (r.startsWith("ids:")) "ids:" + r.removePrefix("ids:").split(',').joinToString(",") { x -> x.toIntOrNull()?.let { to(it).toString() } ?: x } else r }
        }
        for ((i, v) in w.invites.withIndex()) if (v.teamId in moved && w.comps.getOrNull(v.compId)?.status == 0)
            w.invites[i] = dev.uem.em.model.Invite(v.compId, to(v.teamId), v.route, v.rank, v.day, v.deadline, v.status)
    }
}
