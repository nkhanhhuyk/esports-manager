package dev.uem.em.mgmt

import dev.uem.em.core.Dates
import dev.uem.em.core.Pace
import dev.uem.em.core.Rng
import dev.uem.em.core.clamp
import dev.uem.em.data.GameData
import dev.uem.em.model.CompTier
import dev.uem.em.model.Message
import dev.uem.em.model.News
import dev.uem.em.model.Org
import dev.uem.em.model.Player
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.sim.Lineups
import dev.uem.em.titles.Catalogue
import kotlin.math.roundToInt
import dev.uem.em.model.linesWhere
import dev.uem.em.model.ofSeason

/** Injuries and breaks, scouting, national teams, difficulty, season preview and review. */
object Extras {
    // ------------------------------------------------------------------ injuries and breaks

    private val INJURIES = listOf("Wrist strain" to 6..18, "Back pain" to 4..12, "Tendinitis" to 10..28, "Illness" to 3..8, "Shoulder strain" to 5..14, "Eye strain" to 3..7)

    /** After a series: players who played can pick up an injury (more likely when tired). */
    fun afterSeries(w: World, fixtureId: Int, playerIds: Collection<Int>) {
        val rng = Rng.derive(w.seed, "injury", fixtureId)
        for (pid in playerIds) {
            val p = w.players[pid]
            if (p.injuryUntil > w.day) continue
            // The physio (and performance coach) prevent injuries and shorten them.
            val med = w.teams.getOrNull(p.teamId)?.let { Staffing.medicine(w, it) } ?: 30.0
            if (!rng.chance(0.0025 * (1 + p.fatigue / 40) * (1.15 - 0.5 * med / 100))) continue
            val (name, range) = rng.pick(INJURIES)
            p.injury = name
            p.injuryUntil = w.day + (rng.int(range.first, range.last) * (1.12 - 0.4 * med / 100)).roundToInt().coerceAtLeast(2)
            if (w.isUserTeam(p.teamId)) w.inbox.add(Message(w.day, "Medical staff", "${p.handle}: ${name.lowercase()}", "${p.handle} is out until ${Dates.format(p.injuryUntil)} (${name.lowercase()})."))
        }
    }

    /** Weekly: exhausted or unhappy players take a break (one to two weeks). */
    fun weeklyBreaks(w: World) {
        val rng = Rng.derive(w.seed, "breaks", w.day)
        for (p in w.players) {
            if (p.retired || p.teamId < 0 || p.injuryUntil > w.day) continue
            val strain = (p.fatigue - 80).coerceAtLeast(0.0) / 20 + (25 - p.morale).coerceAtLeast(0.0) / 25
            if (strain <= 0 || !rng.chance(0.12 * strain * (1.15 - 0.5 * Staffing.psychology(w, w.teams[p.teamId]) / 100))) continue
            p.injury = if (p.fatigue > 80) "Break: burnout" else "Break: personal reasons"
            p.injuryUntil = w.day + rng.int(7, 14)
            p.fatigue *= 0.4
            p.morale = clamp(p.morale + 15, 0.0, 100.0)
            if (w.isUserTeam(p.teamId)) w.inbox.add(Message(w.day, p.handle, "${p.handle} takes a break", "${p.handle} needs time away (${p.injury.removePrefix("Break: ")}) and returns on ${Dates.format(p.injuryUntil)}."))
        }
    }

    /**
     * Daily: a club's coach picks the lineup again when the roster has changed, when a player is injured or fit (or allowed) to
     * play again, and once a week while a place is empty. It used to wait for the club's next match: until then the club's page
     * showed places empty or somebody out of position ahead of the player signed for it, and the club weaker than it is.
     */
    fun lineupParts(w: World): Sequence<Unit> = sequence {
        val pace = Pace()
        for (i in w.teams.indices) if ((lineupToday(w, w.teams[i]) || i and 255 == 255) && pace.due()) { yield(Unit); pace.go() }
    }

    /**
     * One club's part of it, true when the coach looked. The roster itself is compared with the one they last saw, so no signing, loan,
     * trade, call-up or refill of an amateur club can be forgotten. A lineup you choose yourself stays.
     */
    fun lineupToday(w: World, t: Team): Boolean {
        if (!t.active || t.manualLineup || t.nationalOf.isNotEmpty() || t.roster.isEmpty()) return false
        if (t.lineupSig != 0 && t.squadSig == Lineups.squad(w, t) && !(Dates.dow(w.day) == 0 && t.lineup.any { it < 0 })) return false
        Lineups.ensure(w, t)
        return true
    }

