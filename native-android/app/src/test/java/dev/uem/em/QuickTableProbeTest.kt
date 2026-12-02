package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.model.CompTier
import dev.uem.em.sim.Lineups
import dev.uem.em.sim.SeriesSim
import dev.uem.em.titles.Catalogue
import org.junit.Assume
import org.junit.Test

/**
 * Opt-in (UEM_QTABLE=series per game): measures the full engines' box scores to build the quick model's tables
 * (sim/QuickTables.kt): game length, kills per game, each position's share of kills and deaths, assist rate, and every
 * other statistic per minute (MOBAs) or per round (shooters) for winners and losers. Writes build/quick-tables.kt.
 */
class QuickTableProbeTest {
    @Test
    fun measureFullEngines() {
        val per = System.getenv("UEM_QTABLE")?.toIntOrNull()
        Assume.assumeTrue("opt-in", per != null)
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, "qtable", "Q", Dates.day(2026, 11, 21))
        val sb = StringBuilder()
        sb.appendLine("    // Measured from the full engines by QuickTableProbeTest (${per} series per game).")
        sb.appendLine("    val T: Map<String, Table> = mapOf(")
        for (id in w.titles) {
            val t = Catalogue.get(id)
            val keys = t.stats.map { it.key }
            val ki = keys.indexOf("k"); val di = keys.indexOf("d"); val ai = keys.indexOf("a")
            val comps = w.comps.filter { it.season == w.season && it.titleId == id && it.tier == CompTier.LEAGUE && it.split > 0 }
            val pairs = ArrayList<Pair<Int, Int>>()
            for (c in comps) { val teams = w.leagues[c.leagueId].teamIds.filter { w.teams[it].active }; for (i in teams.indices) for (j in i + 1 until teams.size) pairs.add(teams[i] to teams[j]) }
            val pick = dev.uem.em.core.Rng.of("qt-$id").shuffle(pairs.toMutableList()).take(per!!)
            var games = 0; var durSum = 0.0; var killsSum = 0.0; var roundsSum = 0.0
            val roles = LinkedHashMap<String, DoubleArray>() // k, d, a, lines, teamKillsOthers
            // stat sums by role and win (0 lose, 1 win): sum, sumSq of per-unit values, units
            val sums = HashMap<String, Array<DoubleArray>>()
            for ((k, ab) in pick.withIndex()) {
                val (a, b) = ab
                val la = w.teams[a].lineup.takeIf { l -> l.isNotEmpty() && l.all { it >= 0 } } ?: Lineups.auto(w, w.teams[a])
                val lb = w.teams[b].lineup.takeIf { l -> l.isNotEmpty() && l.all { it >= 0 } } ?: Lineups.auto(w, w.teams[b])
                val f = dev.uem.em.model.Fixture(700_000 + k, comps.first().id, 0, id, w.day + 30, a, b, 3)
                val o = SeriesSim.run(w, f, arrayOf(la, lb), quick = false)
                for (g in o.record.games) {
                    games++; durSum += g.duration; roundsSum += g.score.sum()
                    val teamK = DoubleArray(2); for (l in g.lines) if (ki >= 0) teamK[l.team] += l.s[ki]
                    killsSum += teamK.sum()
                    val units = if (t.isMoba) g.duration / 60.0 else g.score.sum().toDouble()
                    for (l in g.lines) {
                        val r = roles.getOrPut(l.roleId) { DoubleArray(6) }
                        r[0] += l.s.getOrElse(ki) { 0.0 }; r[1] += l.s.getOrElse(di) { 0.0 }; r[2] += l.s.getOrElse(ai) { 0.0 }; r[3]++; r[4] += teamK[l.team] - l.s.getOrElse(ki) { 0.0 }; r[5] += l.rating
                        val win = if (l.team == g.winner) 1 else 0
                        val arr = sums.getOrPut(l.roleId) { Array(keys.size * 2) { DoubleArray(3) } }
                        for (i in keys.indices) { val v = l.s.getOrElse(i) { 0.0 } / units; val c = arr[i * 2 + win]; c[0] += v; c[1] += v * v; c[2]++ }
                    }
                }
            }
            val totalK = roles.values.sumOf { it[0] }; val totalD = roles.values.sumOf { it[1] }
            fun f3(x: Double) = "%.4f".format(java.util.Locale.ROOT, x)
            sb.appendLine("        \"$id\" to Table(len = ${f3(durSum / games)}, kills = ${f3(killsSum / games)}, rounds = ${f3(roundsSum / games)}, roles = mapOf(")
            for ((role, r) in roles) {
                val arr = sums[role]!!
                val stats = keys.indices.filter { it != ki && it != di && it != ai }.joinToString(", ") { i ->
                    val lo = arr[i * 2]; val hi = arr[i * 2 + 1]
                    fun mean(c: DoubleArray) = if (c[2] > 0) c[0] / c[2] else 0.0
                    fun cv(c: DoubleArray): Double { val m = mean(c); if (m <= 0) return 0.0; val v = c[1] / c[2] - m * m; return kotlin.math.sqrt(maxOf(0.0, v)) / m }
                    "\"${keys[i]}\" to Rate(${f3(mean(hi))}, ${f3(mean(lo))}, ${f3((cv(hi) + cv(lo)) / 2)})"
                }
                sb.appendLine("            \"$role\" to Role(killShare = ${f3(r[0] / totalK * roles.size / 1.0 / roles.size)}, deathShare = ${f3(r[1] / totalD)}, assist = ${f3(r[2] / maxOf(1.0, r[4]))}, stats = mapOf($stats)),")
            }
            sb.appendLine("        )),")
        }
        sb.appendLine("    )")
        java.io.File("build/quick-tables.kt").writeText(sb.toString())
        println(sb)
    }
}
