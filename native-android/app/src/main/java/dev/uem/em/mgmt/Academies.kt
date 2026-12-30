package dev.uem.em.mgmt

import dev.uem.em.core.Rng
import dev.uem.em.core.clamp
import dev.uem.em.core.formatMoney
import dev.uem.em.core.whose
import dev.uem.em.data.GameData
import dev.uem.em.gen.GenCtx
import dev.uem.em.gen.PlayerGen
import dev.uem.em.model.CareerEntry
import dev.uem.em.model.Player
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.sim.Lineups
import dev.uem.em.titles.Catalogue
import kotlin.math.roundToInt
import dev.uem.em.model.ofSeason

/**
 * Academy (development) teams: a second squad of an organisation that grows young players for its
 * main team. An academy plays in its region's Challengers league when there is one (never in its
 * parent's league), otherwise it trains and scrims as a development squad. Players move between the
 * academy and the main team at no cost; their contracts stay the same.
 */
object Academies {
    fun of(w: World, team: Team): Team? = if (team.parentId >= 0) null else w.teams.firstOrNull { it.parentId == team.id && it.active }
    fun parent(w: World, team: Team): Team? = team.parentId.takeIf { it >= 0 }?.let { w.teams[it] }
    fun isAcademy(team: Team) = team.parentId >= 0

    fun cost(w: World, parent: Team): Double = (60000 * (0.4 + GameData.economy(w.orgs[parent.orgId].region)) / 1000).roundToInt() * 1000.0

    /** Games whose top leagues run academy leagues (the franchised MOBA ecosystems). */
    val LEAGUE_TITLES = setOf("lol", "mlbb", "hok", "wildrift")
    /** Real names of academy leagues the game creates (rosters generated): "title|region" → name, short. */
    private val ACADEMY_NAMES = mapOf("lol|CN" to ("LoL Development League" to "LDL"), "lol|NA" to ("LCS Academy League" to "LCS Academy"), "lol|BR" to ("CBLOL Academy" to "CBLOL Academy"))

    /** The academy league under a top league, if it has one. */
    fun academyLeague(w: World, upper: dev.uem.em.model.League): dev.uem.em.model.League? = w.leagues.firstOrNull { it.academy && it.upperId == upper.id && it.until == 0 }

    /**
     * Academy leagues: every top league of LoL, MLBB, HoK and Wild Rift has one for its clubs' second teams
     * (LCK CL and MDL are real; the others are the game's, named after real ones where they existed — LDL,
     * LCS Academy, CBLOL Academy). Second teams already in an independent Challengers division stay there.
     * Run at creation and every new season: a second team follows its club (its club relegated, it leaves
     * the academy league; promoted, it joins the new league's).
     */
    fun ensureLeagues(w: World) {
        // Older saves: the real academy leagues were plain lower leagues.
        for (l in w.leagues) if (!l.academy && l.tier == 2 && l.upperId >= 0 && l.teamIds.isNotEmpty() && l.teamIds.all { w.teams[it].parentId >= 0 }) l.academy = true
        for (al in w.leagues) {
            // Academy leagues, and lower leagues an academy joined as the Challengers division of its parent's league:
            // an academy stays only while its parent plays in the league above (a parent relegated into the same
            // division would otherwise share a league with its own second team).
            if (!al.academy && al.tier < 2) continue
            for (tid in al.teamIds.toList()) {
                val a = w.teams[tid]
                // (An independent club stays: in a second league of its own, or as a guest among the second teams, see [Circuits.GUESTS].)
                if (a.parentId < 0) continue
                val parent = w.teams.getOrNull(a.parentId)
                val away = if (al.academy) parent?.leagueId != al.upperId else parent?.leagueId == al.id || (al.upperId >= 0 && parent?.leagueId != al.upperId)
                if (parent == null || !a.active || away) { al.teamIds.remove(tid); if (a.leagueId == al.id) a.leagueId = -1 }
            }
        }
        for (upper in w.leagues.toList()) {
            if (upper.tier != 1 || upper.titleId !in LEAGUE_TITLES) continue
            val acads = upper.teamIds.map { w.teams[it] }.filter { it.active && it.parentId < 0 }.mapNotNull { of(w, it) }.filter { it.leagueId < 0 }
            if (acads.isEmpty()) continue
            val al = academyLeague(w, upper) ?: run {
                // Too few for a league of their own: they join the league's Challengers division when it has one.
                if (acads.size < 3) return@run w.leagues.getOrNull(upper.lowerId)?.takeIf { it.tier == 2 && it.upperId == upper.id }
                val names = ACADEMY_NAMES["${upper.titleId}|${upper.region}"]?.takeIf { !w.fictional } ?: ("${upper.short} Academy League" to "${upper.short} AL")
                dev.uem.em.model.League(w.leagues.size, upper.titleId, upper.region, 2, names.first, names.second, upperId = upper.id, academy = true,
                    // (0: there since the career began.)
                    since = if (w.comps.isEmpty()) 0 else w.season).also { w.leagues.add(it) }
            } ?: continue
            for (a in acads) { a.leagueId = al.id; if (a.id !in al.teamIds) al.teamIds.add(a.id) }
        }
    }

    /** The Challengers league an academy of this team would play in, if the region has one. */
    fun leagueFor(w: World, parent: Team) = w.leagues.getOrNull(parent.leagueId)?.let { academyLeague(w, it) }
        ?: w.leagues.getOrNull(parent.leagueId)?.let { l -> w.leagues.getOrNull(l.lowerId) }
        // A league with several lower leagues (LCP: LJL, PCS, VCS): the one of the club's country.
        ?: w.leagues.getOrNull(parent.leagueId)?.let { l ->
            val cc = Naturalise.clubCountry(w, parent) ?: w.orgs[parent.orgId].country
            dev.uem.em.comp.Season.lowerFor(w.leagues.filter { it.upperId == l.id && it.tier == 2 && !it.academy && it.until == 0 && (it.isHome(cc) || GameData.regionOf(cc) in GameData.expand(it.region)) }, cc, GameData.regionOf(cc))
        }
        ?: w.leagues.firstOrNull { it.titleId == parent.titleId && it.tier == 2 && !it.academy && it.until == 0 && it.region == parent.region }

