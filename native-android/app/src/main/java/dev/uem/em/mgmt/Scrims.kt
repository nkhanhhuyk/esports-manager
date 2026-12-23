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
 * region and level, with a quick practice model (no replays). Players work through their pools, no
 * character twice in a block, and one or two picks a game are tests of something else ([picks]); the
 * results build a record per character (or map) for the current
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
        // Each game's most wanted characters of the patch, sorted once a week.
        val wanted = HashMap<String, List<String>>()
        for (pl in week.plans) wanted.getOrPut(pl.t.id) {
            if (pl.t.draft.mode != "sequential") emptyList() else pl.t.characters.sortedByDescending { pl.patch.charMeta[it.id] ?: 0.0 }.take(CONTESTED).map { it.id }
        }
        week.results = dev.uem.em.game.Advance.parallel(week.plans.map { pl -> java.util.concurrent.Callable { play(w, pl, strength, wanted.getValue(pl.t.id)) } })
    }

    /** The results applied in block order. */
    fun apply(w: World, week: Week) { for (r in week.results) apply(w, r) }

    /** A block to play: two teams of a game and server, the round of the week it belongs to. */
    internal class Plan(val t: TitleDef, val patch: Patch, val a: Team, val b: Team, val round: Int, val booking: SessionBooking? = null)

    /** One game of a block: both sides' characters, the map, their strategies, who won. */
    internal class Game(val a: Side, val b: Side, val map: String, val styleA: String, val styleB: String, val aWins: Boolean)
    /** What one side played, in lineup order, and the slots whose pick was a test (their numbers in a row). */
    internal class Side(val chars: List<String>, val tests: String)
    internal class Result(val plan: Plan, val games: List<Game>)

    /**
     * The gap in strength with which a side wins 73 % of practice games: that of the game's official ones, or a little
     * more, as both sides try things. (It was 3.2 everywhere: the best clubs won 31 of 36, more than their matches.)
     */
    private fun width(t: TitleDef) = if (t.isMoba) (6.0 / dev.uem.em.sim.QuickSim.slope(t.id)).coerceIn(4.0, 8.0) else 6.0

    /** A block played on a simulation thread: reads the world, changes nothing. */
    private fun play(w: World, pl: Plan, strength: java.util.concurrent.ConcurrentHashMap<Int, Double>, strongest: List<String>): Result {
        val t = pl.t; val a = pl.a; val b = pl.b
        val rng = Rng.derive(w.seed, "scrimblock", t.id, w.day, a.id, b.id, pl.round)
        val book = pl.booking?.book
        val lineup = book?.starters ?: a.lineup
        val sa = if (book == null) strength.getOrPut(a.id) { Lineups.strength(w, a) }
            else lineup.mapIndexed { i,id -> dev.uem.em.sim.Ratings.effectiveness(w.players[id],t,t.lineupRoles[i]) }.average()
        val sb = strength.getOrPut(b.id) { Lineups.strength(w, b) }
        val games = if (t.isMoba) 3 else 2
        val out = ArrayList<Game>()
        val drafted = t.draft.mode == "sequential" && t.characters.isNotEmpty()
        val width = width(t)
        // What each side played earlier in the block (nobody plays a character twice, as in a Fearless series).
        val hadA = HashSet<String>(); val hadB = HashSet<String>()
        repeat(games) { g ->
            // Scrims are where strategies are tried: now and then a side plays another style than its usual one.
            val stA = if (pl.booking?.goal == Practice.goals[2]) book?.style ?: a.style else tryStyle(t, a, rng, g); val stB = tryStyle(t, b, rng, g)
            // Some of the patch's most wanted characters are banned in practice too.
            val bans = strongest.filterTo(HashSet()) { rng.chance(BANNED) }
            val focus = if (pl.booking?.goal == Practice.goals[1]) book?.board?.priority else null
            val map = if (pl.booking?.goal == Practice.goals[3]) book?.map.orEmpty() else if (!t.isMoba && t.maps.isNotEmpty()) rng.pick(t.maps).id else ""
            fun first() = picks(w, t, pl.patch, a, rng, g, stA, hadA, bans, map, lineup, focus)
            fun second(taken: Set<String>) = picks(w, t, pl.patch, b, rng, g, stB, hadB, taken, map)
            // The sides take turns picking first.
            val ca: Side; val cb: Side
            if (!drafted) { ca = first(); cb = second(emptySet()) }
            else if (g % 2 == 0 || focus != null) { ca = first(); bans.addAll(ca.chars); cb = second(bans) }
            else { cb = second(bans); bans.addAll(cb.chars); ca = first() }
            if (t.isMoba) { hadA.addAll(ca.chars); hadB.addAll(cb.chars) }
            val d = power(w, t, pl.patch, a, ca.chars, map, sa, stA, lineup) - power(w, t, pl.patch, b, cb.chars, map, sb, stB)
            out.add(Game(ca, cb, map, stA, stB, rng.chance(1.0 / (1.0 + exp(-d / width)))))
        }
        return Result(pl, out)
    }

    private fun apply(w: World, r: Result) {
        val a = r.plan.a; val b = r.plan.b
        val keep = w.isUserTeam(a.id) || w.isUserTeam(b.id) || a.id in w.followed || b.id in w.followed
        var wa = 0; var wb = 0
        val pa = ArrayList<String>(); val pb = ArrayList<String>(); val maps = ArrayList<String>(); val res = StringBuilder()
        val ta = ArrayList<String>(); val tb = ArrayList<String>(); val sa = ArrayList<String>(); val sb = ArrayList<String>()
        for (g in r.games) {
            if (g.aWins) wa++ else wb++
            res.append(if (g.aWins) 'W' else 'L')
            for (c in g.a.chars) note(a, c, g.aWins)
            for (c in g.b.chars) note(b, c, !g.aWins)
            note(a, "style:${g.styleA}", g.aWins)
            note(b, "style:${g.styleB}", !g.aWins)
            if (g.map.isNotEmpty()) { note(a, "map:${g.map}", g.aWins); note(b, "map:${g.map}", !g.aWins) }
            // Practice on what they played.
            for ((team, cs) in listOf(a to g.a.chars, b to g.b.chars)) (if (team === a) r.plan.booking?.book?.starters ?: team.lineup else team.lineup).filter { it >= 0 }.forEachIndexed { i, pid ->
                val p = w.players[pid]
                cs.getOrNull(i)?.let { c -> p.profChar[c] = clamp((p.profChar[c] ?: 30.0) + 0.12, 0.0, 95.0) }
                if (g.map.isNotEmpty()) p.profMap[g.map] = clamp((p.profMap[g.map] ?: 40.0) + 0.1, 0.0, 95.0)
            }
            r.plan.booking?.let { Study.rehearse(a,it,g.a.chars,g.styleA) }
            if (keep) {
                pa.add(g.a.chars.joinToString(",")); pb.add(g.b.chars.joinToString(",")); if (g.map.isNotEmpty()) maps.add(g.map)
                ta.add(g.a.tests); tb.add(g.b.tests); sa.add(if (g.styleA == a.style) "" else g.styleA); sb.add(if (g.styleB == b.style) "" else g.styleB)
            }
        }
        r.plan.booking?.let { session ->
            if (session.goal == Practice.goals[0]) a.chemistry = minOf(99.0,a.chemistry + .12)
            for (id in session.book?.starters ?: a.lineup)
                w.players[id].fatigue = minOf(100.0,w.players[id].fatigue + 1)
        }
        val rs = res.toString()
        a.scrimLog.add(ScrimBlock(w.day, b.id, wa, wb, pa, pb, maps, rs, ta, sa))
        b.scrimLog.add(ScrimBlock(w.day, a.id, wb, wa, pb, pa, maps, rs.map { if (it == 'W') 'L' else 'W' }.joinToString(""), tb, sb))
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

    /** The patch's strongest characters, of which some are banned in a practice game, and how often each one is. */
    private const val CONTESTED = 12
    private const val BANNED = 0.35
    /** How much a player's own order of preference counts, and how much a pick the team has hardly tried on this patch does over one it has played a lot. */
    private const val LIKED = 0.7
    private const val CURIOUS = 0.6
    /** The chance that a pick is a test: in the first game of a block, and more in each later one (early in a patch more again). */
    private const val TEST = 0.15
    private const val TEST_LATER = 0.12
    private const val TEST_NEW_PATCH = 1.4

    /**
     * What a team plays in one scrim game of a block (the [game]th, with what it played before in the block in [had] and
     * what is banned or taken in [taken]).
     *
     * Players used to choose among their top three on nearly every occasion, so a team's log showed the same five
     * characters for weeks (the owner, 23 Dec 2026: "scrims still use the same heroes all the time and barely any
     * experiments"). Now each player works through the whole pool of the patch: what the team has not tried counts for
     * more, what it has played a lot for less, until the results tell them apart (measured against the team's own win
     * rate: a strong team wins with nearly everything). And one or two picks a game, more as the block goes on and early
     * in a patch, are tests of something outside that pool ([test]). VALORANT's agents follow the [map] too.
     */
    private fun picks(w: World, t: TitleDef, patch: Patch, team: Team, rng: Rng, game: Int, style: String, had: Set<String>, taken: Set<String>, map: String, lineup: List<Int> = team.lineup, focus: String? = null): Side {
        if (t.characters.isEmpty()) return Side(emptyList(), "")
        val used = HashSet(taken).also { it.addAll(had) }
        val stats = team.scrimStats
        val lanes = dev.uem.em.titles.LaneFit.now(w, t)
        val bot = dev.uem.em.titles.RoleMeta.bot(w, t.id); val drafting = dev.uem.em.titles.RoleMeta.drafting(w, t.id)
        val out = ArrayList<String>()
        val tests = StringBuilder()
        lineup.forEachIndexed { i, pid ->
            if (pid < 0 || i >= t.lineupRoles.size) return@forEachIndexed
            val p = w.players[pid]
            if (focus != null && focus !in used && t.charIndex[focus]?.let { lanes.plays(it, t.lineupRoles[i]) } == true) {
                used.add(focus)
                out.add(focus)
                return@forEachIndexed
            }
            val all = Draft.prefs(t, patch, p, i, team.style, bot, drafting)
            var played = 0.0; var won = 0.0
            for (c in all) { played += stats.games(c.id); won += stats.wins(c.id) }
            val usual = (won + 1) / (played + 2)
            val testing = (TEST + TEST_LATER * game) * (if (played < 12) TEST_NEW_PATCH else 1.0)
            val trial = if (rng.chance(testing)) test(t, patch, lanes, i, style, stats, used, rng) else null
            val c = trial ?: run {
                // The strategy being tried asks for its own characters; the pool's order is made for the usual one.
                fun suits(c: dev.uem.em.titles.CharDef) = (if (style == team.style) 0.0 else ((c.styles[style] ?: 5.0) - (c.styles[team.style] ?: 5.0)) / 10 * 0.8) +
                    (if (t.id == "valorant" && map.isNotEmpty()) dev.uem.em.titles.MapMeta.fit(map, c.id) else 0.0)
                // How it did against what the team usually wins.
                fun worth(c: dev.uem.em.titles.CharDef): Double { val n = stats.games(c.id); return if (n == 0f) 0.0 else ((stats.wins(c.id) + 2 * usual) / (n + 2) - usual) * n / (n + 4) }
                val open = kotlin.math.ln(2.0 + played)
                all.withIndex().filter { it.value.id !in used }.maxByOrNull { (k, c) ->
                    (all.size - k) / all.size.toDouble() * LIKED + worth(c) * 2.0 + CURIOUS * kotlin.math.sqrt(open / (1.0 + stats.games(c.id))) + suits(c) + rng.next() * 0.25
                }?.value ?: test(t, patch, lanes, i, style, stats, used, rng)
            } ?: return@forEachIndexed
            if (trial != null) tests.append(out.size)
            used.add(c.id); out.add(c.id)
        }
        return Side(out, tests.toString())
    }

    /**
     * A test for one lineup slot: any character that can be played there on this patch, better a strong or a fitting one the
     * team has not tried; about one test in five is a character of another position that comes near this one. It mostly
     * fails, and now and then a team finds something (a patch has to open the position before it is drafted in a match).
     */
    private fun test(t: TitleDef, patch: Patch, lanes: dev.uem.em.titles.LaneFit.Table, slot: Int, style: String, stats: Tallies, used: Set<String>, rng: Rng): dev.uem.em.titles.CharDef? {
        val role = t.lineupRoles[slot]
        val stray = rng.chance(0.2)
        var best: dev.uem.em.titles.CharDef? = null; var bv = -1e9
        // (Drawn at random and weighed: a sort of the whole roster for every test would cost a season seconds.)
        repeat(16) {
            val c = rng.pick(t.characters)
            if (c.id in used || c.id == best?.id) return@repeat
            val fit = lanes.of(c, role)
            if (if (stray) fit >= 1.0 || fit < 0.3 else fit < dev.uem.em.titles.LaneFit.PLAYABLE) return@repeat
            val v = (patch.charMeta[c.id] ?: 0.0) / 10 + ((c.styles[style] ?: 5.0) - 5) / 10 - 0.3 * stats.games(c.id) + (if (stray) fit else 0.0) + rng.next() * 0.5
            if (v > bv) { bv = v; best = c }
        }
        return best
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
