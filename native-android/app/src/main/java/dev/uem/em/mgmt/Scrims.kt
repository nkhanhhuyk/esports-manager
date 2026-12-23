package dev.uem.em.mgmt

import dev.uem.em.core.Rng
import dev.uem.em.core.clamp
import dev.uem.em.data.GameData
import dev.uem.em.model.ScrimBlock
import dev.uem.em.model.ScrimStat
import dev.uem.em.model.Tallies
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.sim.Draft
import dev.uem.em.sim.Lineups
import dev.uem.em.sim.Patch
import dev.uem.em.titles.Catalogue
import dev.uem.em.titles.TitleDef
import kotlin.math.exp

/**
 * Scrims: every week each team plays its scrim blocks (Team.scrims, 0 to 6) against partners of its
 * region and level, with a quick practice model (no replays). Teams try their comfort and meta
 * picks and test new ones; the results build a record per character (or map) for the current
 * patch, so a team works out what works for it. That record moves its real drafts toward what
 * worked (and away from what failed), players get practice on what they played, and both sides
 * see what the other likes to pick. Teams also test strategies (styles) and AI teams switch to the one their
 * scrims favour. A new patch halves the old record.
 */
object Scrims {
    private const val KEEP = 12

    /** Scrim partners on the same servers: the macro region of a team's league region. */
    private fun server(team: Team): String = GameData.expand(team.region).firstOrNull()?.let { GameData.regions[it]?.macro } ?: team.region

    /**
     * The week's scrims. The pairings are drawn first; then every block is played on the simulation threads (each
     * reads the world as it stands at the start of the week and draws from its own random stream, so the order the
     * threads finish in changes nothing); the results are applied afterwards in block order. The app keeps the
     * world-changing part on its main thread, so this used to be the longest pause of a simulated week.
     */
    fun weekly(w: World) { val wk = plan(w); play(w, wk); apply(w, wk) }

    /** A week of scrims: the blocks drawn ([plan], changes the world), played ([play], reads it only), applied ([apply]). */
    class Week internal constructor(internal val plans: List<Plan>) { internal var results: List<Result> = emptyList() }

    /** The week's pairings (and each team's patch record rolled over). */
    fun plan(w: World): Week {
        val plans = ArrayList<Plan>()
        Affiliates.weekly(w)
        for (id in w.titles) {
            val t = Catalogue.get(id)
            val patch = Patch.of(w, t)
            ClubProjects.invite(w,id)
            val teams = w.teams.filter { it.active && it.titleId == id && it.nationalOf.isEmpty() && it.scrims > 0 && it.lineup.count { p -> p >= 0 } >= t.teamSize }
            for (visitor in w.teams) {
                if (visitor.titleId == id && visitor.practice.isNotEmpty()) {
                    Practice.consume(w,visitor)?.let { booking ->
                        val partner = w.teams[booking.opponent]
                        rollPatch(visitor,patch.n)
                        rollPatch(partner,patch.n)
                        plans.add(Plan(t,patch,visitor,partner,8,booking))
                    }
                }
                if(visitor.titleId!=id || visitor.campHost<0 || visitor.campUntil<w.day) continue
                val host=w.teams.getOrNull(visitor.campHost) ?: continue
                if(host.titleId!=id || !ClubProjects.ready(w,visitor) || !ClubProjects.ready(w,host)) continue
                rollPatch(visitor,patch.n);rollPatch(host,patch.n)
                plans.add(Plan(t,patch,visitor,host,7))
            }
            if (teams.size < 2) continue
            val rng = Rng.derive(w.seed, "scrims", id, w.day)
            for (tm in teams) rollPatch(tm, patch.n)
            for ((_, pool) in teams.groupBy { server(it) }) {
                val rounds = pool.maxOf { it.scrims.coerceIn(0, 6) }
                for (k in 0 until rounds) {
                    // Random keys drawn once per team (a comparator must not change between comparisons).
                    val want = pool.filter { it.scrims > k }.map { it to it.elo + rng.normal(0.0, 70.0) }.sortedBy { it.second }.map { it.first }.toMutableList()
                    while (want.size >= 2) {
                        val a = want.removeAt(0)
                        val b = want.removeAt(rng.int(0, minOf(2, want.size - 1)))
                        plans.add(Plan(t, patch, a, b, k))
                    }
                }
            }
        }
        return Week(plans)
    }