    /** The league a new academy of [parent] plays in: only a top league's club has a place for a second team there. None: a development squad. */
    fun newLeague(w: World, parent: Team) = if (w.leagues.getOrNull(parent.leagueId)?.tier == 1) leagueFor(w, parent) else null

    /** Why a new academy of [parent] is a development squad (without [newLeague]). */
    fun noLeague(w: World, parent: Team) =
        if (w.leagues.getOrNull(parent.leagueId)?.tier == 1) "Your region has no Challengers league" else "Only a top league's club has a place for a second team in a Challengers league"

    class Result(val ok: Boolean, val text: String, val team: Team? = null)

    private val RX_ACADEMY = Regex("\\s+(Global\\s+)?(Academy|Juniors?|Youth)$", RegexOption.IGNORE_CASE)

    /**
     * What a club's second team is called: "<club> Academy". A club that is itself called an academy (FURIA Academy in
     * VALORANT's Challengers, whose organisation has no first team there) gets a youth team, not an "Academy Academy".
     */
    fun secondName(parent: Team): String = if (RX_ACADEMY.containsMatchIn(parent.name)) parent.name.replace(RX_ACADEMY, "").trim() + " Youth" else "${parent.name} Academy"

    /** Found an academy for [parent] (paid by its organisation). */
    fun found(w: World, parent: Team, charge: Boolean = true, rng: Rng = Rng.derive(w.seed, "academy", parent.id, w.day), joinLeague: Boolean = true, realStaff: Boolean = true, fill: Boolean = false): Result {
        if (isAcademy(parent)) return Result(false, "An academy cannot have its own academy.")
        if (parent.nationalOf.isNotEmpty()) return Result(false, "National teams have no academy.")
        if (of(w, parent) != null) return Result(false, "${parent.name} already has an academy.")
        val org = w.orgs[parent.orgId]
        val cost = cost(w, parent)
        if (charge && org.balance < cost) return Result(false, "Founding an academy costs ${formatMoney(cost)}.")
        val name = secondName(parent)
        if (charge) Economy.ledger(w, org, "academy", -cost, "$name founded")
        val t = Catalogue.get(parent.titleId)
        val league = if (joinLeague) newLeague(w, parent) else null
        // A club that had an academy before gets the same team back (see [close]).
        val old = w.teams.firstOrNull { it.parentId == parent.id && !it.active && it.orgId == org.id && it.titleId == parent.titleId }
            ?.also { it.active = true; it.name = name; it.region = parent.region; it.leagueId = league?.id ?: -1; it.chemistry = 55.0; it.elo = parent.elo - 180 }
        val team = old ?: Team(w.teams.size, org.id, parent.titleId, name, parent.short.substringBefore('.').take(4) + (if (name.endsWith(" Youth")) ".Y" else ".A"), parent.region, leagueId = league?.id ?: -1,
            style = parent.style, aggression = parent.aggression, chemistry = 55.0, elo = parent.elo - 180, metaAdapt = parent.metaAdapt - 4, coach = clamp(parent.coach - 10, 25.0, 85.0),
            real = false, dataNote = if (parent.real) "Academy of a real organisation: generated roster (no verified academy roster source)" else "Fictional academy team (generated roster)", parentId = parent.id)
        team.foundedDay = w.day
        if (old == null) { w.teams.add(team); org.teams.add(team.id) }
        league?.teamIds?.add(team.id)
        // A new academy has no players: its scouts sign young players off the solo queue ladders ([scoutDaily]).
        // `fill` (tests and tools only) gives it a generated roster at once, as academies used to start.
        val roles = if (fill) t.lineup + t.lineup.take(2) else emptyList()
        val ctx = GenCtx(w, rng)
        if (fill) for (p in w.players) ctx.handles.add(p.handle.lowercase())
        val pop = Catalogue.POPULARITY[t.id]!!
        val regs = GameData.expand(parent.region)
        val mean = clamp(Lineups.strength(w, parent) - 13, 38.0, 68.0)
        for (roleId in roles) {
            val p = PlayerGen.generate(ctx, t.id, roleId, GameData.pickNationality(rng, regs, t.isMoba, pop), rng.int(16, 19), clamp(rng.normal(mean, 3.0), 30.0, 80.0), rng.normal(5.0, 3.0))
            join(w, p, team, "academy")
            p.contractEnd = w.season + rng.int(1, 2)
            p.salary = Economy.expectedSalary(p, region = team.region) * 0.6
            Holds.onJoin(w, p, team); Contracts.record(w, p, "academy contract")
            if (w.isUserTeam(team.id)) w.scouting[p.id] = 100
        }
        // The world's second teams start with staff of their own (the real former coaches stay on the market).
        Staffing.fill(w, team, rng, pool = if (realStaff) null else ArrayList(), news = false)
        team.lineup = Lineups.auto(w, team)
        val where = if (league != null) "It joins ${league.name} (Challengers) — fixtures start with the next split." else "${noLeague(w, parent)}, so it trains and scrims as a development squad."
        return Result(true, "${team.name} founded. $where" + if (!fill) " It starts with no players: sign young players from the solo queue ladder (a free agent's page, Sign to the academy); the academy staff fill any position still empty two weeks before its first match." else "", team)
    }

    /**
     * A club gives its academy up (24 Dec 2026: clubs that dropped to the amateur leagues went on paying a second team, 28 of them after two
     * seasons): every contract ends ([type]), the staff leave, players on loan go home and called-up players stay with the club. The team
     * remains in the records, and [found] brings it back.
     */
    fun close(w: World, academy: Team, type: String = "released") {
        val club = parent(w, academy)
        val home = club?.takeIf { it.active && (it.kind.isEmpty() || w.isUserTeam(it.id)) }?.id ?: -1
        for (p in w.players) {
            if (p.callUpFrom == academy.id) { p.callUpFrom = -1; p.callUpFor = -1 }
            // Out on loan: the club's own afterwards, or (a club that gives up its contracts) the club's where they play.
            if (p.loanFrom == academy.id) { p.loanFrom = home; if (home < 0) p.loanPrice = 0.0 }
        }
        for (pid in academy.roster.toList()) w.players[pid].let { p -> if (p.teamId == academy.id && !p.retired) { if (p.loanFrom >= 0) Deals.loanBack(w, p) else Market.leave(w, p, type) } }
        w.loansOut = null
        for (s in Staffing.members(w, academy)) Staffing.release(w, s, "academy closed", severance = false)
        academy.academyPlan?.let { if (it.funds > 0) { Economy.ledger(w, w.orgs[academy.orgId], "academy", it.funds.toDouble(), "${academy.name}: unspent budget"); it.funds = 0 } }
        for (l in w.leagues) l.teamIds.remove(academy.id)
        academy.leagueId = -1; academy.active = false; academy.manualLineup = false
        academy.roster.clear(); academy.lineup = Lineups.auto(w, academy)
    }

