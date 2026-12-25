package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.core.Rng
import dev.uem.em.game.Advance
import dev.uem.em.gen.WorldGen
import dev.uem.em.game.BoxStore
import dev.uem.em.model.GameRecord
import dev.uem.em.model.World
import dev.uem.em.model.linesWhere
import dev.uem.em.sim.CompEval
import dev.uem.em.sim.Early
import dev.uem.em.sim.GameOutcome
import dev.uem.em.sim.Lineups
import dev.uem.em.sim.MobaEngine
import dev.uem.em.sim.Patch
import dev.uem.em.sim.QuickSim
import dev.uem.em.sim.TeamContexts
import dev.uem.em.titles.Catalogue
import dev.uem.em.titles.TitleDef
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Early-game and objective numbers (sim.Early): every MOBA game on the full engine and on the quick model records
 * each player's gold, creep score and level at the two marks and the game's firsts, consistent with its box score;
 * the numbers reach the players' season and competition totals; older box scores without them still count; they
 * survive a save. UEM_EARLY=1 adds the measurement the quick model's tables come from (build/early-probe.txt).
 */
class EarlyStatsTest {
    private fun games(w: World, t: TitleDef, n: Int, quick: Boolean, seed: String): List<GameOutcome> {
        val teams = w.teams.filter { it.titleId == t.id && it.active && it.leagueId >= 0 && it.parentId < 0 && it.kind.isEmpty() }
            .sortedByDescending { it.elo }.take(16).filter { tm -> Lineups.auto(w, tm).let { l -> l.size == t.teamSize && l.all { it >= 0 } } }
        val patch = Patch.of(w, t)
        return (0 until n).map { g ->
            val a = teams[g % teams.size]; val b = teams[(g * 7 + 3) % teams.size].takeIf { it.id != a.id } ?: teams[(g + 1) % teams.size]
            val rng = Rng.of("early|$seed|${t.id}|$g")
            val used = HashSet<String>()
            val ctxs = listOf(a, b).mapIndexed { side, tm ->
                val lineup = Lineups.auto(w, tm); val chars = HashMap<Int, String>()
                lineup.forEachIndexed { k, pid -> val opts = t.characters.filter { it.fits(t.lineupRoles[k]) && it.id !in used }; if (opts.isNotEmpty()) { val c = opts[rng.int(0, opts.size - 1)]; used.add(c.id); chars[pid] = c.id } }
                TeamContexts.build(w, tm, lineup, side, chars, null, 0.0, rng)
            }
            val evals = arrayOf(CompEval.NEUTRAL, CompEval.NEUTRAL)
            if (quick) QuickSim.moba(t, ctxs, evals, rng, w) else MobaEngine.simulate(t, ctxs, evals, rng, patch, null, MobaEngine.Opts(world = w))
        }
    }

    private fun spawn(w: World, t: TitleDef, code: Int) = QuickSim.spawnOf(t, dev.uem.em.titles.Neutrals.of(w, t.id), code)