    // ------------------------------------------------------------------ scouting

    /** The user's scouting: the best scout's judgement (the general manager's helps). */
    fun scoutQuality(w: World): Double = if (w.userOrg < 0) 25.0 else Staffing.scouting(w, w.userOrg)

    /** How well the user knows a player (0-100): own players fully, others through scouting. */
    fun knowledge(w: World, p: Player): Int = when {
        w.isUserTeam(p.teamId) -> 100
        else -> maxOf(w.scouting[p.id] ?: 0, (15 + scoutQuality(w) * 0.25).roundToInt() + (if (p.rep > 70) 25 else 0))
    }

    /** Potential as the user sees it: exact when well known, else a range. */
    fun potentialText(w: World, p: Player): String {
        val k = knowledge(w, p)
        // Shown on the rating scale (sim.Scale); the range narrows as scouting knowledge grows.
        if (k >= 80) return dev.uem.em.sim.Scale.text(p.pa)
        val spread = ((100 - k) / 8.0).roundToInt().coerceAtLeast(2)
        val mid = dev.uem.em.sim.Scale.show(p.pa) + ((p.id * 37 % 7) - 3) * (100 - k) / 100.0
        // Never below the ability everybody can see.
        val low = maxOf((mid - spread).roundToInt(), dev.uem.em.sim.Scale.show(p.ca).roundToInt()).coerceIn(1, 99)
        val high = (mid + spread).roundToInt().coerceIn(low, 99)
        return if (high == low) "$low" else "$low–$high"
    }

    fun scout(w: World, playerId: Int) { if (playerId !in w.scoutQueue) w.scoutQueue.add(playerId) }

    /** Weekly scouting progress on the queue (up to three players a week). */
    fun weeklyScouting(w: World) {
        if (w.scoutQueue.isEmpty()) return
        val q = scoutQuality(w)
        for (pid in w.scoutQueue.take(3)) {
            val k = minOf(100, maxOf(w.scouting[pid] ?: 0, knowledge(w, w.players[pid])) + 15 + (q / 5).roundToInt())
            w.scouting[pid] = k
            if (k >= 90) {
                w.scoutQueue.remove(pid)
                val p = w.players[pid]
                w.inbox.add(Message(w.day, "Scouting", "Report: ${p.handle}", "${p.handle} (${Catalogue.get(p.titleId).short} ${Catalogue.get(p.titleId).role(p.mainRole).short}, age ${Dates.ageAt(p.birth, w.day)}): current ability ${dev.uem.em.sim.Scale.text(p.ca)}, potential ${dev.uem.em.sim.Scale.text(p.pa)}, value ${dev.uem.em.core.formatMoney(Economy.marketValue(w, p))}."))
            }
        }
    }

    // ------------------------------------------------------------------ national teams

    /** National teams of a title (old saves' Nations Cup rule): the strongest nations' squads. */
    /** The nations with the strongest players of a game (by their best five), strongest first. */
    fun strongestNations(w: World, titleId: String, count: Int): List<String> {
        val t = Catalogue.get(titleId)
        val byNat = w.players.filter { !it.retired && it.titleId == titleId && it.injuryUntil <= w.day }.groupBy { it.nat }
        return byNat.filter { (_, ps) -> ps.size >= t.teamSize }.map { (nat, ps) -> nat to ps.sortedByDescending { it.ca }.take(t.teamSize).sumOf { it.ca } }
            .sortedByDescending { it.second }.take(count).map { it.first }
    }

    /** The strongest nations, squads named for [compId] (unless the selectors already named them). */
    fun nationalTeams(w: World, titleId: String, count: Int, compId: Int = -1): List<Int> {
        val teams = strongestNations(w, titleId, count).map { nationalTeam(w, titleId, it) }
        // Players with several of these nationalities choose one of them (Nations.choose).
        Nations.nameSquads(w, titleId, compId, teams.filter { compId < 0 || it.squadFor != compId })
        return teams.map { it.id }
    }

    /** Places with no permanent population: no national team. */
    val UNINHABITED = setOf("AQ", "BV", "HM", "GS", "TF", "UM", "IO")