    /** Every block played on the simulation threads; reads the world, changes nothing (any thread). */
    fun play(w: World, week: Week) {
        if (week.plans.isEmpty()) return
        val strength = java.util.concurrent.ConcurrentHashMap<Int, Double>()
        week.results = dev.uem.em.game.Advance.parallel(week.plans.map { pl -> java.util.concurrent.Callable { play(w, pl, strength) } })
    }

    /** The results applied in block order. */
    fun apply(w: World, week: Week) { for (r in week.results) apply(w, r) }

    /** A block to play: two teams of a game and server, the round of the week it belongs to. */
    internal class Plan(val t: TitleDef, val patch: Patch, val a: Team, val b: Team, val round: Int, val booking: SessionBooking? = null)

    /** One game of a block: both sides' characters, the map, their strategies, who won. */
    internal class Game(val ca: List<String>, val cb: List<String>, val map: String, val styleA: String, val styleB: String, val aWins: Boolean)
    internal class Result(val plan: Plan, val games: List<Game>)

    /** A block played on a simulation thread: reads the world, changes nothing. */
    private fun play(w: World, pl: Plan, strength: java.util.concurrent.ConcurrentHashMap<Int, Double>): Result {
        val t = pl.t; val a = pl.a; val b = pl.b
        val rng = Rng.derive(w.seed, "scrimblock", t.id, w.day, a.id, b.id, pl.round)
        val book = pl.booking?.book
        val lineup = book?.starters ?: a.lineup
        val sa = if (book == null) strength.getOrPut(a.id) { Lineups.strength(w, a) }
            else lineup.mapIndexed { i,id -> dev.uem.em.sim.Ratings.effectiveness(w.players[id],t,t.lineupRoles[i]) }.average()
        val sb = strength.getOrPut(b.id) { Lineups.strength(w, b) }
        val games = if (t.isMoba) 3 else 2
        val out = ArrayList<Game>()
        repeat(games) { g ->
            val ca = picks(w, t, pl.patch, a, rng, emptySet(),lineup,
                if (pl.booking?.goal == Practice.goals[1]) book?.board?.priority else null)
            val cb = picks(w, t, pl.patch, b, rng, if (t.draft.mode == "sequential") ca.toSet() else emptySet())
            val map = if (pl.booking?.goal == Practice.goals[3]) book?.map.orEmpty() else if (!t.isMoba && t.maps.isNotEmpty()) rng.pick(t.maps).id else ""
            // Scrims are where strategies are tried: now and then a side plays another style than its usual one.
            val stA = if (pl.booking?.goal == Practice.goals[2]) book?.style ?: a.style else tryStyle(t, a, rng, g); val stB = tryStyle(t, b, rng, g)
            val d = power(w, t, pl.patch, a, ca, map, sa, stA, lineup) - power(w, t, pl.patch, b, cb, map, sb, stB)
            out.add(Game(ca, cb, map, stA, stB, rng.chance(1.0 / (1.0 + exp(-d / 3.2)))))
        }
        return Result(pl, out)
    }