    /** AI clubs that stopped playing or dropped to the amateur leagues keep no academy (careers from before 24 Dec 2026 still have some). */
    fun giveUp(w: World) {
        for (a in w.teams) if (a.active && isAcademy(a) && !w.isUserTeam(a.id)) w.teams[a.parentId].let { if (!it.active || it.kind.isNotEmpty()) close(w, a, "released (club relegated)") }
    }

    /** What closing your academy costs: its players' and staff's remaining contracts, as with single releases. */
    fun closeCost(w: World, academy: Team): Double = academy.roster.map { w.players[it] }.filter { it.teamId == academy.id && it.loanFrom < 0 && !it.retired }.sumOf { Market.releaseCost(w, it) } +
        Staffing.members(w, academy).sumOf { Staffing.severance(w, it) }

    /** Why your academy cannot close today, or null: its matches have to be played first. */
    fun closeBlocked(w: World, academy: Team): String? {
        val last = w.fixtures.filter { !it.done && (it.a == academy.id || it.b == academy.id) }.maxOfOrNull { it.day }
        val league = w.leagues.getOrNull(academy.leagueId)
        return when {
            league != null && !dev.uem.em.comp.Season.over(w) -> "${academy.name} play in ${league.name}: you can close the academy once the season is over (from 22 November)."
            last != null -> "${academy.name} still have matches to play until ${dev.uem.em.core.Dates.format(last)}."
            else -> null
        }
    }

    /** You close your academy (the club page's card). */
    fun userClose(w: World, academy: Team): Result {
        closeBlocked(w, academy)?.let { return Result(false, it) }
        val cost = closeCost(w, academy)
        if (cost > 0) Economy.ledger(w, w.orgs[academy.orgId], "release", -cost, "${academy.name} closed")
        close(w, academy)
        return Result(true, "${academy.name} is closed" + (if (cost > 0) " (paid ${formatMoney(cost)})" else "") + ". Its players are free agents.")
    }

    /** Academies sign young players: 21 or younger, or an amateur off the ladder who has never played professionally (up to 23). */
    const val MAX_AGE = 21
    fun canSign(w: World, p: Player): Boolean {
        val age = dev.uem.em.core.Dates.ageAt(p.birth, w.day)
        return p.preContractTeam < 0 && (age <= MAX_AGE || (p.amateur && age <= 23))
    }

    /** What an academy's scouts see in a ladder player: potential first, then ability, then the ladder rating. */
    fun prospectValue(p: Player) = 0.55 * p.pa + 0.45 * p.ca + ((p.soloMmr - 2300) / 60).coerceIn(-4.0, 8.0)

    /**
     * The potential a club's scouts see in a young player: the ladder shows what a player can do now, but potential is a
     * judgement. A club with a weak scouting department (its scouts' and general manager's judgement) misreads it by up
     * to ~9 points either way, a strong one by ~2; the same club always reads the same player the same way.
     */
    fun seenPa(w: World, orgId: Int, p: Player, sd: Double = misread(w, orgId)): Double = p.pa + Rng.of("seen-pa|$orgId|${p.id}").normal(0.0, sd)

    /** How far a club's scouts misread potential (a standard deviation, in rating points). */
    fun misread(w: World, orgId: Int) = ((100 - Staffing.scouting(w, orgId)) / 8.0).coerceIn(1.5, 9.0)

    /** [prospectValue] as a club's scouts see it ([seenPa]). */
    fun seenValue(w: World, orgId: Int, p: Player, sd: Double = misread(w, orgId)) = 0.55 * seenPa(w, orgId, p, sd) + 0.45 * p.ca + ((p.soloMmr - 2300) / 60).coerceIn(-4.0, 8.0)

    /** Fictional leagues draw new prospects from a regional pool. Winning a split does
     * not give a club exclusive access to the most talented local rookies. Scouting
     * quality, selection, development and the existing youth ceiling still matter. */
    private fun level(w: World, academy: Team): Double {
        val senior = parent(w, academy) ?: return 47.0
        val club = Lineups.strength(w, senior)
        // Against the standard the game started at, not against today's: a stronger generation must not raise the next one.
        val over = maxOf(0.0, Standard.gap(w, academy.titleId)) * 0.6
        val league = w.leagues.getOrNull(senior.leagueId)
        if (league == null || league.real || league.tier != 1 || Market.frozen(w))
            return clamp(club - 13 - over, 38.0, 68.0)
        val bar = seniorBar(w, senior)
        // The regional bar measures weakest starters. Keep part of the club pull
        // and narrow the gap between clubs without guaranteeing the weaker one a star.
        val reference = if (bar < 99.0) 0.25 * club + 0.75 * (bar + 4) else club
        return clamp(reference - 13 - over, 38.0, 68.0)
    }

    private val barCache = HashMap<String, Pair<Int, Double>>()

    /**
     * The ability of a tier-1 starter in the region of an academy (or of a main team): across the clubs of its top
     * league, the average of each club's weakest starter (worked out once a day). A young player at or above it is a
     * senior player: academies do not sign him, and one already in an academy moves up (promoted, or sold).
     */
    @Synchronized fun seniorBar(w: World, team: Team): Double {
        val home = parent(w, team) ?: team
        var lg = w.leagues.getOrNull(home.leagueId) ?: return 99.0
        var hops = 0
        while (lg.tier > 1 && hops++ < 4) lg = w.leagues.getOrNull(lg.upperId) ?: break
        val key = "${System.identityHashCode(w)}|${lg.id}"
        barCache[key]?.takeIf { it.first == w.day }?.let { return it.second }
        val weakest = lg.teamIds.mapNotNull { w.teams.getOrNull(it) }.filter { it.active && it.parentId < 0 && it.kind.isEmpty() }
            .mapNotNull { tm -> tm.lineup.mapNotNull { pid -> w.players.getOrNull(pid)?.takeIf { !it.retired }?.ca }.takeIf { it.isNotEmpty() }?.minOrNull() }
        val bar = if (weakest.size >= 4) weakest.average() else 99.0
        if (barCache.size > 200) barCache.clear()
        barCache[key] = w.day to bar
        return bar
    }

