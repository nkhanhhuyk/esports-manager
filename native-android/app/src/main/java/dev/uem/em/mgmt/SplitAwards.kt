package dev.uem.em.mgmt

import dev.uem.em.comp.Stages
import dev.uem.em.core.Dates
import dev.uem.em.core.clamp
import dev.uem.em.model.Award
import dev.uem.em.model.CompStats
import dev.uem.em.model.Competition
import dev.uem.em.model.Message
import dev.uem.em.model.News
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue

/**
 * League awards per split (CF1, December 2026), as the real leagues give them when a split ends: the All-Pro teams
 * (first, second and third team, one player per position), the Rookie of the Split, the Most Improved Player and the
 * Coach of the Split, for every professional league (academy leagues keep their season awards, see Career).
 *
 * Players are judged on the split's regular season (the first stage; the whole split when it has one stage): regulars
 * only (60% of their team's games), by average rating with a small bonus for the team's place in the standings, as
 * All-Pro votes lean on results. A rookie is in their first split in a league of this level or higher, aged 22 or
 * younger, without a career before the save. The most improved player gained the most average rating over their
 * previous split in the league. The coach of the split is the head coach whose team finished highest above where it
 * was expected to (its place in the previous split, or its strength among the league's teams).
 *
 * Stored as [Award]s of the split's competition (the coach's with [Award.staffId]); small legacy points ([pts]).
 */
object SplitAwards {
    val TEAMS = listOf("All-Pro 1st Team", "All-Pro 2nd Team", "All-Pro 3rd Team")
    const val ROOKIE = "Rookie of the Split"
    const val IMPROVED = "Most Improved Player"
    const val COACH = "Coach of the Split"
    /** The split's standout single-game performance (mgmt.Plays; from 22 Dec 2026). */
    const val PLAY = "Play of the Split"
    /**
     * Every other competition's All-Pro teams by position (from 22 Dec 2026): "<event> All-Pro First Team · Mid", then
     * the second and the third team, as a league split gives them. The first editions gave "All-Pro Team ·" and at most
     * a second team; those awards keep their names and count as the first team.
     */
    val EVENT_TEAMS = listOf("All-Pro First Team ·", "All-Pro Second Team ·", "All-Pro Third Team ·")
    private const val EVENT_TEAM_OLD = "All-Pro Team ·"

    fun isSplitAward(name: String) = TEAMS.any { name.contains(it) } || name.endsWith(ROOKIE) || name.endsWith(IMPROVED) || name.endsWith(COACH) || name.endsWith(PLAY)

    /** A competition's All-Pro team award (not a league split's). */
    fun isEventTeam(name: String) = eventTeam(name) >= 0

    /** An amateur event's best regular of 18 or under (from 24 Dec 2026). */
    const val RISING = "Rising Star"

    /** Which of an event's All-Pro teams an award is for (0 the first team, 1 the second, 2 the third), or -1. */
    fun eventTeam(name: String): Int = if (name.contains(EVENT_TEAM_OLD)) 0 else EVENT_TEAMS.indexOfFirst { name.contains(it) }

    /** Awards listed with their competition rather than in season lists: the split awards and the events' All-Pro teams. */
    fun isListedWithComp(name: String) = isSplitAward(name) || isEventTeam(name) || name.endsWith(RISING)

    /** Legacy points (GOAT / Hall of Fame): small, as a league gives three splits a year. Null: not a split award. */
    fun pts(name: String): Double? = when {
        name.contains(TEAMS[0]) -> 1.0
        name.contains(TEAMS[1]) -> 0.6
        name.contains(TEAMS[2]) -> 0.35
        name.endsWith(ROOKIE) -> 0.6
        name.endsWith(IMPROVED) -> 0.4
        name.endsWith(COACH) -> 1.0
        name.endsWith(PLAY) -> 0.3
        name.endsWith(RISING) -> 0.1
        else -> when (eventTeam(name)) { 0 -> 0.8; 1 -> 0.4; 2 -> 0.25; else -> null }
    }

    /** "Chovy (GEN)": an award's winner with the team they won it with, as the news writes it. */
    private fun named(w: World, pid: Int, tid: Int?): String =
        w.players[pid].handle + (w.teams.getOrNull(tid ?: w.players[pid].teamId)?.let { " (${it.short})" } ?: "")

    /** The split's awards, in the order shown: All-Pro teams, then rookie, most improved, coach. */
    fun of(w: World, c: Competition): List<Award> = w.awards.filter { it.compId == c.id && isSplitAward(it.name) }

    /** A regular of [stats]: played 60% of their team's games there. */
    private fun regulars(stats: Map<Int, CompStats>): Map<Int, CompStats> {
        val teamGp = HashMap<Int, Int>(); for (st in stats.values) teamGp[st.teamId] = maxOf(teamGp[st.teamId] ?: 0, st.gp)
        return stats.filter { (_, st) -> st.gp > 0 && st.gp * 10 >= (teamGp[st.teamId] ?: 0) * 6 }
    }