    /** Countries and territories of a continent that enter its Nations Cup qualifier. */
    fun nationsOf(continent: String): List<String> =
        GameData.countries.values.filter { it.continent == continent && it.code !in UNINHABITED }.map { it.code }.sorted()

    /** A nation's team in a game (created once; one organisation per nation for all games). */
    fun nationalTeam(w: World, titleId: String, nat: String): Team {
        w.nationalTeams.of(w.teams, titleId, nat)?.let { return it }
        val country = GameData.countries[nat]
        val org = w.orgs.firstOrNull { o -> o.teams.isNotEmpty() && o.teams.all { w.teams[it].nationalOf == nat } }
            ?: Org(w.orgs.size, "${country?.name ?: nat} national team", nat, nat, country?.region ?: "NA", rep = 40.0 + (country?.let { maxOf(it.moba, it.shooter) } ?: 20) * 0.3).also { w.orgs.add(it) }
        val team = Team(w.teams.size, org.id, titleId, country?.name ?: nat, nat, country?.region ?: "NA", nationalOf = nat)
        team.active = false
        team.dataNote = "National team: the selectors name a squad ${Nations.SELECT_DAYS} days before each Nations Cup event (players of the nationality in the best form at each position, amateurs when a position has nobody) and it steps down when the event ends."
        w.teams.add(team)
        org.teams.add(team.id)
        team.elo = 1500.0
        return team
    }

    /**
     * How strongly selectors rate a player for his country: this season's form first (average match
     * rating over his games, more trusted the more he played, a little more for a strong club), then
     * his ability. A player with few games this season is judged on last season's form too.
     */
    fun selectionScore(w: World, p: Player): Double {
        var gp = 0.0; var perf = 0.0; var lvl = 0.0
        for (l in p.stats.linesWhere { s, ti, _ -> ti == p.titleId && (s == w.season || s == w.season - 1) }) {
            if (l.gp == 0) continue
            val wt = when (l.season) { w.season -> 1.0; w.season - 1 -> 0.4; else -> 0.0 }
            if (wt == 0.0) continue
            val team = w.teams.getOrNull(l.teamId)?.takeIf { it.nationalOf.isEmpty() }
            // Form in a second division, an academy league or a community circuit says less (weaker opposition).
            val (gap, trust) = levelOf(w, team)
            gp += l.gp * wt
            perf += (l.ratingSum / l.gp - 1.0) * 50.0 * trust * l.gp * wt
            lvl += gap * l.gp * wt
        }
        val club = levelOf(w, w.teams.getOrNull(p.teamId)?.takeIf { it.nationalOf.isEmpty() }).first
        if (gp <= 0.0) return p.ca - 3.0 + club
        val conf = gp / (gp + 8.0)
        return p.ca + conf * (perf / gp) + 0.5 * (lvl / gp) + 0.5 * club
    }

    /** Level gap (in ability points) and how much form counts, by the club's division. */
    private fun levelOf(w: World, team: dev.uem.em.model.Team?): Pair<Double, Double> {
        if (team == null) return -4.0 to 0.6
        val tier = w.leagues.getOrNull(team.leagueId)?.tier ?: 3
        val base = when { team.kind.isNotEmpty() -> -12.0 to 0.3; team.parentId >= 0 -> -7.0 to 0.5; tier == 1 -> 0.0 to 1.0; tier == 2 -> -6.0 to 0.5; else -> -9.0 to 0.4 }
        return (base.first + (team.elo - 1500.0) / 45.0 * 0.6) to base.second
    }

    /** Call up a nation's squad now (see Nations.select). */
    fun callUp(w: World, team: Team, pool0: List<Player>? = null, pools: Map<String, List<Player>>? = null, compId: Int = -1): Team = Nations.select(w, team, compId, pool0, pools).team

    /** Who came in and who dropped out at the last call-up (for the squad news). */
    @Volatile var lastChanges: Pair<List<Int>, List<Int>> = emptyList<Int>() to emptyList()

    /** Every nation of a continent with its squad called up, strongest first (the qualifier's seeding). */
    fun continentTeams(w: World, titleId: String, continent: String, compId: Int = -1): List<Int> {
        val all = w.players.filter { it.titleId == titleId && !it.retired }
        val byNat = all.groupBy { it.nat }
        val dual = Nations.byOtherNats(all)
        // Each nation's team looked up once (a search through all teams), not in every comparison of the sort.
        return nationsOf(continent).map { it to nationalTeam(w, titleId, it) }.sortedByDescending { it.second.elo }
            .map { (nat, tm) -> if (compId >= 0 && tm.squadFor == compId) tm else callUp(w, tm, byNat[nat].orEmpty() + dual[nat].orEmpty(), byNat, compId) }.sortedByDescending { it.elo }.map { it.id }
    }