    /**
     * Transfer windows, AI clubs: an academy player clearly better than the main team's starter at his position is
     * promoted (the starter he replaces stays as a substitute, or goes down to the academy if he is young enough, or
     * is listed when the roster is full). An academy player of tier-1 level who is not better than the starter is
     * listed, so a club where he would start can buy him (good players do not sit in second teams); so is one the main
     * team's import limit keeps out.
     *
     * Between windows ([midSeason]): only a promotion inside the organisation (not a transfer; the competitions'
     * registration amendments let him play), and only past a starter he is clearly better than ([margin]); academy
     * players who stay are not listed. Players who grew during a season used to wait up to five months for the next
     * window.
     */
    fun aiMoveUp(w: World, team: Team, margin: Double = 2.5, midSeason: Boolean = false): Boolean =
        of(w, team)?.let { review(w, team, it, margin, midSeason) } ?: false

    internal fun review(w: World, team: Team, academy: Team, margin: Double, midSeason: Boolean): Boolean {
        if (!team.active || !academy.active || academy.parentId != team.id || Market.frozen(w)) return false
        if (w.isUserTeam(team.id) || isAcademy(team) || team.kind.isNotEmpty() || team.nationalOf.isNotEmpty()) return false
        val t = Catalogue.get(team.titleId)
        var fits = Imports.fitter(w, team)
        val lineup = team.lineup.ifEmpty { Lineups.auto(w, team) }
        val bar = if (midSeason) 0.0 else seniorBar(w, team)
        var moved = false
        for ((slot, role) in t.lineup.withIndex()) {
            val starter = w.players.getOrNull(lineup.getOrElse(slot) { -1 })?.takeIf { it.teamId == team.id && (it.mainRole == role || it.roles.getOrNull(1) == role) }
            val best = academy.roster.mapNotNull { w.players.getOrNull(it) }
                .filter { it.mainRole == role && it.loanFrom < 0 && it.callUpFrom < 0 && !it.retired && Lineups.available(w, it) && PlayerGen.age(it, w.day) >= t.minAge }
                // A blocked import must not keep a local prospect from moving up.
                .filter { !midSeason || fits(it) }
                .maxByOrNull { it.ca } ?: continue
            // Mid-season, a missing starter (injured, on a break) is covered by a call-up, not a promotion.
            if (midSeason && starter == null) continue
            if (starter == null || best.ca >= starter.ca + margin) {
                // Over the main team's import limit: listed if of tier-1 level, so a club with room can sign him.
                if (!fits(best)) { if (!midSeason && best.ca >= bar && !best.listed) best.listed = true; continue }
                academy.roster.remove(best.id)
                academy.lineup = academy.lineup.map { if (it == best.id) -1 else it }.toMutableList()
                join(w, best, team, "promoted")
                best.listed = false
                w.news.add(dev.uem.em.model.News(w.day, "${team.name} promote ${best.handle}", "${best.handle} moves up from ${academy.name} to ${team.name}" + (starter?.let { " ahead of ${it.handle}" } ?: "") + ".", listOf(team.id)))
                // The starter he replaces: a young one goes down to the academy, else he stays as a substitute (listed when the roster is full).
                if (starter != null && team.roster.size > t.teamSize + 3) {
                    if (canSign(w, starter) && academy.roster.size < Deals.maxRoster(academy.titleId) && Imports.blocks(w, academy, starter) == null) {
                        team.roster.remove(starter.id)
                        team.lineup = team.lineup.map { if (it == starter.id) -1 else it }.toMutableList()
                        join(w, starter, academy, "demoted")
                    } else starter.listed = true
                }
                fits = Imports.fitter(w, team)
                moved = true
            } else if (!midSeason && best.ca >= bar && !best.listed) best.listed = true
        }
        if (moved) { team.lineup = Lineups.auto(w, team); academy.lineup = Lineups.auto(w, academy); team.lineupSig = 0; academy.lineupSig = 0 }
        return moved
    }

    /** Young unsigned players of a position on the academy's ladder (its region's servers), best prospects first (as its scouts see them). */
    fun ladderProspects(w: World, academy: Team, role: String?, pool: List<Player>? = null): List<Player> {
        val regs = GameData.expand(academy.region).toSet()
        val sd = misread(w, academy.orgId)
        return (pool ?: w.players).asSequence().filter { it.teamId < 0 && !it.retired && it.titleId == academy.titleId && (role == null || it.mainRole == role) && canSign(w, it) && GameData.regionOf(it.nat) in regs }
            .map { it to seenValue(w, academy.orgId, it, sd) }.sortedByDescending { it.second }.take(12).map { it.first }.toList()
    }

    /**
     * Scouts find a young player on the ladder of the academy's region (the ladder is far bigger than the names the world
     * tracks). His ability stays under [cap] (the region's senior bar): a strong club's academy in a weaker region drew
     * prospects already good enough to start in its top league, who then sat in the academy.
     */
    private fun discover(w: World, ctx: GenCtx, academy: Team, role: String, rng: Rng, cap: Double = 99.0, minAge: Int = 16): Player {
        val t = Catalogue.get(academy.titleId)
        val regs = GameData.expand(academy.region)
        val p = PlayerGen.generate(ctx, t.id, role, GameData.pickNationality(rng, regs, t.isMoba, Catalogue.POPULARITY[t.id]!!), rng.int(maxOf(16, minAge), maxOf(19, minAge)), clamp(rng.normal(level(w, academy), 3.5), 30.0, 80.0).coerceAtMost(cap), rng.normal(1.5, 3.0))
        p.amateur = true
        p.soloGrind = rng.float(0.3, 1.0)
        p.soloMmr = SoloQueue.target(w, p, 18.0) + rng.normal(0.0, 50.0)
        p.soloPeak = p.soloMmr
        p.career.add(CareerEntry(w.season, w.day, -1, "amateur"))
        return p
    }