    /** The early numbers of one engine outcome agree with its box score (sides, not series teams). */
    private fun check(w: World, t: TitleDef, o: GameOutcome, what: String, problems: MutableList<String>) {
        val e = o.early; val lines = o.book.lines
        if (e.size != Early.HEAD + Early.PER * lines.size || e[0] != Early.VERSION) { problems += "$what: early numbers missing or the wrong size (${e.size})"; return }
        val mk = Early.marks(t.id)
        if (e[Early.H_MA] != mk[0] * 60 || e[Early.H_MB] != mk[1] * 60) problems += "$what: marks ${e[Early.H_MA]}/${e[Early.H_MB]}"
        val cap = (MobaEngine.RULES[t.id]?.cap ?: 18) * 10
        for ((li, l) in lines.withIndex()) {
            val p = Early.HEAD + Early.PER * li
            for (m in 0..1) {
                val reached = o.duration >= mk[m] * 60
                val g = e[p + m * 3]; val c = e[p + m * 3 + 1]; val lv = e[p + m * 3 + 2]
                if (reached && (g <= 0 || c < 0 || lv !in 10..cap)) problems += "$what: ${l.roleId} at mark ${m + 1}: gold $g, cs $c, level $lv"
                if (!reached && (g != -1 || c != -1 || lv != -1)) problems += "$what: numbers for a mark the game never reached"
            }
            if (e[p + 3] >= 0 && (e[p + 3] < e[p] || e[p + 4] < e[p + 1] || e[p + 5] < e[p + 2])) problems += "$what: ${l.roleId} less at the second mark than the first"
        }
        val ki = t.statIndex["k"]!!
        val kills = lines.sumOf { it.s[ki] }
        val fb = e[Early.H_FB]
        if (kills > 0 && fb !in 0..1) problems += "$what: kills but no first blood"
        if (kills == 0.0 && fb != -1) problems += "$what: first blood without a kill"
        if (fb in 0..1) {
            e[Early.H_FBK].takeIf { it >= 0 }?.let { if (lines[it].team != fb) problems += "$what: first-blood killer not on the first-blood team" }
            e[Early.H_FBV].takeIf { it >= 0 }?.let { if (lines[it].team == fb) problems += "$what: first-blood victim on the first-blood team" }
            if (e[Early.H_FBT] !in 0..o.duration) problems += "$what: first blood at ${e[Early.H_FBT]} s of ${o.duration}"
            // (Ten kills in the last four minutes of twenty: no.)
            if (o.book.quick && e[Early.H_FBT] > Early.latestBlood(o.duration, kills.toInt()) + 1) problems += "$what: first blood only at ${e[Early.H_FBT]} s of ${o.duration}, with ${kills.toInt()} kills"
        }
        val tw = t.statIndex["towers"]
        val ft = e[Early.H_FT]
        if (ft in 0..1 && tw != null && lines.filter { it.team == ft }.sumOf { it.s[tw] } < 1) problems += "$what: first tower for a team without a tower"
        val fo = e[Early.H_FO]
        if (fo in 0..1 && (e[Early.H_FOC] * 2 + fo) !in o.objs.toList()) problems += "$what: first objective ${e[Early.H_FOC]} not among the team's objectives"
        // Nothing falls before it is there, and a Turtle comes before a Lord.
        if (fo in 0..1) {
            val from = spawn(w, t, e[Early.H_FOC])
            if (from == null || e[Early.H_FOT] !in (from * 60).toInt()..o.duration) problems += "$what: first objective ${e[Early.H_FOC]} at ${e[Early.H_FOT]} s, there from minute $from (${o.duration} s played)"
            if (o.book.quick && from != o.objs.filter { it / 2 < 1000 }.mapNotNull { spawn(w, t, it / 2) }.minOrNull()) problems += "$what: a later kind of objective came first"
        }
    }

    @Test
    fun fullAndQuickGamesRecordEarlyNumbers() {
        val w = MobaBalanceTest.world()
        val problems = ArrayList<String>()
        val winnerAhead = IntArray(2); val counted = IntArray(2)
        for (id in listOf("lol", "dota2", "mlbb", "hok", "wildrift")) {
            if (id !in w.titles) continue
            val t = Catalogue.get(id)
            for ((qi, quick) in listOf(false, true).withIndex()) {
                for ((gi, o) in games(w, t, if (quick) 12 else 4, quick, "check").withIndex()) {
                    check(w, t, o, "${t.short} ${if (quick) "quick" else "full"} game $gi", problems)
                    // The winner's team gold at the second mark: usually ahead.
                    val e = o.early
                    if (e.size >= Early.HEAD + Early.PER * o.book.lines.size && o.duration >= Early.marks(id)[1] * 60) {
                        val gold = IntArray(2); for ((li, l) in o.book.lines.withIndex()) gold[l.team] += e[Early.HEAD + Early.PER * li + 3]
                        counted[qi]++; if (gold[o.winner] > gold[1 - o.winner]) winnerAhead[qi]++
                    }
                }
            }
        }
        assertTrue(problems.take(20).joinToString("\n"), problems.isEmpty())
        // Winners are usually ahead at the second mark (real games: about two thirds to three quarters).
        for (qi in 0..1) assertTrue("winner ahead at the second mark in ${winnerAhead[qi]} of ${counted[qi]} (${if (qi == 0) "full" else "quick"})",
            counted[qi] == 0 || winnerAhead[qi] >= counted[qi] * 0.5)
        // Sides become series teams in a box score.
        val e = IntArray(Early.HEAD) { -1 }.also { it[0] = Early.VERSION; it[Early.H_FB] = 0; it[Early.H_FT] = 1; it[Early.H_FO] = -1 }
        val mapped = Early.mapSides(e, intArrayOf(1, 0))
        assertEquals(1, mapped[Early.H_FB]); assertEquals(0, mapped[Early.H_FT]); assertEquals(-1, mapped[Early.H_FO])
    }