    /** Seasons at clubs of a country (counted over a career: see [Naturalise]) that earn its nationality. */
    const val NATURALISE_YEARS = Naturalise.SEASONS

    /**
     * Season end: every season a player ends at a club counts toward the nationality of the club's country, over the
     * whole career (leaving pauses the count and coming back continues it). The fifth season makes the player a national
     * there: no longer an import in its leagues and free to play for its national team (see [Naturalise]). Now and then
     * a player is granted a nationality through family heritage: up to five nationalities in all, each one a nation the
     * player may represent (no cap-tying). Years abroad alone no longer make a player a local.
     */
    fun residency(w: World) {
        for (p in w.players) {
            if (!p.retired && p.nats().size < dev.uem.em.model.MAX_NATS) {
                val rng = Rng.derive(w.seed, "nationality", w.season, p.id)
                // Family heritage (a parent's or grandparent's country, on the same continent): rare (one player in a
                // thousand a season; it was four, and with thousands of players it looked like random nationalities).
                if (rng.chance(0.001)) {
                    val cont = GameData.continentOf(p.nat)
                    val opts = GameData.countries.values.filter { it.continent == cont && it.code !in p.nats() && it.code !in UNINHABITED }
                    if (opts.isNotEmpty()) {
                        val c = rng.weighted(opts) { it.weight.toDouble() + 1 }.code
                        if (p.addNat(c)) {
                            Naturalise.note(p, c, 'h', w.season)
                            if (p.rep >= 50 || (p.teamId >= 0 && (w.isUserTeam(p.teamId) || p.teamId in w.followed)))
                                w.news.add(News(w.day, "${p.handle} receives ${GameData.countries[c]?.name ?: c} citizenship", "Through family heritage ${p.handle} now also holds ${GameData.countries[c]?.name ?: c} nationality (${p.nats().size} in all) and may be called up by that nation as well.", listOfNotNull(p.teamId.takeIf { it >= 0 })))
                        }
                    }
                }
            }
            // Free agents count no season and lose none.
            if (p.retired || p.teamId < 0) continue
            val team = w.teams[p.teamId]
            if (team.nationalOf.isNotEmpty()) continue
            // The club's own country, not its organisation's (one organisation can field teams in several regions).
            val c = Naturalise.clubCountry(w, team) ?: continue
            if (Naturalise.season(w, p, c)) {
                val country = GameData.countries[c]?.name ?: c
                val n = Naturalise.seasonsIn(p, c)
                if (w.isUserTeam(team.id) || team.id in w.followed || p.rep >= 50) w.news.add(News(w.day, "${p.handle} naturalised in $country",
                    "After $n seasons at clubs in $country, ${p.handle} becomes a national of $country too (${p.nats().joinToString(" / ") { GameData.countries[it]?.name ?: it }}): no longer an import in its leagues, and eligible for its national team.", listOf(team.id)))
                if (w.isUserTeam(team.id)) w.inbox.add(Message(w.day, "Player affairs", "${p.handle} naturalised in $country", "${p.handle} now holds $country nationality after $n seasons there and no longer counts as an import in leagues of that region."))
            }
        }
    }