    /**
     * An AI academy's seat that nobody on its roster can take for weeks (the regular out for long, nobody playing the
     * position, everyone who does too young to play yet, over the line-up's import limit or not eligible): it signs a
     * young player who plays the position, as its scouts would ([canSign], under the region's senior bar): the best
     * unsigned one of its region's ladder who can play today, else a new name the scouts find there (old enough to
     * play). Registered for the competition at once (an emergency registration, as for a club's call-up). `ok`: the
     * caller's own checks (busy today, the line-up's import limit). Null when the roster is full or nobody suits: a
     * day's stand-in plays then.
     */
    fun signCover(w: World, academy: Team, roleId: String, c: dev.uem.em.model.Competition?, ok: (Player) -> Boolean): Player? {
        val t = Catalogue.get(academy.titleId)
        if (w.isUserTeam(academy.id) || academy.roster.size >= Deals.maxRoster(academy.titleId)) return null
        val bar = seniorBar(w, academy)
        fun fits(p: Player) = p.teamId < 0 && !p.retired && p.ca < bar && dev.uem.em.core.Dates.ageAt(p.birth, w.day) >= t.minAge && Lineups.available(w, p) &&
            (c == null || Circuits.eligible(w, c, p) == null) && Imports.blocks(w, academy, p) == null && ok(p)
        val p = ladderProspects(w, academy, roleId).firstOrNull(::fits) ?: run {
            val rng = Rng.derive(w.seed, "academy-cover", academy.id, w.day)
            val ctx = GenCtx(w, rng).also { g -> for (x in w.players) g.handles.add(x.handle.lowercase()) }
            val made = discover(w, ctx, academy, roleId, rng, cap = bar - 2.0, minAge = t.minAge)
            // Not one to sign after all (another nationality's import, say): the new name is dropped again.
            if (fits(made)) made else { if (w.players.lastOrNull() === made) w.players.removeAt(w.players.lastIndex); null }
        } ?: return null
        Market.signYouth(w, p, academy, 1)
        c?.registrations?.get(academy.id)?.players?.let { if (p.id !in it) it.add(p.id) }
        academy.lineupSig = 0
        w.news.add(dev.uem.em.model.News(w.day, "${academy.name} sign ${p.handle}", "${academy.name} sign ${p.handle} (${dev.uem.em.core.Dates.ageAt(p.birth, w.day)}, ${t.role(roleId).who}) off the solo queue ladder: nobody on the roster could play the position for weeks.", listOf(academy.id)))
        return p
    }

    /** You sign a young free agent (or a ladder amateur) straight to your academy on a youth deal. */
    fun userSign(w: World, p: Player, academy: Team): Result {
        if (p.teamId >= 0) return Result(false, "${p.handle} is under contract.")
        if (!canSign(w, p)) return Result(false, "Academies sign young players: ${p.handle} is ${dev.uem.em.core.Dates.ageAt(p.birth, w.day)} (21 or younger, or a ladder amateur up to 23).")
        if (academy.roster.size >= Deals.maxRoster(academy.titleId)) return Result(false, "${academy.name} already have ${academy.roster.size} players.")
        Imports.blocks(w, academy, p)?.let { return Result(false, it) }
        val salary = Economy.expectedSalary(p, region = academy.region) * 0.6
        if (w.orgs[academy.orgId].balance < salary * 0.25) return Result(false, "Not enough money for the signing.")
        Market.signYouth(w, p, academy, 2)
        w.scouting[p.id] = 100
        academy.lineupSig = 0
        return Result(true, "${p.handle} joins ${academy.name} on a youth deal until the end of ${p.contractEnd} (${formatMoney(p.salary)} per season).")
    }

    /** Your academy's staff leave you its first week to sign players yourself (unless a match is two weeks away or less); then they fill what is still empty. */
    private fun staffFills(w: World, academy: Team): Boolean {
        if (academy.foundedDay < 0 || w.day - academy.foundedDay >= 7) return true
        val next = w.fixtures.firstOrNull { !it.done && it.day >= w.day && (it.a == academy.id || it.b == academy.id) }
        return next != null && next.day - w.day <= 14
    }

    /** Every academy fills its roster now (positions, then one substitute): the season's turn, tests and tools. */
    fun fillAll(w: World, rng: Rng = Rng.derive(w.seed, "academy-fill", w.day)) = scoutDaily(w, rng, perDay = 8, wait = false)

    /**
     * Daily: academies scout the solo queue ladders. A position nobody plays comes first, then one substitute; now and
     * then an academy signs a clearly better prospect for its weakest position. Only young players (see [canSign]):
     * an unsigned one of the region's ladder when one is good enough (as the club's scouts judge potential), else a new
     * name the scouts found there. Your academy: its staff wait a week after it is founded (less when a match is two
     * weeks away), so you can pick from the ladder yourself first.
     */
    fun scoutDaily(w: World, rng: Rng, perDay: Int = 2, wait: Boolean = true) {
        scoutPass(w, rng, perDay, wait)(w.teams.indices)
    }

    /** One ladder snapshot and set of generated handles shared across all chunks. */
    internal fun scoutPass(w: World, rng: Rng, perDay: Int, wait: Boolean = true): (IntRange) -> Unit {
        var ctx: GenCtx? = null
        val pool: Map<String, List<Player>> by lazy { w.players.filter { it.teamId < 0 && !it.retired && canSign(w, it) }.groupBy { it.titleId } }
        return { indices -> for (i in indices) {
            val academy = w.teams[i]
            if (!academy.active || !isAcademy(academy) || academy.kind.isNotEmpty()) continue
            // Up to `perDay` signings a day (a new academy fills in a few days): positions first, then a substitute.
            for (k in 0 until perDay) if (!scoutOne(w, academy, rng, pool, wait) { ctx ?: GenCtx(w, rng).also { g -> for (x in w.players) g.handles.add(x.handle.lowercase()); ctx = g } }) break
        } }
    }

