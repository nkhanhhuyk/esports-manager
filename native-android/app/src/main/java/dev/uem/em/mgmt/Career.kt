package dev.uem.em.mgmt

import dev.uem.em.core.Dates
import dev.uem.em.core.Pace
import dev.uem.em.core.Rng
import dev.uem.em.core.clamp
import dev.uem.em.core.formatMoney
import dev.uem.em.core.ordinal
import dev.uem.em.core.runAll
import dev.uem.em.data.GameData
import dev.uem.em.gen.GenCtx
import dev.uem.em.gen.PlayerGen
import dev.uem.em.model.Award
import dev.uem.em.model.Board
import dev.uem.em.model.BoardObjective
import dev.uem.em.model.CompTier
import dev.uem.em.model.Competition
import dev.uem.em.model.Message
import dev.uem.em.model.News
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue
import kotlin.math.roundToInt
import dev.uem.em.model.ofSeason

/** The user's career (board, sacking, job offers), season awards and the youth intake. */
object Career {
    fun setupBoard(w: World) {
        ManagerHistory.note(w)
        if (w.userOrg < 0) return
        // Owners and commissioners answer to nobody.
        if (!Roles.hasBoard(w)) { w.board = null; return }
        val org = w.orgs[w.userOrg]
        val objectives = ArrayList<BoardObjective>()
        // (A job taken between the season's end and New Year: the objectives come with the new season.)
        val rest = dev.uem.em.comp.Season.over(w)
        if (!rest) for (tid in org.teams) {
            val team = w.teams[tid]
            if (AmateurJobs.runs(w, team)) AmateurJobs.objective(w, team)?.let { objectives.add(it) }
            if (!team.active || team.leagueId < 0) continue
            val league = w.leagues[team.leagueId]
            val rank = league.teamIds.sortedByDescending { w.teams[it].elo }.indexOf(team.id) + 1
            val target = (rank + 1).coerceAtMost(league.teamIds.size)
            val t = Catalogue.get(team.titleId)
            objectives.add(BoardObjective("${t.short}: finish top $target in ${league.short} (final split)", "league", tid, target))
            if (league.tier == 1 && rank <= 2) objectives.add(BoardObjective("${t.short}: qualify for the world championship", "worlds", tid, 1))
        }
        // (An amateur club counts its money in thousands.)
        val step = if (org.balance < 200_000) 1000 else 10000
        val floor = (org.balance * 0.5 / step).roundToInt() * step
        objectives.add(BoardObjective("${if (org.balance < 0) "Halve the debt: a balance" else "Keep the balance"} above ${formatMoney(floor.toDouble())}", "balance", -1, floor))
        val prev = w.board
        // (The verdict on the season just finished stays readable: its last notes go along.)
        w.board = Board(w.season, prev?.confidence?.let { clamp(it * 0.5 + 30, 30.0, 80.0) } ?: 60.0, objectives, ArrayList(prev?.notes.orEmpty().takeLast(10)),
            contractEnd = prev?.contractEnd?.takeIf { it >= w.season } ?: (Market.firstSeason(w) + 1))
        w.inbox.add(if (rest) Message(w.day, "Board", "Welcome to ${org.name}", "The ${w.season} season is over. The board sets your objectives for ${w.season + 1} on 1 January, when the transfer window opens. Until then: ${objectives.joinToString { it.text.replaceFirstChar { c -> c.lowercase() } }}.")
            else Message(w.day, "Board", "Objectives for ${w.season}", objectives.joinToString("\n") { "• ${it.text}" }))
    }

    private fun conf(w: World, delta: Double, note: String) {
        val b = w.board ?: return
        b.confidence = clamp(b.confidence + (if (delta < 0) delta * Extras.boardPenaltyFactor(w) else delta), 0.0, 100.0)
        b.notes.add("${Dates.short(w.day)}: $note (${if (delta >= 0) "+" else ""}${delta.roundToInt()})")
        if (b.notes.size > 30) b.notes.removeAt(0)
    }