    /** The regular season's player stats (the first stage), or the whole split's. */
    private fun season(c: Competition): Map<Int, CompStats> =
        (if (c.stages.size >= 2) c.stageRows(0) else emptyMap()).ifEmpty { HashMap(c.pstats) }

    /** Given when a league split finishes (comp.Competitions.finish); once per split. */
    fun give(w: World, c: Competition) {
        if (c.leagueId < 0 || c.split <= 0) return
        val lg = w.leagues.getOrNull(c.leagueId) ?: return
        if (lg.academy || w.awards.any { it.compId == c.id && isSplitAward(it.name) }) return
        val t = Catalogue.get(c.titleId)
        val stats = season(c)
        val regs = regulars(stats)
        if (regs.isEmpty()) return
        val order = if (c.stages.isNotEmpty()) Stages.placements(w, c.stages[0]).ifEmpty { c.placements } else c.placements
        val rank = HashMap<Int, Int>().also { m -> order.forEachIndexed { i, tid -> m.putIfAbsent(tid, i) } }
        fun bonus(tid: Int) = when (rank[tid] ?: 99) { 0 -> 0.06; 1 -> 0.04; 2, 3 -> 0.02; else -> 0.0 }
        fun score(pid: Int) = regs[pid]!!.let { it.r / it.gp + bonus(it.teamId) }
        val label = "${lg.short} S${c.split}"
        val lines = ArrayList<String>()
        val mine = ArrayList<String>()
        val weight = Levels.weight(Levels.of(w, c)) // a second division's award makes less of a name than a top league's
        fun award(name: String, pid: Int, rep: Double) {
            val p = w.players.getOrNull(pid) ?: return
            val tid = regs[pid]?.teamId ?: p.teamId
            w.awards.add(Award(c.season, c.titleId, name, pid, tid, c.id))
            p.awards.add("${c.season} $name")
            p.rep = clamp(p.rep + rep * weight, 1.0, 99.0)
            if (w.isUserTeam(tid)) mine.add("${p.handle}: $name")
        }
        // All-Pro teams: by position, the best three regulars (each player in one team only).
        val firstTeam = ArrayList<String>()
        for (role in t.lineup) {
            val best = regs.keys.filter { w.players.getOrNull(it)?.mainRole == role }.sortedByDescending { score(it) }.take(3)
            best.forEachIndexed { i, pid ->
                award("$label ${TEAMS[i]} · ${t.role(role).short}", pid, doubleArrayOf(1.5, 0.8, 0.4)[i])
                if (i == 0) firstTeam.add("${t.role(role).short} ${named(w, pid, regs[pid]?.teamId)}")
            }
        }
        if (firstTeam.isNotEmpty()) lines.add("All-Pro 1st Team: ${firstTeam.joinToString(", ")}")
        // Rookie of the Split.
        val rookie = regs.keys.filter { isRookie(w, c, it) }.maxByOrNull { score(it) }
        rookie?.let { award("$label $ROOKIE", it, 1.0); lines.add("$ROOKIE: ${named(w, it, regs[it]?.teamId)}") }
        // Most Improved Player: against the previous split of the league.
        improved(w, c, regs)?.let { (pid, gain) -> award("$label $IMPROVED", pid, 0.8); lines.add("$IMPROVED: ${named(w, pid, regs[pid]?.teamId)}, +%.2f rating".format(gain)) }
        // Play of the Split: the split's standout single-game performance (kept as the games were played).
        Plays.of(c)?.let { play ->
            if (w.players.getOrNull(play.playerId) != null) {
                w.awards.add(Award(c.season, c.titleId, "$label $PLAY", play.playerId, play.teamId, c.id))
                w.players[play.playerId].awards.add("${c.season} $label $PLAY")
                w.players[play.playerId].rep = clamp(w.players[play.playerId].rep + 0.5 * weight, 1.0, 99.0)
                lines.add("$PLAY: ${Plays.text(w, c, play)}")
                if (w.isUserTeam(play.teamId)) mine.add("${w.players[play.playerId].handle}: $PLAY")
            }
        }
        // Coach of the Split.
        coach(w, c, order)?.let { (sid, tid) ->
            val s = w.staff[sid]
            w.awards.add(Award(c.season, c.titleId, "$label $COACH", -1, tid, c.id, staffId = sid))
            s.rep = clamp(s.rep + 2.0 * weight, 1.0, 99.0)
            lines.add("$COACH: ${s.name()} (${w.teams[tid].name})")
            if (w.isUserTeam(tid)) mine.add("${s.name()}: $COACH")
        }
        if (lines.isEmpty()) return
        w.news.add(News(w.day, "${lg.short} ${c.season} Split ${c.split} awards", lines.joinToString("\n"), order.take(4)))
        if (mine.isNotEmpty()) w.inbox.add(Message(w.day, "League", "${lg.short} ${c.season} Split ${c.split} awards", mine.joinToString("\n") { "• $it" }))
    }