    /** One scouting step for an academy; false when it needs nobody (or waits). */
    private fun scoutOne(w: World, academy: Team, rng: Rng, pool: Map<String, List<Player>>, wait: Boolean, gen: () -> GenCtx): Boolean {
            val t = Catalogue.get(academy.titleId)
            val user = w.isUserTeam(academy.id)
            val players = academy.roster.map { w.players[it] }.filter { !it.retired }
            val missing = t.lineup.firstOrNull { r -> players.none { it.mainRole == r } }
            val need: String? = missing ?: if (players.size < t.teamSize + 1)
                t.lineup.minByOrNull { r -> players.count { it.mainRole == r } } else null
            if (user) {
                if (need == null) return false
                if (wait && !staffFills(w, academy)) {
                    val subject = "Build ${academy.name} from the ladder"
                    if (w.inbox.none { it.subject == subject }) w.inbox.add(dev.uem.em.model.Message(w.day, "Academy staff", subject,
                        "${academy.name} needs players. Sign young players (21 or younger, or ladder amateurs up to 23) from the solo queue ladder: open a free agent's page and choose Sign to ${academy.short}. After a week (or when a match is two weeks away) the academy staff fill any position still empty."))
                    return false
                }
            }
            var role = need
            var weakest: Player? = null
            if (role == null) {
                // A full academy: now and then a clearly better prospect for its weakest position (room permitting).
                if (user || Market.frozen(w) || players.size >= t.teamSize + 3 || !rng.chance(0.004)) return false
                val sd = misread(w, academy.orgId)
                weakest = players.minByOrNull { seenValue(w, academy.orgId, it, sd) } ?: return false
                role = weakest.mainRole
            }
            val lvl = level(w, academy)
            // The scouts judge potential (seenPa): a club with good scouts finds the real prospects, a poor one misses some
            // and signs a few who never come good.
            val sd = misread(w, academy.orgId)
            // A young player already good enough to start in the region's top league is left to the senior clubs.
            val bar = seniorBar(w, academy)
            // An empty position is filled with someone old enough to play it now (a 16-year-old there left the seat to a
            // day's stand-in until their birthday); substitutes and upgrades may be younger.
            val minAge = if (missing != null) t.minAge else 0
            val found = ladderProspects(w, academy, role, pool[academy.titleId]).firstOrNull { p ->
                p.teamId < 0 && p.ca < bar && dev.uem.em.core.Dates.ageAt(p.birth, w.day) >= minAge &&
                    (if (weakest != null) seenValue(w, academy.orgId, p, sd) > seenValue(w, academy.orgId, weakest, sd) + 4 else p.ca >= lvl - 6 || seenPa(w, academy.orgId, p, sd) >= lvl + 12)
            }
            val p = found ?: if (weakest != null) return false else {
                val c = gen()
                // Two points under the bar: the generator lands within about a point of the ability it aims for.
                discover(w, c, academy, role, rng, cap = bar - 2.0, minAge = minAge).also { c.handles.add(it.handle.lowercase()) }
            }
            Market.signYouth(w, p, academy, rng.int(1, 2))
            if (user) {
                w.scouting[p.id] = 100
                w.inbox.add(dev.uem.em.model.Message(w.day, "Academy staff", "Academy signing: ${p.handle}", "${academy.name} had no ${t.role(role).who}, so the academy staff signed ${p.handle} (${dev.uem.em.core.Dates.ageAt(p.birth, w.day)}, ${SoloQueue.rank(p.titleId, p.soloMmr)}) off the solo queue ladder on a youth deal."))
            }
            academy.lineupSig = 0
            return weakest == null
    }

    /**
     * Bring an academy player up to the main team. `permanent`: promoted full-time (like [move]). Otherwise a
     * call-up for the main team's matches while `forPid` is out: they go back to the academy when that player
     * is available again (or when sent back); the contract stays the same either way.
     */
    fun callUp(w: World, p: Player, team: Team, forPid: Int, permanent: Boolean): Result {
        val academy = w.teams.getOrNull(p.teamId)?.takeIf { it.parentId == team.id } ?: return Result(false, "${p.handle} is not in ${whose(team.name)} academy.")
        if (p.loanFrom >= 0) return Result(false, "Loaned players cannot be called up.")
        // A promotion for good puts the player on the main roster under its import limit (a call-up covers an absence).
        if (permanent) Imports.blocks(w, team, p)?.let { return Result(false, it) }
        academy.roster.remove(p.id)
        academy.lineup = academy.lineup.map { if (it == p.id) -1 else it }.toMutableList()
        academy.lineupSig = 0
        if (permanent) {
            join(w, p, team, "promoted")
            p.callUpFrom = -1; p.callUpFor = -1
        } else {
            p.teamId = team.id
            team.roster.add(p.id)
            p.callUpFrom = academy.id; p.callUpFor = forPid
            p.career.add(CareerEntry(w.season, w.day, team.id, "called up"))
        }
        team.lineupSig = 0
        val cover = w.players.getOrNull(forPid)?.handle
        return Result(true, if (permanent) "${p.handle} is promoted from ${academy.name} to ${team.name}."
            else "${p.handle} is called up from ${academy.name}${if (cover != null) " while $cover is out" else ""}.")
    }

    /** A called-up player goes back to the academy they came from. */
    fun sendBack(w: World, p: Player): Result {
        val academy = w.teams.getOrNull(p.callUpFrom)?.takeIf { it.active } ?: run { p.callUpFrom = -1; p.callUpFor = -1; return Result(false, "${p.handle} has no academy to go back to.") }
        val team = w.teams.getOrNull(p.teamId)
        if (team != null) {
            team.roster.remove(p.id)
            team.lineup = team.lineup.map { if (it == p.id) -1 else it }.toMutableList()
            team.lineupSig = 0
            if (team.lineup.any { it < 0 }) { team.manualLineup = false }
        }
        p.teamId = academy.id
        academy.roster.add(p.id)
        academy.lineupSig = 0
        p.callUpFrom = -1; p.callUpFor = -1
        p.career.add(CareerEntry(w.season, w.day, academy.id, "back to the academy"))
        return Result(true, "${p.handle} goes back to ${academy.name}.")
    }