    fun onCompetitionFinished(w: World, c: Competition) {
        if (w.userOrg < 0) return
        for (tid in c.placements) {
            if (!w.isUserTeam(tid)) continue
            val place = c.placements.indexOf(tid) + 1
            val n = c.placements.size
            val delta = when (c.tier) {
                CompTier.WORLDS -> if (place == 1) 20.0 else if (place <= 4) 8.0 else 2.0
                CompTier.INTERNATIONAL -> if (place == 1) 10.0 else if (place <= 3) 4.0 else 0.0
                else -> {
                    val team = w.teams[tid]
                    val league = w.leagues.getOrNull(team.leagueId)
                    // In its league, what the board expected when the season began (its objective): by the end a club that lost all
                    // season is rated last, and finishing last looked like what was expected (until 24 Dec 2026).
                    val goal = w.board?.takeIf { it.season == c.season }?.objectives?.firstOrNull { it.teamId == tid && it.kind == (if (league != null) "league" else "amleague") }?.target
                    val own = if (league != null) c.leagueId == league.id else c.id == AmateurJobs.event(w, team)?.id
                    val expected = (if (!own || goal == null) null else if (league != null) maxOf(1, goal - 1) else if (goal <= 2) goal else goal + 1)
                        ?: league?.teamIds?.sortedByDescending { w.teams[it].elo }?.indexOf(tid)?.plus(1)
                        ?: if (AmateurJobs.runs(w, team)) c.placements.sortedByDescending { w.teams[it].elo }.indexOf(tid) + 1 else n / 2
                    ((expected - place) * 2.0).coerceIn(-8.0, 10.0) + (if (place == 1) 5 else 0)
                }
            }
            conf(w, delta, "${w.teams[tid].short}: ${ordinal(place)} in ${c.short}")
            if (place == 1) w.inbox.add(Message(w.day, "Board", "Congratulations: ${c.name}", "The board congratulates you on winning ${c.name}."))
        }
    }

    /** Your club changes divisions as the new season begins: promotion speaks for you, relegation against you (see [verdict]). */
    fun moved(w: World, team: dev.uem.em.model.Team, up: Boolean, to: String) {
        if (up) w.leagues.getOrNull(team.leagueId)?.let { FirstPro.note(w, team, it, 0.0, amateur = false) }
        if (w.isUserTeam(team.id) && team.parentId < 0) conf(w, if (up) 15.0 else -15.0, "${team.short}: ${if (up) "promoted" else "relegated"} to $to")
    }

    /** Season end: objectives reviewed; a manager below 20 confidence is dismissed. */
    fun seasonEnd(w: World) {
        val b = w.board ?: return
        if (w.userOrg < 0) return
        val org = w.orgs[w.userOrg]
        for (o in b.objectives) {
            val met = when (o.kind) {
                "league" -> {
                    val team = w.teams[o.teamId]
                    // (A club is judged by the league it played in, wherever it plays next.)
                    val mine = w.comps.filter { it.season == w.season && it.leagueId >= 0 && it.promoLeague < 0 && it.done && o.teamId in it.placements }
                    val last = mine.lastOrNull { it.leagueId == team.leagueId } ?: mine.lastOrNull()
                    val pos = last?.placements?.indexOf(o.teamId)?.plus(1) ?: 99
                    pos in 1..o.target
                }
                "amleague" -> AmateurJobs.place(w, w.teams[o.teamId]) in 1..o.target
                "worlds" -> w.comps.any { it.season == w.season && it.tier == CompTier.WORLDS && o.teamId in it.teamIds }
                else -> org.balance >= o.target
            }
            o.status = if (met) "met" else "missed"
            conf(w, if (met) 8.0 else -12.0, "${o.text}: ${o.status}")
        }
        if (!verdict(w) && b.contractEnd <= w.season) {
            b.contractEnd = w.season + 2
            w.inbox.add(Message(w.day, "Board", "Contract renewed", "The board renews your contract until the end of ${b.contractEnd}."))
        }
    }

    /** Below 20 the manager is dismissed: at the season's end, and once more when clubs change divisions on 1 January. */
    fun verdict(w: World): Boolean {
        val b = w.board ?: return false
        if (w.userOrg < 0 || w.sacked || b.confidence.roundToInt() >= 20) return w.sacked // (the number the board page shows)
        w.sacked = true
        ManagerHistory.note(w)
        w.inbox.add(Message(w.day, "Board", "You have been dismissed", "The board has lost confidence (${b.confidence.roundToInt()}/100). Other organisations have approached you: see the job offers."))
        return true
    }