    /**
     * Every other competition's All-Pro teams (the owner, 22 Dec 2026: "each competition should have competition all pro
     * teams", then "3 teams like the league split awards"): when it ends, the three best regulars in each position over
     * the whole event (average rating, a little for how far the team went) make its first, second and third team; two
     * teams at events of fewer than six teams. Not for league splits (their own three teams above), qualifiers (stages
     * toward the main events), all-star and select-squad events, or editions with too few games.
     */
    fun giveEvent(w: World, c: Competition) {
        // League splits have their own three teams; qualifiers, play-ins (a stage of their main event), all-star and
        // select-squad exhibitions have none (Plays.tracked: the same editions as the play of the event).
        if ((c.leagueId >= 0 && c.split > 0) || !Plays.tracked(w, c) || c.teamIds.size < 4) return
        if (w.awards.any { it.compId == c.id && isEventTeam(it.name) }) return
        val t = Catalogue.get(c.titleId)
        val field = Field(c)
        if (field.regs.size < t.lineup.size) return
        val first = ArrayList<String>()
        val mine = ArrayList<String>()
        for (role in t.lineup) {
            field.best(w, role).take(eventTeams(c)).forEachIndexed { i, pid ->
                val p = w.players[pid]
                val tid = field.regs[pid]?.teamId ?: p.teamId
                val name = "${c.short} ${EVENT_TEAMS[i]} ${t.role(role).short}"
                w.awards.add(Award(c.season, c.titleId, name, pid, tid, c.id))
                p.awards.add("${c.season} $name")
                p.rep = clamp(p.rep + doubleArrayOf(0.8, 0.4, 0.2)[i] * (0.5 + c.prestige / 100.0), 1.0, 99.0)
                if (i == 0) first.add("${t.role(role).short} ${named(w, pid, tid)}")
                if (w.isUserTeam(tid)) mine.add("${p.handle}: ${EVENT_TEAMS[i].removeSuffix(" ·")}")
            }
        }
        if (first.isEmpty()) return
        val play = Plays.of(c)?.let { Plays.text(w, c, it) }
        // The amateur scene's own award: the best young player of the event.
        val rising = if (Plays.amateur(c)) field.young(w) else null
        if (rising != null) {
            val p = w.players[rising]; val tid = field.regs[rising]?.teamId ?: p.teamId
            w.awards.add(Award(c.season, c.titleId, "${c.short} $RISING", rising, tid, c.id))
            p.awards.add("${c.season} ${c.short} $RISING")
            p.rep = clamp(p.rep + 0.8, 1.0, 99.0)
            if (w.isUserTeam(tid)) mine.add("${p.handle}: $RISING")
        }
        w.news.add(News(w.day, "${c.name}: the All-Pro teams", "First Team: ${first.joinToString(", ")}" + (play?.let { "\nPlay of the event: $it" } ?: "") + (rising?.let { "\n$RISING: ${named(w, it, field.regs[it]?.teamId)}" } ?: "") + "\nThe second and third teams are on the event's Awards tab.", c.placements.take(4)))
        if (mine.isNotEmpty()) w.inbox.add(Message(w.day, c.short, "${c.name} All-Pro honours", mine.joinToString("\n") { "• $it" }))
    }

    /** How many All-Pro teams an event names. */
    private fun eventTeams(c: Competition) = if (c.teamIds.size >= 6) 3 else 2

    /** An event's regulars of two games or more, ranked by average rating and a little for how far the team went. */
    private class Field(c: Competition) {
        val regs = regulars(HashMap(c.pstats)).filter { it.value.gp >= 2 }
        private val place = HashMap<Int, Int>().also { m -> c.placements.forEachIndexed { i, tid -> m.putIfAbsent(tid, i) } }
        private fun bonus(tid: Int) = when (place[tid] ?: 99) { 0 -> 0.08; 1 -> 0.05; 2, 3 -> 0.03; else -> 0.0 }
        private fun score(pid: Int) = regs[pid]!!.let { it.r / it.gp + bonus(it.teamId) }
        fun best(w: World, role: String): List<Int> = regs.keys.filter { w.players.getOrNull(it)?.mainRole == role }.sortedByDescending { score(it) }
        /** The best of those who were 18 or under when it ended. */
        fun young(w: World): Int? = regs.keys.filter { id -> w.players.getOrNull(id)?.let { Dates.ageAt(it.birth, w.day) <= 18 } == true }.maxByOrNull { score(it) }
    }

