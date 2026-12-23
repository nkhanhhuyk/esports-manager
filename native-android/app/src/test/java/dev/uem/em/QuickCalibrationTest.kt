package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.model.CompTier
import dev.uem.em.sim.Lineups
import dev.uem.em.sim.SeriesSim
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * The quick model (Fast / Balanced background matches) against the full engines: the same series played both ways,
 * how often the stronger team wins a game, by the gap in team strength. The quick model is calibrated per game to
 * the full engines (QuickSim.SLOPE), so the favourite wins about as often either way.
 */
class QuickCalibrationTest {
    class Tally { val full = IntArray(8); val fullN = IntArray(8); val quick = IntArray(8); val quickN = IntArray(8) }

    @Test
    fun quickModelMatchesTheFullEngines() {
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, "calib", "C", Dates.day(2026, 11, 21))
        val per = System.getenv("UEM_CALIB")?.toIntOrNull() ?: 250
        // Tuning: UEM_SKILL="lol=2.0,cs2=2.2" sets the full engines' skill factors; UEM_FULL_ONLY skips the quick model.
        System.getenv("UEM_SKILL")?.split(',')?.forEach { kv -> val (k, v) = kv.split('='); if (k in setOf("valorant", "cs2")) dev.uem.em.sim.SHOOTER_SKILL[k] = v.toFloat() else dev.uem.em.sim.MobaEngine.SKILL[k] = v.toFloat() }
        val only = System.getenv("UEM_TITLES")?.split(',')?.toSet()
        val fullOnly = System.getenv("UEM_FULL_ONLY") != null
        val out = StringBuilder()
        val bad = ArrayList<String>()
        fun bucket(g: Double) = when { g < 2 -> 0; g < 4 -> 1; g < 7 -> 2; g < 11 -> 3; else -> 4 }
        for (id in w.titles) {
            if (only != null && id !in only) continue
            val comps = w.comps.filter { it.season == w.season && it.titleId == id && it.tier == CompTier.LEAGUE && it.split > 0 }
            val pairs = ArrayList<Pair<Int, Int>>()
            for (c in comps) { val teams = w.leagues[c.leagueId].teamIds.filter { w.teams[it].active }; for (i in teams.indices) for (j in i + 1 until teams.size) pairs.add(teams[i] to teams[j]) }
            val rng = dev.uem.em.core.Rng.of("calib-$id")
            val all = rng.shuffle(pairs.toMutableList())
            val tally = Tally()
            var fullGames = 0; var quickGames = 0; var fullFav = 0; var quickFav = 0
            var k = 0
            fun play(series: Int) { while (k < minOf(series, all.size)) {
                val (a, b) = all[k]
                val ta = w.teams[a]; val tb = w.teams[b]
                val la = ta.lineup.takeIf { l -> l.isNotEmpty() && l.all { it >= 0 } } ?: Lineups.auto(w, ta)
                val lb = tb.lineup.takeIf { l -> l.isNotEmpty() && l.all { it >= 0 } } ?: Lineups.auto(w, tb)
                val sa = Lineups.strength(w, ta); val sb = Lineups.strength(w, tb)
                val gap = abs(sa - sb); val favA = sa >= sb
                val bk = bucket(gap)
                for (quick in if (fullOnly) listOf(false) else listOf(false, true)) {
                    val f = dev.uem.em.model.Fixture(900_000 + k * 2 + (if (quick) 1 else 0), comps.first().id, 0, id, w.day + 30, a, b, 3)
                    val o = SeriesSim.run(w, f, arrayOf(la, lb), quick = quick)
                    val favWins = if (favA) o.wins[0] else o.wins[1]
                    val games = o.wins[0] + o.wins[1]
                    if (quick) { tally.quick[bk] += favWins; tally.quickN[bk] += games; quickFav += favWins; quickGames += games }
                    else { tally.full[bk] += favWins; tally.fullN[bk] += games; fullFav += favWins; fullGames += games }
                }
                k++
            } }
            fun gap() = if (fullOnly) 0.0 else abs(fullFav.toDouble() / fullGames - quickFav.toDouble() / quickGames)
            play(per)
            // About 580 games give each share to four points either way: a gap over the limit is measured on four times as many before it counts.
            if (gap() > 0.06) play(per * 4)
            val pick = all.take(k)
            fun pct(x: Int, n: Int) = if (n == 0) "  -  " else "%4.0f%%".format(100.0 * x / n)
            out.appendLine("$id: favourite wins ${pct(fullFav, fullGames)} of games on the full engines, ${pct(quickFav, quickGames)} on the quick model ($fullGames / $quickGames games)")
            out.appendLine("   by strength gap  <2: ${pct(tally.full[0], tally.fullN[0])} vs ${pct(tally.quick[0], tally.quickN[0])} | 2-4: ${pct(tally.full[1], tally.fullN[1])} vs ${pct(tally.quick[1], tally.quickN[1])} | 4-7: ${pct(tally.full[2], tally.fullN[2])} vs ${pct(tally.quick[2], tally.quickN[2])} | 7-11: ${pct(tally.full[3], tally.fullN[3])} vs ${pct(tally.quick[3], tally.quickN[3])} | 11+: ${pct(tally.full[4], tally.fullN[4])} vs ${pct(tally.quick[4], tally.quickN[4])}")
            // Calibration (UEM_CALIB_SWEEP=1): the quick model's favourite rate for other slopes on the same series.
            if (System.getenv("UEM_CALIB_SWEEP") != null) {
                val keep = dev.uem.em.sim.QuickSim.slope(id)
                val line = StringBuilder("   sweep:")
                for (sl in (System.getenv("UEM_CALIB_SLOPES") ?: "1.0,0.8,0.65,0.5,0.4,0.3,0.22,0.15,0.1").split(',').map { it.toDouble() }) {
                    dev.uem.em.sim.QuickSim.SLOPE[id] = sl
                    var fav = 0; var n = 0
                    for ((k, ab) in pick.withIndex()) {
                        val (a, b) = ab; val ta = w.teams[a]; val tb = w.teams[b]
                        val la = ta.lineup.takeIf { l -> l.isNotEmpty() && l.all { it >= 0 } } ?: Lineups.auto(w, ta)
                        val lb = tb.lineup.takeIf { l -> l.isNotEmpty() && l.all { it >= 0 } } ?: Lineups.auto(w, tb)
                        val favA = Lineups.strength(w, ta) >= Lineups.strength(w, tb)
                        val f = dev.uem.em.model.Fixture(950_000 + k, comps.first().id, 0, id, w.day + 30, a, b, 3)
                        val o = SeriesSim.run(w, f, arrayOf(la, lb), quick = true)
                        fav += if (favA) o.wins[0] else o.wins[1]; n += o.wins[0] + o.wins[1]
                    }
                    line.append(" $sl→${pct(fav, n)}")
                }
                dev.uem.em.sim.QuickSim.SLOPE[id] = keep
                out.appendLine(line)
            }
            if (gap() > 0.06) bad.add("$id: favourite ${pct(fullFav, fullGames)} full vs ${pct(quickFav, quickGames)} quick")
        }
        println(out)
        java.io.File("build/quick-calibration.txt").writeText(out.toString())
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }
}