    fun jobOffers(w: World): List<Int> {
        val rep = w.orgs.getOrNull(w.userOrg)?.rep ?: 50.0
        // (Amateur clubs of any country can be chosen as well, see [AmateurJobs]: nobody is left without a job.)
        return w.orgs.filter { o -> o.id != w.userOrg && o.teams.any { w.teams[it].active && w.teams[it].leagueId >= 0 } && o.rep <= rep + 8 + (o.teams.maxOfOrNull { ManagerRecord.fit(w,w.teams[it]) } ?: 0) }
            .sortedByDescending { it.rep }.take(6).map { it.id }
    }

    fun takeJob(w: World, orgId: Int) {
        w.userOrg = orgId
        w.sacked = false
        w.board = null
        AmateurJobs.begin(w)
        setupBoard(w)
        // (A club founded today has news of its own, see [OwnClub].)
        if (OwnClub.of(w, orgId)?.day != w.day) w.news.add(News(w.day, "${w.managerName} takes over at ${w.orgs[orgId].name}", "A new manager arrives at ${w.orgs[orgId].name}."))
    }

    /** Season awards per title: MVP, Rookie of the Year and the All-Pro team (by position). */
    fun awards(w: World) = awardParts(w).runAll()

    /** [awards] in parts (see [Pace]): game by game. */
    fun awardParts(w: World): Sequence<Unit> = sequence {
        val pace = Pace()
        for (id in w.titles) {
            if (pace.due()) { yield(Unit); pace.go() }
            val t = Catalogue.get(id)
            // Senior awards count the games of top leagues' clubs and of national teams: second divisions, whose best
            // clubs win most of their games, have their own awards (each league's splits and Player of the Year), and so
            // have the second teams (below).
            val levels = HashMap<Int, IntArray>()
            fun senior(teamId: Int, season: Int = w.season) = w.teams.getOrNull(teamId)?.let { tm ->
                tm.parentId < 0 && (if (tm.nationalOf.isNotEmpty()) !tm.nationalOf.startsWith("*") else levels.getOrPut(season) { Levels.clubs(w, id, season) }[teamId] == Levels.TOP)
            } != false
            val lines = w.players.mapNotNull { p -> p.stats.ofSeason(w.season).filter { it.titleId == id && senior(it.teamId) }.takeIf { it.isNotEmpty() }?.let { s -> Triple(p, s.sumOf { it.gp }, s.sumOf { it.ratingSum }) } }
            if (lines.isEmpty()) continue
            ManagerHistory.watch(w,id,w.players)
            val maxGp = lines.maxOf { it.second }
            val eligible = lines.filter { it.second >= maxGp * 0.6 }
            fun avg(x: Triple<dev.uem.em.model.Player, Int, Double>) = x.third / x.second
            // Position-fair (see comp.FairAward): each player against the regulars of their own position, with the game's
            // running correction that keeps every position near a fifth of the MVP awards.
            val cands = eligible.map { dev.uem.em.comp.FairAward.Cand(it.first.id, it.first.mainRole, avg(it)) }
            dev.uem.em.comp.FairAward.pick(cands, cands, w, id).takeIf { it >= 0 }?.let { give(w, id, "${t.short} Season MVP", it) }
            val young = eligible.filter { Dates.ageAt(it.first.birth, w.day) <= 20 }.map { it.first.id }.toHashSet()
            dev.uem.em.comp.FairAward.pick(cands.filter { it.id in young }, cands).takeIf { it >= 0 }?.let { give(w, id, "${t.short} Rookie of the Year", it) }
            for (role in t.lineup) eligible.filter { it.first.mainRole == role }.maxByOrNull { avg(it) }?.let { (p, _, _) -> give(w, id, "${t.short} All-Pro ${t.role(role).short}", p.id) }
            w.comps.firstOrNull { it.season == w.season && it.titleId == id && it.tier == CompTier.WORLDS && it.mvp >= 0 }?.let { give(w, id, "${it.short} MVP", it.mvp, it.id) }
            val comeback = eligible.mapNotNull { (p,games,sum) ->
                fun prior(year: Int): Double? {
                    val rows = p.stats.ofSeason(year).filter { it.titleId == id && senior(it.teamId, year) }
                    val gp = rows.sumOf { it.gp }
                    return if (gp>=10) rows.sumOf { it.ratingSum } / gp else null
                }
                val last = prior(w.season-1) ?: return@mapNotNull null
                val peak = prior(w.season-2) ?: return@mapNotNull null
                val gain = sum / games - last
                if (peak-last >= .04 && gain >= .04) p.id to gain else null
            }.maxByOrNull { it.second }
            if (comeback!=null) give(w,id,"${t.short} Comeback Player of the Year",comeback.first)
            leagueAwards(w, id)
            academyAwards(w, id)
        }
    }