    private fun apply(w: World, r: Result) {
        val a = r.plan.a; val b = r.plan.b
        val keep = w.isUserTeam(a.id) || w.isUserTeam(b.id) || a.id in w.followed || b.id in w.followed
        var wa = 0; var wb = 0
        val pa = ArrayList<String>(); val pb = ArrayList<String>(); val maps = ArrayList<String>(); val res = StringBuilder()
        for (g in r.games) {
            if (g.aWins) wa++ else wb++
            res.append(if (g.aWins) 'W' else 'L')
            for (c in g.ca) note(a, c, g.aWins)
            for (c in g.cb) note(b, c, !g.aWins)
            note(a, "style:${g.styleA}", g.aWins)
            note(b, "style:${g.styleB}", !g.aWins)
            if (g.map.isNotEmpty()) { note(a, "map:${g.map}", g.aWins); note(b, "map:${g.map}", !g.aWins) }
            // Practice on what they played.
            for ((team, cs) in listOf(a to g.ca, b to g.cb)) (if (team === a) r.plan.booking?.book?.starters ?: team.lineup else team.lineup).filter { it >= 0 }.forEachIndexed { i, pid ->
                val p = w.players[pid]
                cs.getOrNull(i)?.let { c -> p.profChar[c] = clamp((p.profChar[c] ?: 30.0) + 0.12, 0.0, 95.0) }
                if (g.map.isNotEmpty()) p.profMap[g.map] = clamp((p.profMap[g.map] ?: 40.0) + 0.1, 0.0, 95.0)
            }
            r.plan.booking?.let { Study.rehearse(a,it,g.ca,g.styleA) }
            if (keep) { pa.add(g.ca.joinToString(",")); pb.add(g.cb.joinToString(",")); if (g.map.isNotEmpty()) maps.add(g.map) }
        }
        r.plan.booking?.let { session ->
            if (session.goal == Practice.goals[0]) a.chemistry = minOf(99.0,a.chemistry + .12)
            for (id in session.book?.starters ?: a.lineup)
                w.players[id].fatigue = minOf(100.0,w.players[id].fatigue + 1)
        }
        val rs = res.toString()
        a.scrimLog.add(ScrimBlock(w.day, b.id, wa, wb, pa, pb, maps, rs))
        b.scrimLog.add(ScrimBlock(w.day, a.id, wb, wa, pb, pa, maps, rs.map { if (it == 'W') 'L' else 'W' }.joinToString("")))
        while (a.scrimLog.size > KEEP) a.scrimLog.removeAt(0)
        while (b.scrimLog.size > KEEP) b.scrimLog.removeAt(0)
        // AI teams settle on the strategy their scrims say works best on this patch (yours stays as you set it).
        for (tm in listOf(a, b)) if (!w.isUserTeam(tm.id)) bestStyle(r.plan.t, tm)?.let { tm.style = it }
    }

    /** The strategy a side plays in a scrim game: usually its own, sometimes one it is testing (more often early in a patch). */
    private fun tryStyle(t: TitleDef, team: Team, rng: Rng, game: Int): String {
        if (t.styles.size < 2) return team.style
        val tried = team.scrimStats.let { s -> (0 until s.size).count { s.keyAt(it).startsWith("style:") } }
        val p = if (tried < 3) 0.35 else 0.18
        return if (game > 0 && rng.chance(p)) rng.pick(t.styles.filter { it != team.style }.ifEmpty { t.styles }) else team.style
    }

    /** A style clearly better than the current one in scrims on this patch (enough games), or null. */
    private fun bestStyle(t: TitleDef, team: Team): String? {
        val s = team.scrimStats
        val best = (0 until s.size).filter { s.keyAt(it).startsWith("style:") && s.gamesAt(it) >= 8f }.maxByOrNull { bonusOf(s.gamesAt(it), s.winsAt(it)) } ?: return null
        val name = s.keyAt(best).removePrefix("style:")
        return if (name != team.style && name in t.styles && bonusOf(s.gamesAt(best), s.winsAt(best)) > bonusOf(s, "style:${team.style}") + 0.12) name else null
    }

    /** Draft weight of a character (or map) from a team's scrims on this patch: -0.5 (failed) .. +0.5 (works), by how sure it is. */
    fun bonusOf(st: ScrimStat?): Double = if (st == null) 0.0 else bonusOf(st.g.toFloat(), st.w.toFloat())
    private fun bonusOf(s: Tallies, key: String): Double = bonusOf(s.games(key), s.wins(key))
    private fun bonusOf(games: Float, wins: Float): Double {
        if (games == 0f) return 0.0
        val rate = (wins + 1.0) / (games + 2.0) - 0.5
        return rate * games / (games + 4.0)
    }

    /** What a team's scrims say about every character it tried on this patch (for its drafts). */
    fun bonus(w: World, team: Team): Map<String, Double> {
        val t = Catalogue.get(team.titleId)
        val s = team.scrimStats
        if (team.scrimPatch != Patch.of(w, t).n || s.isEmpty()) return emptyMap()
        return HashMap<String, Double>(s.size * 2).also { for (i in 0 until s.size) it[s.keyAt(i)] = bonusOf(s.gamesAt(i), s.winsAt(i)) }
    }

    private fun note(team: Team, key: String, won: Boolean) = team.scrimStats.add(key, 1f, if (won) 1f else 0f)