    /**
     * When first blood comes in quick games: at any time, near what the game's matches have. (Until 25 Dec 2026 a quarter of the Mobile Legends
     * games had it at exactly 1:00, and Dota 2's came at 7:03 on average; professional matches have it at 2:07.)
     */
    @Test
    fun firstBloodComesAtAnyTime() {
        val w = MobaBalanceTest.world()
        for ((id, usual) in mapOf("lol" to 250.0..390.0, "dota2" to 100.0..180.0, "mlbb" to 80.0..135.0, "hok" to 140.0..220.0, "wildrift" to 180.0..280.0)) {
            if (id !in w.titles) continue
            val out = games(w, Catalogue.get(id), 300, true, "firsts").filter { it.early.size > Early.H_FBT && it.early[Early.H_FB] >= 0 }
            val at = out.map { it.early[Early.H_FBT] }
            val most = at.groupingBy { it }.eachCount().maxBy { it.value }
            assertTrue("$id: ${most.key} s in ${most.value} of ${at.size} games", most.value <= at.size / 25)
            assertTrue("$id: first blood at ${at.average().toInt()} s on average", at.average() in usual)
            assertTrue("$id: ${at.min()} s", at.min() >= 10 && out.all { it.early[Early.H_FBT] <= it.duration })
        }
    }