    /** A called-up player stays on the main team full-time (a promotion). */
    fun keep(w: World, p: Player): Result {
        val academy = w.teams.getOrNull(p.callUpFrom) ?: return Result(false, "${p.handle} was not called up.")
        val team = w.teams.getOrNull(p.teamId) ?: return Result(false, "${p.handle} has no team.")
        Imports.blocks(w, team, p)?.let { return Result(false, it) }
        w.transfers.add(dev.uem.em.model.Transfer(w.day, w.season, p.id, academy.id, team.id, 0.0, "promoted"))
        p.career.add(CareerEntry(w.season, w.day, team.id, "promoted"))
        Identity.promote(w,team,p)
        p.callUpFrom = -1; p.callUpFor = -1
        return Result(true, "${p.handle} stays with ${team.name} full-time.")
    }

    /**
     * Each day, before the matches, for called-up players whose regular is available again: an AI club keeps
     * the player in the main team when they are about as good as the regular or played so well that it makes up for
     * the difference, else sends them back; your club decides (an inbox note). Without a decision the player goes
     * back after [DECIDE] days, unless the coach has them in the lineup or would keep them by the same measure. A
     * call-up whose team or academy changed ends (the player stays where they are).
     */
    fun callUpsDaily(w: World) {
        for (p in w.players) {
            if (p.callUpFrom < 0) continue
            val academy = w.teams.getOrNull(p.callUpFrom)
            val team = w.teams.getOrNull(p.teamId)
            if (academy == null || !academy.active || team == null || academy.parentId != team.id || p.retired) { p.callUpFrom = -1; p.callUpFor = -1; continue }
            // Your club was asked and has not decided ([callUpFor] is then minus the day it ends).
            if (p.callUpFor < -1 && w.day >= -p.callUpFor) {
                if (p.id in team.lineup) p.callUpFor = -1
                else if (earned(w, p, team) >= STAR && keep(w, p).ok)
                    w.inbox.add(dev.uem.em.model.Message(w.day, "Head coach", "${p.handle} stays with the main team", "${p.handle} has earned it: ${played(w, p, team)}. The academy has nothing left to teach them. You can still move them down from their page."))
                else {
                    w.inbox.add(dev.uem.em.model.Message(w.day, "Head coach", "${p.handle} is back in the academy", "Nobody is missing at ${whose(p.handle)} position any more, so they play for ${academy.name} again. You can call them up or promote them from their page."))
                    sendBack(w, p)
                }
                continue
            }
            val cover = w.players.getOrNull(p.callUpFor) ?: continue
            when {
                // The covered player left: AI teams keep the call-up for good; yours stays called up until you decide.
                cover.teamId != team.id -> if (!w.isUserTeam(team.id)) { if (!keep(w, p).ok) sendBack(w, p) } else {
                    p.callUpFor = -1
                    w.inbox.add(dev.uem.em.model.Message(w.day, "Head coach", "${p.handle} stays called up", "${cover.handle} has left ${team.name}, so ${p.handle} stays with the main team until you keep them full-time or send them back (their page)."))
                }
                Lineups.available(w, cover) -> if (w.isUserTeam(team.id)) {
                    p.callUpFor = -(w.day + DECIDE)
                    val star = earned(w, p, team) >= STAR
                    w.inbox.add(dev.uem.em.model.Message(w.day, "Head coach", "${cover.handle} is back: keep ${p.handle}?",
                        "${cover.handle} is available again. ${p.handle} played for ${team.name}: ${played(w, p, team)}. Keep them in the main team or send them back to ${academy.name} from their page; without a decision " +
                            (if (star) "they stay, they have earned it." else "they go back on ${dev.uem.em.core.Dates.format(w.day + DECIDE)}.")))
                } else if (keepsCallUp(w, p, cover, team) && keep(w, p).ok) {
                    w.news.add(dev.uem.em.model.News(w.day, "${team.name} keep ${p.handle}", "${p.handle} covered for ${cover.handle} and stays with ${team.name}: ${played(w, p, team)}.", listOf(team.id), p.id))
                } else sendBack(w, p)
            }
        }
    }

    /** Days your club has to decide about a called-up player whose regular is back. */
    private const val DECIDE = 14

    /**
     * An AI club keeps a called-up player who is better than the regular, or who played well and is close to them: the better they played, the further from
     * the regular's ability they may be (the owner, 30 Dec 2026: the MVP of an MSI went back to the academy two weeks after it).
     */
    private fun keepsCallUp(w: World, p: Player, regular: Player, team: Team): Boolean {
        val t = Catalogue.get(team.titleId)
        val role = t.role(regular.mainRole)
        val gap = dev.uem.em.sim.Ratings.effectiveness(regular, t, role) - dev.uem.em.sim.Ratings.effectiveness(p, t, role)
        val line = p.stats.ofSeason(w.season).lastOrNull { it.teamId == team.id }
        val form = if (line != null && line.gp >= 3) line.ratingSum / line.gp else 0.0
        val earned = earned(w, p, team)
        return gap < -1 || (gap < 3 + earned && form >= 1.05 && team.roster.size <= t.teamSize + (if (earned >= STAR) 4 else 3))
    }

    /** What a call-up has shown so far, in points of ability: how they played ([Lineups.merit]) and the awards they won with the team this season. */
    private fun earned(w: World, p: Player, team: Team): Double = maxOf(0.0, Lineups.merit(w, team, p) ?: 0.0) + 6 * mvps(w, p, team).size.coerceAtMost(2)
    /** From here on nobody sends them down again. */
    private const val STAR = 8.0
    /** The events of this season they were the MVP of with the team. */
    private fun mvps(w: World, p: Player, team: Team): List<String> =
        w.comps.filter { it.season == w.season && it.titleId == team.titleId && it.done && it.mvp == p.id && it.pstats[p.id]?.teamId == team.id }.map { "${it.name} MVP" }
    /** "28 games, average rating 1.29, MSI 2031 MVP". */
    private fun played(w: World, p: Player, team: Team): String {
        val line = p.stats.ofSeason(w.season).lastOrNull { it.teamId == team.id }
        if (line == null || line.gp == 0) return "no games yet"
        return dev.uem.em.core.counted(line.gp, "game") + ", average rating %.2f".format(line.ratingSum / line.gp) + mvps(w, p, team).take(2).joinToString("") { ", $it" }
    }