    /**
     * After an international event: the standout players gain reputation and experience, and the
     * unsigned ones (amateurs called up by their country, free agents) get noticed by scouts.
     */
    fun showcase(w: World, c: dev.uem.em.model.Competition) {
        if (c.tier != CompTier.INTERNATIONAL && c.tier != CompTier.WORLDS) return
        val rows = c.pstats.entries.filter { it.value.gp >= 3 }.map { (pid, s) -> Triple(w.players[pid], s.r / s.gp, s.gp) }
        if (rows.isEmpty()) return
        val mean = rows.map { it.second }.average()
        val stand = rows.filter { it.second >= mean + 0.18 }.sortedByDescending { it.second }.take(12)
        val noticed = ArrayList<String>()
        for ((p, avg, gp) in stand) {
            p.rep = clamp(p.rep + (avg - mean) * 25 * (if (c.tier == CompTier.WORLDS) 1.4 else 1.0), 0.0, 100.0)
            p.morale = clamp(p.morale + 4, 0.0, 100.0)
            if (p.teamId < 0 || w.teams.getOrNull(p.teamId)?.let { it.leagueId < 0 || w.leagues.getOrNull(it.leagueId)?.tier != 1 } == true) {
                // Unsigned or outside a top league: scouts take note; a young talent shows he can handle the stage.
                if (p.soloMmr <= 0.0) { p.amateur = p.teamId < 0 && p.career.none { it.teamId >= 0 } }
                if (Dates.ageAt(p.birth, w.day) <= 22) p.pa = clamp(p.pa + 1.5, p.ca, 99.0)
                noticed.add("${p.handle} (${GameData.countries[p.nat]?.name ?: p.nat}, ${if (p.teamId < 0) "unsigned" else w.teams[p.teamId].name}, rating %.2f in ${dev.uem.em.core.counted(gp, "game")})".format(avg))
            }
        }
        if (noticed.isEmpty()) return
        val mine = w.orgs.getOrNull(w.userOrg)?.teams?.map { w.teams[it].titleId }?.toSet().orEmpty()
        if (c.titleId in mine || w.spectator) w.inbox.add(Message(w.day, "Scouting", "Standouts at ${c.name}", "Players who caught the eye and could be signed: ${noticed.take(6).joinToString("; ")}."))
    }

    fun isNational(t: Team) = t.nationalOf.isNotEmpty()

    /** National teams step down when their event ends (empty until the selectors name the next squad). */
    fun onCompetitionFinished(w: World, c: dev.uem.em.model.Competition) {
        showcase(w, c)
        if (c.teamIds.none { w.teams[it].nationalOf.isNotEmpty() }) return
        val record = Nations.eventRecord(w, c.id)
        for (tid in c.teamIds) if (w.teams[tid].nationalOf.isNotEmpty()) Nations.stepDown(w, w.teams[tid], c.id, record)
    }

    // ------------------------------------------------------------------ difficulty

    fun incomeFactor(w: World) = when (w.difficulty) { "easy" -> 1.25; "hard" -> 0.85; else -> 1.0 }
    fun boardPenaltyFactor(w: World) = when (w.difficulty) { "easy" -> 0.7; "hard" -> 1.3; else -> 1.0 }

    // ------------------------------------------------------------------ preview and review

    fun seasonPreview(w: World) {
        for (id in w.titles) {
            val t = Catalogue.get(id)
            val favs = w.leagues.filter { it.titleId == id && it.tier == 1 }.mapNotNull { l -> l.teamIds.maxByOrNull { w.teams[it].elo }?.let { "${w.teams[it].name} (${l.short})" } }
            if (favs.isNotEmpty()) w.news.add(News(w.day, "${t.short} ${w.season} preview", "Favourites: ${favs.joinToString(", ")}."))
        }
    }

    fun seasonReview(w: World) {
        val org = w.orgs.getOrNull(w.userOrg) ?: return
        val lines = ArrayList<String>()
        for (tid in org.teams) {
            val team = w.teams[tid]
            if (!team.active || isNational(team)) continue
            val t = Catalogue.get(team.titleId)
            val titles = team.trophies.filter { it.season == w.season }.map { it.name }
            val comps = w.comps.filter { it.season == w.season && tid in it.placements }.sortedBy { it.startDay }.joinToString { "${it.short} ${dev.uem.em.core.ordinal(it.placements.indexOf(tid) + 1)}" }
            val best = team.roster.map { w.players[it] }.maxByOrNull { p -> p.stats.ofSeason(w.season).let { s -> if (s.sumOf { it.gp } == 0) 0.0 else s.sumOf { it.ratingSum } / s.sumOf { it.gp } } }
            lines.add("${t.short} ${team.name}: ${comps.ifEmpty { "no events" }}${if (titles.isNotEmpty()) " · trophies: ${titles.joinToString()}" else ""}${best?.let { " · best player ${it.handle}" } ?: ""}")
        }
        if (lines.isNotEmpty()) w.inbox.add(Message(w.day, "Board", "Season review ${w.season}", lines.joinToString("\n") + "\nBoard confidence: ${w.board?.confidence?.roundToInt() ?: "—"}/100."))
    }
}