    @Test
    fun totalsGrowOlderBoxScoresCountAndSavesKeepThem() {
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, TestData.seed("early"), "E", Dates.day(2026, 11, 21))
        Advance.recordAll = true
        // Into the season until enough MOBA games are played (the first weeks are the off-season).
        fun mobaDone() = w.fixtures.count { it.done && Catalogue.get(it.titleId).isMoba }
        try { while (mobaDone() < 60 && w.day < Dates.day(w.season, 3, 15)) Advance.run(w, 7) } finally { Advance.recordAll = false }
        var withEarly = 0; var moba = 0
        var sample: GameRecord? = null; var sampleTitle: TitleDef? = null
        for (f in w.fixtures) {
            if (!f.done) continue
            val t = Catalogue.get(f.titleId)
            if (!t.isMoba) continue
            val rec = BoxStore.get(w, f.id) ?: continue
            for (g in rec.games) { moba++; if (Early.has(g)) { withEarly++; if (sample == null) { sample = g; sampleTitle = t } } }
        }
        assertTrue("MOBA games played: $moba", moba > 20)
        assertEquals("every MOBA box score has early numbers", moba, withEarly)
        // Season and competition totals: games with early numbers, never more than the games played.
        var lines = 0
        for (p in w.players) for (l in p.stats.linesWhere { s, ti, _ -> s == w.season && Catalogue.get(ti).isMoba }) {
            if (l.gp == 0) continue
            val t = Catalogue.get(l.titleId)
            val ge = Early.at(l.s, t, Early.G_E)
            assertTrue("${p.handle}: $ge early games of ${l.gp}", ge >= 1 && ge <= l.gp)
            assertTrue("${p.handle}: team kills ${Early.at(l.s, t, Early.T_K)}", Early.at(l.s, t, Early.T_K) >= l.s[t.statIndex["k"]!!])
            lines++
        }
        assertTrue("season lines with early numbers: $lines", lines > 50)
        var rows = 0
        for (c in w.comps) { val t = Catalogue.get(c.titleId); if (!t.isMoba) continue
            for ((_, cs) in c.pstats) if (cs.gp > 0) { assertTrue(Early.at(cs.v, t, Early.G_E) in 1.0..cs.gp.toDouble()); rows++ } }
        assertTrue("competition rows: $rows", rows > 50)
        // A box score from before these numbers: the team numbers still count, the early ones are left out.
        val g = sample!!; val t = sampleTitle!!
        val old = GameRecord(winner = g.winner, duration = g.duration, mapId = g.mapId, lines = g.lines, objs = g.objs)
        assertTrue(!Early.has(old))
        val s = Early.add(t, old, 0, DoubleArray(t.stats.size))
        assertEquals(t.stats.size + Early.N, s.size)
        assertEquals(0.0, Early.at(s, t, Early.G_E), 0.0)
        assertTrue(Early.at(s, t, Early.T_K) >= g.lines[0].s[t.statIndex["k"]!!])
        // Totals shorter than the slots (an older save) read as zero.
        assertEquals(0.0, Early.at(DoubleArray(t.stats.size), t, Early.GD_A), 0.0)
        // A save keeps them.
        val back = ProtoBuf.decodeFromByteArray(GameRecord.serializer(), ProtoBuf.encodeToByteArray(GameRecord.serializer(), g))
        assertTrue(back.early.contentEquals(g.early))
    }

    /** Measurement for the quick model's tables (UEM_EARLY=1, UEM_EARLY_N games per title, default 80). */
    @Test
    fun probe() {
        if (System.getenv("UEM_EARLY") == null) return
        val w = MobaBalanceTest.world()
        val n = System.getenv("UEM_EARLY_N")?.toIntOrNull() ?: 80
        val sb = StringBuilder()
        for (id in System.getenv("UEM_EARLY_TITLES")?.split(',') ?: listOf("lol", "dota2", "mlbb", "hok", "wildrift")) {
            if (id !in w.titles) continue
            val t = Catalogue.get(id)
            val gi = t.statIndex["gold"]!!; val ci = t.statIndex["cs"]!!
            val mk = Early.marks(id)
            val fullShare = DoubleArray(3); var rest = ""
            for (quick in listOf(false, true)) {
                val out = games(w, t, n, quick, "probe")
                val firsts = Array(3) { IntArray(2) } // [fb, ft, fo][winner's, games with one]
                val both = Array(3) { IntArray(2) } // the same, in games where both teams had a kill, tower or objective
                val ki = t.statIndex["k"] ?: -1; val tw = t.statIndex["towers"] ?: -1
                val times = Array(3) { ArrayList<Double>() }
                val lead = Array(2) { ArrayList<Double>() }
                val rate = Array(2) { DoubleArray(4) } // [mark][gold, gold expected, cs, cs expected]
                val lvl = Array(2) { DoubleArray(4) } // [mark][core sum, core n, support sum, support n]
                val laneGd = Array(2) { DoubleArray(2) } // [mark][sum |gd|, n]
                var mins = 0.0
                for (o in out) {
                    val e = o.early; if (e.size < Early.HEAD) continue
                    mins += o.duration / 60.0
                    // What each team had at the end: kills, towers, objectives (the quick model gives a first only to a team that had one).
                    val had = Array(3) { IntArray(2) }
                    for (l in o.book.lines) { if (ki >= 0) had[0][l.team] += l.s[ki].toInt(); if (tw >= 0) had[1][l.team] += l.s[tw].toInt() }
                    // (An objective: of the kind that is there first of all that were taken.)
                    val from = o.objs.filter { it / 2 < 1000 }.mapNotNull { spawn(w, t, it / 2) }.minOrNull()
                    for (c in o.objs) if (c / 2 < 1000 && from != null && spawn(w, t, c / 2) == from) had[2][c % 2]++
                    for ((k, h) in listOf(Early.H_FB, Early.H_FT, Early.H_FO).withIndex()) if (e[h] >= 0) {
                        firsts[k][1]++; if (e[h] == o.winner) firsts[k][0]++
                        if (had[k][0] > 0 && had[k][1] > 0) { both[k][1]++; if (e[h] == o.winner) both[k][0]++ }
                        val at = e[listOf(Early.H_FBT, Early.H_FTT, Early.H_FOT)[k]]; if (at >= 0) times[k].add(at.toDouble())
                    }
                    for (m in 0..1) {
                        if (o.duration < mk[m] * 60) continue
                        val frac = mk[m] * 60.0 / o.duration
                        val gold = DoubleArray(2)
                        for ((li, l) in o.book.lines.withIndex()) {
                            val p = Early.HEAD + Early.PER * li + m * 3
                            gold[l.team] += e[p]
                            rate[m][0] += e[p]; rate[m][1] += l.s[gi] * frac; rate[m][2] += e[p + 1]; rate[m][3] += l.s[ci] * frac
                            if (t.role(l.roleId).isSupport) { lvl[m][2] += e[p + 2] / 10.0; lvl[m][3]++ } else { lvl[m][0] += e[p + 2] / 10.0; lvl[m][1]++ }
                            val oi = Early.opponent(o.book.lines, li)
                            if (oi >= 0 && l.team == 0) { laneGd[m][0] += kotlin.math.abs(e[p] - e[Early.HEAD + Early.PER * oi + m * 3]).toDouble(); laneGd[m][1]++ }
                        }
                        val wg = gold[o.winner]; val lg = gold[1 - o.winner]
                        lead[m].add((wg - lg) / max(1.0, (wg + lg) / 2))
                    }
                }
                fun mean(l: List<Double>) = if (l.isEmpty()) 0.0 else l.average()
                fun sd(l: List<Double>) = if (l.size < 2) 0.0 else mean(l).let { m -> sqrt(l.sumOf { (it - m) * (it - m) } / (l.size - 1)) }
                fun pct(k: Int) = firsts[k][0].toDouble() / max(1, firsts[k][1])
                fun pctBoth(k: Int) = both[k][0].toDouble() / max(1, both[k][1])
                sb.appendLine("${t.short} ${if (quick) "quick" else "full "}: $n games, %.1f min".format(mins / n))
                sb.appendLine("  winner's firsts: blood %.2f (%d games), tower %.2f (%d), objective %.2f (%d)".format(pct(0), firsts[0][1], pct(1), firsts[1][1], pct(2), firsts[2][1]))
                sb.appendLine("    when both teams had one: blood %.2f (%d), tower %.2f (%d), objective %.2f (%d)".format(pctBoth(0), both[0][1], pctBoth(1), both[1][1], pctBoth(2), both[2][1]))
                sb.appendLine("  winner's team gold lead: @%d %.3f ± %.3f (%d games)   @%d %.3f ± %.3f (%d)".format(mk[0], mean(lead[0]), sd(lead[0]), lead[0].size, mk[1], mean(lead[1]), sd(lead[1]), lead[1].size))
                sb.appendLine("  gold vs the game's rate: @%d %.3f  @%d %.3f;  cs vs rate: @%d %.3f  @%d %.3f".format(mk[0], rate[0][0] / max(1.0, rate[0][1]), mk[1], rate[1][0] / max(1.0, rate[1][1]), mk[0], rate[0][2] / max(1.0, rate[0][3]), mk[1], rate[1][2] / max(1.0, rate[1][3])))
                sb.appendLine("  level: @%d cores %.2f supports %.2f   @%d cores %.2f supports %.2f".format(mk[0], lvl[0][0] / max(1.0, lvl[0][1]), lvl[0][2] / max(1.0, lvl[0][3]), mk[1], lvl[1][0] / max(1.0, lvl[1][1]), lvl[1][2] / max(1.0, lvl[1][3])))
                sb.appendLine("  lane |gold diff|: @%d %.0f  @%d %.0f".format(mk[0], laneGd[0][0] / max(1.0, laneGd[0][1]), mk[1], laneGd[1][0] / max(1.0, laneGd[1][1])))
                sb.appendLine("  times (s): first blood %.0f ± %.0f, first tower %.0f ± %.0f, first objective %.0f ± %.0f".format(mean(times[0]), sd(times[0]), mean(times[1]), sd(times[1]), mean(times[2]), sd(times[2])))
                if (!quick) {
                    for (k in 0..2) fullShare[k] = pct(k)
                    rest = "%.3f, %.3f, %.3f, %.3f, %.2f, %.2f, %.2f, %.2f, %.1f, %.1f, %.0f.0, %.0f.0, %.0f.0, %.0f.0, %.0f.0, %.0f.0".format(
                        mean(lead[0]), sd(lead[0]), mean(lead[1]), sd(lead[1]),
                        rate[0][0] / max(1.0, rate[0][1]), rate[1][0] / max(1.0, rate[1][1]), rate[0][2] / max(1.0, rate[0][3]), rate[1][2] / max(1.0, rate[1][3]),
                        lvl[0][0] / max(1.0, lvl[0][1]), lvl[1][0] / max(1.0, lvl[1][1]), mean(times[0]), sd(times[0]), mean(times[1]), sd(times[1]), mean(times[2]), sd(times[2]))
                } else {
                    // The quick model's chance when both teams had one, set so that its share of firsts is the full engines'
                    // (the firsts it must give the winner, when only the winner had one, do not depend on the chance).
                    val matched = DoubleArray(3) { k -> ((fullShare[k] * firsts[k][1] - (firsts[k][0] - both[k][0])) / max(1, both[k][1])).coerceIn(0.05, 0.95) }
                    sb.appendLine("  table (quick-matched): \"$id\" to Tab(%.2f, %.2f, %.2f, $rest),".format(matched[0], matched[1], matched[2]))
                }
            }
        }
        File("build").mkdirs(); File("build/early-probe.txt").writeText(sb.toString())
        println(sb)
    }
}