    /**
     * An older career, when it is opened: events that ended while the game named one All-Pro team (two at big events) get
     * the second and third teams they lack, from the statistics they kept. What was given stays, and the new places pay
     * no bonuses and make no news. How many were added.
     */
    fun complete(w: World): Int {
        var added = 0
        for (id in w.awards.filter { it.name.contains(EVENT_TEAM_OLD) }.map { it.compId }.distinct()) {
            val c = w.comps.getOrNull(id) ?: continue
            val t = Catalogue.get(c.titleId)
            val field = Field(c)
            val given = w.awards.filter { it.compId == id && isEventTeam(it.name) }
            var at = w.awards.indexOfLast { it.compId == id && isEventTeam(it.name) } + 1
            for (role in t.lineup) {
                val short = t.role(role).short
                val have = given.filter { it.name.endsWith("· $short") }.map { eventTeam(it.name) }
                val left = field.best(w, role).filter { pid -> given.none { it.playerId == pid } }.iterator()
                for (i in 0 until eventTeams(c)) {
                    if (i in have || !left.hasNext()) continue
                    val p = w.players[left.next()]
                    val name = "${c.short} ${EVENT_TEAMS[i]} $short"
                    w.awards.add(at, Award(c.season, c.titleId, name, p.id, field.regs[p.id]?.teamId ?: p.teamId, c.id))
                    // Contract bonuses are paid up to a place in this list (Clauses.daily): it moves along.
                    if (at <= w.bonusAwards) w.bonusAwards++
                    at++
                    p.awards.add(p.awards.indexOfLast { (it.take(4).toIntOrNull() ?: 0) <= c.season } + 1, "${c.season} $name")
                    added++
                }
            }
        }
        return added
    }

    /** First split in a league of this level or higher, 22 or younger, no career before the save. */
    fun isRookie(w: World, c: Competition, pid: Int): Boolean {
        val p = w.players.getOrNull(pid) ?: return false
        if (Dates.ageAt(p.birth, w.day) > 22) return false
        val start = if (w.firstSeason > 0) w.firstSeason else w.comps.minOfOrNull { it.season } ?: w.season
        if (p.career.any { it.season < start }) return false
        if (HistoryBook.of(w, p).isNotEmpty()) return false
        val tier = w.leagues.getOrNull(c.leagueId)?.tier ?: 1
        for (o in w.comps) {
            if (o.id == c.id || o.titleId != c.titleId || o.leagueId < 0 || o.split <= 0 || o.startDay >= c.startDay) continue
            val ol = w.leagues.getOrNull(o.leagueId) ?: continue
            if (ol.academy || ol.tier > tier) continue
            if ((o.pstats[pid]?.gp ?: 0) > 0) return false
        }
        return true
    }

    /** The regular with the largest gain in average rating over the league's previous split (at least 0.06), or null. */
    private fun improved(w: World, c: Competition, regs: Map<Int, CompStats>): Pair<Int, Double>? {
        val prev = w.comps.filter { it.leagueId == c.leagueId && it.split > 0 && it.done && it.id != c.id && it.startDay < c.startDay }.maxByOrNull { it.startDay } ?: return null
        val before = regulars(season(prev))
        if (before.isEmpty()) return null
        val avgs = regs.values.map { it.r / it.gp }.sorted()
        val median = avgs[avgs.size / 2]
        return regs.entries.mapNotNull { (pid, st) ->
            val b = before[pid] ?: return@mapNotNull null
            val now = st.r / st.gp
            if (now < median) null else pid to now - b.r / b.gp
        }.filter { it.second >= 0.06 }.maxByOrNull { it.second }
    }

    /** The Coach of the Split: (staff id, team id) of the head coach whose team beat its expected place by the most. */
    private fun coach(w: World, c: Competition, order: List<Int>): Pair<Int, Int>? {
        if (order.size < 4) return null
        val prev = w.comps.filter { it.leagueId == c.leagueId && it.split > 0 && it.done && it.id != c.id && it.startDay < c.startDay }.maxByOrNull { it.startDay }
        val byElo = order.sortedByDescending { w.teams[it].elo }
        val n = order.size
        fun expected(tid: Int): Int = prev?.placements?.indexOf(tid)?.takeIf { it >= 0 }?.coerceAtMost(n - 1) ?: byElo.indexOf(tid)
        val scored = order.mapIndexed { actual, tid -> tid to (expected(tid) - actual) + 3.0 * (n - actual) / n }.sortedByDescending { it.second }
        for ((tid, _) in scored) {
            val s = w.staff.firstOrNull { it.teamId == tid && it.role == "head-coach" && !it.retired } ?: continue
            return s.id to tid
        }
        return null
    }
}