    /** Move a player between a main team and its academy (no fee, same contract). */
    fun move(w: World, p: Player): Result {
        // A called-up player moving down simply goes back.
        if (p.callUpFrom >= 0 && w.teams.getOrNull(p.teamId)?.let { isAcademy(it) } == false) return sendBack(w, p)
        val from = w.teams.getOrNull(p.teamId) ?: return Result(false, "Free agents cannot be moved.")
        val to = (if (isAcademy(from)) parent(w, from) else of(w, from)) ?: return Result(false, "${from.name} has no academy.")
        if (p.loanFrom >= 0) return Result(false, "Loaned players cannot be moved.")
        val t = Catalogue.get(from.titleId)
        if (!isAcademy(from) && from.roster.size <= t.teamSize) return Result(false, "${from.name} would not have enough players.")
        Imports.blocks(w, to, p)?.let { return Result(false, it) }
        from.roster.remove(p.id)
        from.lineup = from.lineup.map { if (it == p.id) -1 else it }.toMutableList()
        join(w, p, to, if (isAcademy(to)) "demoted" else "promoted")
        from.lineup = Lineups.auto(w, from)
        to.lineup = Lineups.auto(w, to)
        from.manualLineup = false; to.manualLineup = false
        return Result(true, "${p.handle} ${if (isAcademy(to)) "moves down to" else "is promoted to"} ${to.name}.")
    }

    private fun join(w: World, p: Player, team: Team, kind: String) {
        if (p.teamId >= 0 && p.teamId != team.id) w.transfers.add(dev.uem.em.model.Transfer(w.day, w.season, p.id, p.teamId, team.id, 0.0, kind))
        p.teamId = team.id
        team.roster.add(p.id)
        p.career.add(CareerEntry(w.season, w.day, team.id, kind))
        if (kind=="promoted") Identity.promote(w,team,p)
    }

    /** Players of an academy ready for the main team in a role (best first). */
    fun prospects(w: World, academy: Team, roleId: String?): List<Player> =
        academy.roster.map { w.players[it] }.filter { Lineups.available(w, it) && (roleId == null || it.roles[0] == roleId) }.sortedByDescending { it.ca }

    /** AI main teams promote a ready academy player into an uncovered position before signing anyone. */
    fun aiPromote(w: World, team: Team): Boolean {
        val academy = of(w, team) ?: return false
        val t = Catalogue.get(team.titleId)
        val have = team.roster.map { w.players[it].roles[0] }.toSet()
        val need = t.lineup.firstOrNull { it !in have } ?: return false
        val fits = Imports.fitter(w, team)
        val pick = prospects(w, academy, need).firstOrNull { fits(it) } ?: return false
        if (pick.ca < Lineups.strength(w, team) - 20) return false
        academy.roster.remove(pick.id)
        academy.lineup = academy.lineup.map { if (it == pick.id) -1 else it }.toMutableList()
        join(w, pick, team, "promoted")
        team.lineup = Lineups.auto(w, team)
        academy.lineup = Lineups.auto(w, academy)
        return true
    }

    /** Season start: some well-off AI organisations found academies where a Challengers league exists. */
    fun aiFound(w: World) {
        val rng = Rng.derive(w.seed, "ai-academies", w.season)
        for (team in w.teams.toList()) {
            if (!team.active || isAcademy(team) || team.nationalOf.isNotEmpty() || w.isUserTeam(team.id) || of(w, team) != null) continue
            val league = w.leagues.getOrNull(team.leagueId) ?: continue
            if (league.tier != 1 || leagueFor(w, team) == null) continue
            val org = w.orgs[team.orgId]
            if (org.balance < cost(w, team) * 8 || !rng.chance(0.12 * Audience.team(w,team))) continue
            val r = found(w, team, true, rng)
            if (r.ok) w.news.add(dev.uem.em.model.News(w.day, "${org.name} found an academy", r.text, listOf(team.id)))
        }
    }

    /**
     * Academies claim from the same prospect pool. Rotate first choice within each
     * fictional top league so permanent team IDs do not decide access to talent.
     * A stable seeded order gives each club a turn if membership stays the same.
     * Preserve the slots of real leagues and keep the simulation RNG untouched.
     */
    private fun intakeOrder(w: World): List<Team> {
        val order = w.teams.filterTo(ArrayList()) { it.active && isAcademy(it) }
        if (Market.frozen(w)) return order
        val slots = HashMap<Int, MutableList<Int>>()
        for ((i, academy) in order.withIndex()) {
            val club = parent(w, academy) ?: continue
            val league = w.leagues.getOrNull(club.leagueId) ?: continue
            if (club.active && !league.real && league.tier == 1 && !league.academy && league.until == 0)
                slots.getOrPut(league.id) { ArrayList() }.add(i)
        }
        for ((leagueId, indices) in slots) {
            if (indices.size < 2) continue
            val draw = indices.mapTo(ArrayList()) { order[it] }
            Rng.derive(w.seed, "academy-intake", leagueId).shuffle(draw)
            for ((i, slot) in indices.withIndex()) order[slot] = draw[(w.season + i) % draw.size]
        }
        return order
    }

    /** Youth intake: academies sign their region's best prospects (the user's academy keeps two). */
    fun intake(w: World, made: List<Player>) {
        val byTitle = made.filter { it.teamId < 0 }.groupBy { it.titleId }
        for (academy in intakeOrder(w)) {
            val t = Catalogue.get(academy.titleId)
            if (academy.roster.size >= t.teamSize + 4) continue
            val regs = GameData.expand(academy.region).toSet()
            val org = w.orgs[academy.orgId]
            val base = if (org.facilities.getOrElse(2) { 3 } >= 6) 2 else 1
            val network = academy.academyPlan?.recruitment ?: 0
            val n = if (network==0) base else minOf(t.teamSize+4-academy.roster.size,base+network)
            val bar = seniorBar(w, academy)
            val pick = byTitle[academy.titleId].orEmpty().filter { it.teamId < 0 && it.ca < bar && GameData.regionOf(it.nat) in regs }.sortedByDescending { it.pa }.take(n)
            for (p in pick) {
                join(w, p, academy, "youth")
                p.contractEnd = w.season + 2
                p.salary = Economy.expectedSalary(p, region = academy.region) * 0.6
                p.joinedDay = w.day; Contracts.record(w, p, "youth contract")
                if (w.isUserTeam(academy.id)) w.scouting[p.id] = 100
            }
        }
    }
}