    private fun rollPatch(team: Team, n: Int) {
        if (team.scrimPatch == n) return
        // A new patch: what worked before is only half known now.
        team.scrimStats.fade(1f) { (it.toInt() / 2).toFloat() }
        team.surprisePick = ""
        team.surpriseStyle = ""
        team.scrimPatch = n
    }

    /** Characters a team plays in one scrim game: comfort and meta, what worked in scrims, and a test pick now and then. */
    private fun picks(w: World, t: TitleDef, patch: Patch, team: Team, rng: Rng, taken: Set<String>, lineup: List<Int> = team.lineup, focus: String? = null): List<String> {
        if (t.characters.isEmpty()) return emptyList()
        val used = HashSet(taken)
        val out = ArrayList<String>()
        lineup.forEachIndexed { i, pid ->
            if (pid < 0 || i >= t.lineupRoles.size) return@forEachIndexed
            val p = w.players[pid]
            if (focus != null && focus !in used && t.charIndex[focus]?.let { dev.uem.em.titles.LaneFit.now(w, t).plays(it, t.lineupRoles[i]) } == true) {
                used.add(focus)
                out.add(focus)
                return@forEachIndexed
            }
            val all = Draft.prefs(t, patch, p, i, team.style, dev.uem.em.titles.RoleMeta.bot(w, t.id), dev.uem.em.titles.RoleMeta.drafting(w, t.id)).filter { it.id !in used }
            val cands = all.take(7)
            if (cands.isEmpty()) return@forEachIndexed
            // Scrims are for experimenting: early in a patch (little scrim data for this player's pool) a third of the
            // picks test something new, later about one in seven; the tests favour what the team has barely tried.
            val stats = team.scrimStats
            val known = cands.sumOf { stats.games(it.id).toInt() }
            val explore = if (known < 10) 0.33 else if (known < 30) 0.22 else 0.14
            val c = if (rng.chance(explore)) all.take(14).minBy { stats.games(it.id) + rng.next() * 2.5 }
            else cands.withIndex().maxBy { (k, c) -> (7 - k) / 7.0 + bonusOf(stats, c.id) * 2.5 + rng.next() * 0.35 }.value
            used.add(c.id); out.add(c.id)
        }
        return out
    }

    /** A side's strength in one scrim game: its players, what they picked and how well they know it. */
    private fun power(w: World, t: TitleDef, patch: Patch, team: Team, picks: List<String>, map: String, base: Double, style: String = team.style, lineup: List<Int> = team.lineup): Double {
        // A strategy strong on this patch helps; one the team rarely plays costs a little familiarity.
        var s = base + (patch.styles[style] ?: 0.0) * 8 - (if (style != team.style) 0.4 else 0.0)
        val ids = lineup.filter { it >= 0 }
        if (picks.isNotEmpty()) {
            var q = 0.0
            val lanes = dev.uem.em.titles.LaneFit.now(w, t)
            picks.forEachIndexed { i, c ->
                val p = ids.getOrNull(i)?.let { w.players[it] }
                // Away from its own positions a character is a little weaker (see titles.LaneFit.factor; the ratings are about 70).
                val role = t.lineupRoles.getOrNull(i); val ch = t.charIndex[c]
                if (role != null && ch != null) q += (dev.uem.em.titles.LaneFit.factor(lanes.of(ch, role)) - 1) * 70
                q += (patch.charMeta[c] ?: 0.0) * 0.22 + (((p?.profChar?.get(c) ?: 30.0) - 60.0) / 10.0) * 0.8
            }
            s += q / picks.size
        }
        if (map.isNotEmpty()) s += (ids.map { w.players[it].profMap[map] ?: 40.0 }.average() - 50.0) * 0.08
        return s + (team.chemistry - 60.0) * 0.03
    }

    /** What a team saw its scrim partners pick (blocks with picks kept: your and followed teams). */
    fun seen(w: World, team: Team): List<Pair<String, Int>> {
        val n = HashMap<String, Int>()
        for (bl in team.scrimLog) for (g in bl.oppPicks) for (c in g.split(',')) if (c.isNotBlank()) n[c] = (n[c] ?: 0) + 1
        return n.entries.sortedByDescending { it.value }.map { it.key to it.value }
    }
}
