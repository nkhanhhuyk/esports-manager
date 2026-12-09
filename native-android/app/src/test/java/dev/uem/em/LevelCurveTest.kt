package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.model.CompTier
import dev.uem.em.model.Fixture
import dev.uem.em.sim.Lineups
import dev.uem.em.sim.MobaEngine
import dev.uem.em.sim.SeriesSim
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.function.Consumer

/**
 * The levels shown in the full MOBA engines (and read by the death timers) follow pro games: the team's average level
 * at fixed times inside the bands below, supports behind their team. build/level-curves.txt lists the curves by position.
 *
 * Pro-game references (team averages): LoL about 10 at 15 minutes and 14-15.5 at 30, supports one to two levels behind;
 * MLBB and Honor of Kings 10-11 at 10 minutes and about 15 by 20; Wild Rift about 9 at 10 minutes and 11.5-12 at 15;
 * Dota 2 about 13.5 at 20 minutes and 17.5-19 at 30, the position 5 support five or more levels behind the mid laner.
 */
class LevelCurveTest {
    @Test
    fun shownLevelsFollowProGames() {
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, TestData.seed("boxscores"), "B", Dates.day(2026, 11, 21))
        val n = System.getenv("UEM_LCURVE_GAMES")?.toIntOrNull() ?: 60
        val out = StringBuilder(); val problems = ArrayList<String>()
        // title -> (minute, low, high) bands for the team's average shown level
        val bands = mapOf(
            "mlbb" to listOf(Triple(10, 9.5, 12.0), Triple(15, 12.5, 15.0)),
            "hok" to listOf(Triple(10, 9.5, 12.0), Triple(15, 12.5, 15.0)),
            "wildrift" to listOf(Triple(10, 8.0, 10.5), Triple(15, 10.5, 13.0)),
            "lol" to listOf(Triple(15, 9.0, 11.5), Triple(30, 13.5, 16.5)),
            "dota2" to listOf(Triple(20, 12.5, 15.5), Triple(30, 16.5, 20.0)),
        )
        for ((k, id) in bands.keys.withIndex()) {
            val t = dev.uem.em.titles.Catalogue.get(id)
            val comp = w.comps.first { it.titleId == id && it.tier == CompTier.LEAGUE && it.circuit.isBlank() }
            val teams = w.teams.filter { it.titleId == id && it.active && it.kind.isEmpty() && it.nationalOf.isEmpty() && it.parentId < 0 && it.roster.size >= t.teamSize }.sortedByDescending { it.elo }.take(16)
            // [5-minute mark][position 0-4, shown average, power average]
            val lv = Array(12) { DoubleArray(7) }; val cnt = IntArray(12)
            // Death timers: [phase: before 10 min, 10-20, 20-30, 30+][position] sum of seconds and deaths.
            val tm = Array(4) { DoubleArray(5) }; val tn = Array(4) { IntArray(5) }
            var games = 0; var mins = 0.0
            val rows = ArrayList<IntArray>()
            for (i in 0 until n) {
                val a = teams[i % teams.size]; val b = teams[(i * 7 + 3) % teams.size]
                if (a.id == b.id) continue
                val f = Fixture(-(7_500_000 + k * 10_000 + i), comp.id, 0, id, w.day, a.id, b.id, 1)
                rows.clear()
                MobaEngine.levelHook = Consumer { rows.add(it) }
                MobaEngine.deathHook = Consumer { r -> val ph = (r[1] / 600).coerceAtMost(3); val pos = r[10].coerceIn(0, 4); tm[ph][pos] += r[31].toDouble(); tn[ph][pos]++ }
                val o = try { SeriesSim.run(w, f, arrayOf(Lineups.ensure(w, a).toList(), Lineups.ensure(w, b).toList())) } finally { MobaEngine.levelHook = null; MobaEngine.deathHook = null }
                val g = o.record.games.firstOrNull() ?: continue
                games++; mins += g.duration / 60.0
                for (r in rows) {
                    val m = r[0] / 60
                    if (m % 5 != 0 || m / 5 >= 12) continue
                    val b5 = m / 5
                    cnt[b5]++
                    for (pos in 0..4) lv[b5][pos] += (r[1 + pos] + r[6 + pos]) / 2.0
                    lv[b5][5] += (1..10).sumOf { r[it] } / 10.0
                    lv[b5][6] += (11..20).sumOf { r[it] } / 10.0
                }
            }
            out.appendLine("$id: $games games, %.1f min".format(mins / maxOf(1, games)))
            out.appendLine("  min  " + t.lineup.joinToString(" ") { "%5s".format(t.role(it).short) } + "   avg power")
            for (b5 in 1 until 12) {
                if (cnt[b5] < 5) continue
                val c = cnt[b5].toDouble()
                out.appendLine("  %3d  %s  %5.1f %5.1f  (%d games)".format(b5 * 5, (0..4).joinToString(" ") { "%5.1f".format(lv[b5][it] / c) }, lv[b5][5] / c, lv[b5][6] / c, cnt[b5]))
            }
            out.appendLine("  death timer (s)  " + t.lineup.joinToString(" ") { "%5s".format(t.role(it).short) } + "    all")
            var prev = 0.0
            for (ph in 0..3) {
                val all = tn[ph].sum()
                if (all < 20) continue
                val mean = tm[ph].sum() / all
                out.appendLine("  %-15s  %s  %5.1f  (%d deaths)".format(listOf("before 10 min", "10-20 min", "20-30 min", "after 30 min")[ph],
                    (0..4).joinToString(" ") { if (tn[ph][it] == 0) "    -" else "%5.1f".format(tm[ph][it] / tn[ph][it]) }, mean, all))
                // The timers grow through the game (levels and, but for Dota 2, the clock).
                if (mean <= prev) problems.add("$id: death timers %.1f s in a later phase, not above %.1f".format(mean, prev))
                prev = mean
            }
            for ((m, lo, hi) in bands.getValue(id)) {
                val c = cnt[m / 5].toDouble()
                if (c < 10) { problems.add("$id: too few games reach $m minutes"); continue }
                val avg = lv[m / 5][5] / c
                if (avg !in lo..hi) problems.add("$id: average level %.1f at $m minutes, outside %.1f-%.1f".format(avg, lo, hi))
            }
            // Supports trail their team (Dota 2's position 5 well behind the mid laner).
            val m = bands.getValue(id).last().first; val c = cnt[m / 5].toDouble()
            if (c >= 10) {
                val row = lv[m / 5]
                val sup = t.lineup.indexOfLast { t.role(it).isSupport || it == "pos5" }
                val others = (0..4).filter { it != sup && !(id == "dota2" && t.lineup[it] == "pos4") }.map { row[it] / c }.average()
                val gap = others - row[sup] / c
                val need = if (id == "dota2") 4.0 else if (id == "lol") 1.0 else 0.4
                if (gap < need) problems.add("$id: the support only %.1f levels behind at $m minutes (want %.1f+)".format(gap, need))
            }
        }
        println(out)
        java.io.File("build/level-curves.txt").writeText(out.toString())
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }
}