    /**
     * Each professional league's Player of the Year: the best player over all its splits this year (60% of the most games
     * played, by average rating), linked to the year's last split so the league page's history shows it.
     */
    private fun leagueAwards(w: World, titleId: String) {
        for (lg in w.leagues.filter { it.titleId == titleId && !it.academy }) {
            val comps = w.comps.filter { it.season == w.season && it.leagueId == lg.id && it.split > 0 && it.done }
            if (comps.isEmpty()) continue
            val gp = HashMap<Int, Int>(); val r = HashMap<Int, Double>()
            for (c in comps) for ((pid, st) in c.pstats) { gp.merge(pid, st.gp, Int::plus); r.merge(pid, st.r, Double::plus) }
            val maxGp = gp.values.maxOrNull() ?: continue
            val cands = gp.keys.filter { gp[it]!! >= maxGp * 0.6 }.map { dev.uem.em.comp.FairAward.Cand(it, w.players.getOrNull(it)?.mainRole, r[it]!! / gp[it]!!) }
            val best = dev.uem.em.comp.FairAward.pick(cands, cands, w, titleId).takeIf { it >= 0 } ?: continue
            give(w, titleId, "${lg.short} Player of the Year", best, comps.maxBy { it.split }.id)
        }
    }

    /**
     * Academy league awards: the MVP and the Rookie of the Season (19 or younger) from the league's games this
     * season, and the Academy Team of the Season (best record over the splits, its head coach named).
     */
    private fun academyAwards(w: World, titleId: String) {
        for (al in w.leagues.filter { it.titleId == titleId && it.academy }) {
            val comps = w.comps.filter { it.season == w.season && it.leagueId == al.id && it.done }
            if (comps.isEmpty()) continue
            val gp = HashMap<Int, Int>(); val r = HashMap<Int, Double>()
            for (c in comps) for ((pid, st) in c.pstats) { gp.merge(pid, st.gp, Int::plus); r.merge(pid, st.r, Double::plus) }
            val maxGp = gp.values.maxOrNull() ?: continue
            val elig = gp.keys.filter { gp[it]!! >= maxGp * 0.6 }
            fun avg(pid: Int) = r[pid]!! / gp[pid]!!
            val label = if (al.short.contains("Academy")) al.short else "${al.short} Academy"
            val last = comps.maxBy { it.split }.id
            val cands = elig.map { dev.uem.em.comp.FairAward.Cand(it, w.players.getOrNull(it)?.mainRole, avg(it)) }
            dev.uem.em.comp.FairAward.pick(cands, cands, w, titleId).takeIf { it >= 0 }?.let { give(w, titleId, "$label MVP", it, last) }
            val young = elig.filter { Dates.ageAt(w.players[it].birth, w.day) <= 19 }.toHashSet()
            dev.uem.em.comp.FairAward.pick(cands.filter { it.id in young }, cands).takeIf { it >= 0 }?.let { give(w, titleId, "${al.short} Rookie of the Season", it, last) }
            val wins = HashMap<Int, Int>()
            for (c in comps) for (st in c.stages) for (row in st.standings) wins.merge(row.teamId, row.w, Int::plus)
            for (c in comps) c.placements.firstOrNull()?.let { wins.merge(it, 3, Int::plus) }
            wins.maxByOrNull { it.value }?.key?.let { tid ->
                w.awards.add(Award(w.season, titleId, "$label Team of the Season", -1, tid, last))
                val coach = w.staff.firstOrNull { it.teamId == tid && it.role == "head-coach" }
                w.news.add(News(w.day, "$label Team of the Season: ${w.teams[tid].name}", "${w.teams[tid].name}${coach?.let { " (head coach ${it.name()})" } ?: ""} had the best season of ${al.name}."))
            }
        }
    }

    private fun give(w: World, titleId: String, name: String, playerId: Int, compId: Int = -1) {
        val p = w.players[playerId]
        val a = Award(w.season, titleId, name, playerId, p.teamId, compId)
        w.awards.add(a)
        p.awards.add("${w.season} $name")
        p.rep = clamp(p.rep + 3 * Levels.weight(Levels.of(w, a)), 1.0, 99.0)
        if (name.contains("MVP") || w.isUserTeam(p.teamId)) w.news.add(News(w.day, "$name: ${p.handle}", "${p.handle} (${w.teams.getOrNull(p.teamId)?.name ?: "free agent"}) wins $name ${w.season}."))
    }

    /** Youth intake (end of season): prospects in every title; the user's academy reports the best. */
    fun youthIntake(w: World) = youthParts(w).runAll()

    /** [youthIntake] in parts (see [Pace]): game by game. */
    fun youthParts(w: World): Sequence<Unit> = sequence {
        val pace = Pace()
        val rng = Rng.derive(w.seed, "youth", w.season)
        val ctx = GenCtx(w, rng)
        for (p in w.players) ctx.handles.add(p.handle.lowercase())
        val userTitles = w.orgs.getOrNull(w.userOrg)?.teams?.map { w.teams[it].titleId }?.toSet() ?: emptySet()
        val academy = w.orgs.getOrNull(w.userOrg)?.facilities?.getOrElse(2) { 3 } ?: 3
        val found = ArrayList<String>()
        val all = ArrayList<dev.uem.em.model.Player>()
        for (id in w.titles) {
            if (pace.due()) { yield(Unit); pace.go() }
            val t = Catalogue.get(id)
            val pop = Catalogue.POPULARITY[id]!!
            val regs = w.leagues.filter { it.titleId == id && it.until == 0 }.flatMap { GameData.expand(it.region) }.ifEmpty { listOf("NA") }
            // Enough prospects to replace retirements: the pool stays near its size at the start, but no larger than the clubs can use (a place and a half
            // for every one there is), so that those who gave up looking for a club are not replaced one for one.
            val active = w.players.count { !it.retired && it.titleId == id }
            val places = w.teams.sumOf { if (it.active && it.titleId == id && it.leagueId >= 0) t.teamSize else 0 }
            val target = minOf(w.poolTarget.getOrPut(id) { active }, places * 3 / 2)
            val base = w.leagues.count { it.titleId == id && it.until == 0 } * 4
            val n = maxOf(base, ((target - active) * 0.6).roundToInt()).coerceAtMost(base * 6)
            val made = (0 until n).map {
                val country = GameData.pickNationality(rng, regs, t.isMoba, pop)
                val interest = Audience.index(w,id,country)
                PlayerGen.generate(ctx, id, null, country, rng.int(15, 17),
                    clamp(rng.normal(47.0 + (interest - 1) * 6 + Pipeline.boost(w,id,country), 6.0), 30.0, 66.0), rng.normal(4.0 + academy * 0.5, 3.0))
            }
            all.addAll(made)
        }
        if (pace.due()) { yield(Unit); pace.go() }
        Academies.intake(w, all)
        for (id in w.titles) {
            val t = Catalogue.get(id)
            val made = all.filter { it.titleId == id && it.teamId < 0 }
            if (id in userTitles) found.addAll(made.sortedByDescending { it.pa }.take(2).map { "${it.handle} (${t.short} ${t.role(it.mainRole).short}, ${it.nat}, age ${Dates.ageAt(it.birth, w.day)}, potential ${it.pa.roundToInt()})" })
        }
        val joined = all.filter { it.teamId >= 0 && w.isUserTeam(it.teamId) }
        if (joined.isNotEmpty()) w.inbox.add(Message(w.day, "Academy", "New academy prospects", joined.joinToString("\n") { "• ${it.handle} joins ${w.teams[it.teamId].name} (age ${Dates.ageAt(it.birth, w.day)}, potential ${it.pa.roundToInt()})" }))
        if (found.isNotEmpty()) w.inbox.add(Message(w.day, "Academy", "Youth intake ${w.season}", "Your academy staff recommend:\n" + found.joinToString("\n") { "• $it" } + "\nThey are free agents: sign them from the Market."))
    }
}
