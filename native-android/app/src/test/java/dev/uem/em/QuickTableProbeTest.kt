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
 * other statistic per minute (MOBAs) or per round (shooters) for winners and losers. The MOBAs' first leagues only (since 30 Dec 2026: with the second
 * leagues in it, League of Legends had 24 kills a game instead of 28). Writes build/quick-tables.kt.
 */
class QuickTableProbeTest {
    /** Lines of [n] full-engine games where every position gets a random hero that can play it (MOBAs, Valorant). */
    private fun randomGames(w: dev.uem.em.model.World, t: dev.uem.em.titles.TitleDef, n: Int): List<PLine> {
        if (!t.isMoba && t.id != "valorant") return emptyList()
        val keys = t.stats.map { it.key }
        val ki = keys.indexOf("k"); val di = keys.indexOf("d"); val ai = keys.indexOf("a")
        val patch = dev.uem.em.sim.Patch.of(w, t)
        val teams = w.teams.filter { it.titleId == t.id && it.active && it.leagueId >= 0 && it.parentId < 0 && it.kind.isEmpty() }
            .sortedByDescending { it.elo }.take(16).filter { tm -> Lineups.auto(w, tm).let { l -> l.size == t.teamSize && l.all { it >= 0 } } }
        val out = ArrayList<PLine>()
        for (g in 0 until n) {
            val rng = dev.uem.em.core.Rng.of("qtr|${t.id}|$g")
            val a = teams[g % teams.size]; val b = teams[(g * 5 + 3) % teams.size].takeIf { it.id != a.id } ?: teams[(g + 1) % teams.size]
            val used = HashSet<String>()
            val mapId = if (t.isMoba) null else t.maps[g % t.maps.size].id
            val ctx = listOf(a, b).mapIndexed { side, team ->
                val lineup = Lineups.auto(w, team); val chars = HashMap<Int, String>()
                lineup.forEachIndexed { k, pid -> val opts = t.characters.filter { it.fits(t.lineupRoles[k]) && it.id !in used }; if (opts.isNotEmpty()) { val c = opts[rng.int(0, opts.size - 1)]; used.add(c.id); chars[pid] = c.id } }
                dev.uem.em.sim.TeamContexts.build(w, team, lineup, side, chars, mapId, 0.0, dev.uem.em.core.Rng.of("qtrc|${t.id}|$g|$side"))
            }
            val evals = arrayOf(dev.uem.em.sim.CompEval.NEUTRAL, dev.uem.em.sim.CompEval.NEUTRAL)
            val grng = dev.uem.em.core.Rng.of("qtrg|${t.id}|$g")
            val o = if (t.isMoba) dev.uem.em.sim.MobaEngine.simulate(t, ctx, evals, grng, patch, null, dev.uem.em.sim.MobaEngine.Opts(world = w))
                else dev.uem.em.sim.TacticalEngine.simulate(t, ctx, evals, g % 2, grng, patch, null, mapId, dev.uem.em.sim.TimeoutPlan(2), world = w)
            val units = if (t.isMoba) o.duration / 60.0 else o.score.sum().toDouble()
            for (l in o.book.lines) {
                val fam = dev.uem.em.titles.RoleMeta.playFamily(t.charIndex[l.charId], l.roleId)
                out.add(PLine(l.roleId, fam, if (l.team == o.winner) 1 else 0, DoubleArray(keys.size) { i -> l.s.getOrElse(i) { 0.0 } / (if (i == ki || i == di || i == ai) 1.0 else units) }))
            }
        }
        return out
    }

    class PLine(val role: String, val fam: String, val win: Int, val v: DoubleArray)

    @Test
    fun measureFullEngines() {
        val per = System.getenv("UEM_QTABLE")?.toIntOrNull()
        Assume.assumeTrue("opt-in", per != null)
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, "qtable", "Q", Dates.day(2026, 11, 21))
        val sb = StringBuilder()
        // UEM_TITLES=mlbb,lol...: only these games (their entries go in place of the old ones; the rest stay as they are).
        val only = System.getenv("UEM_TITLES")?.split(',')?.map { it.trim() }?.toSet()
        sb.appendLine("    // Measured from the full engines by QuickTableProbeTest (${per} series per game).")
        sb.appendLine("    val T: Map<String, Table> = mapOf(")
        for (id in w.titles) {
            if (only != null && id !in only) continue
            val t = Catalogue.get(id)
            val keys = t.stats.map { it.key }
            val ki = keys.indexOf("k"); val di = keys.indexOf("d"); val ai = keys.indexOf("a")
            val comps = w.comps.filter { it.season == w.season && it.titleId == id && it.tier == CompTier.LEAGUE && it.split > 0 && (w.leagues[it.leagueId].tier == 1 || !t.isMoba) }
            val pairs = ArrayList<Pair<Int, Int>>()
            for (c in comps) { val teams = w.leagues[c.leagueId].teamIds.filter { w.teams[it].active }; for (i in teams.indices) for (j in i + 1 until teams.size) pairs.add(teams[i] to teams[j]) }
            val pick = dev.uem.em.core.Rng.of("qt-$id").shuffle(pairs.toMutableList()).take(per!!)
            var games = 0; var durSum = 0.0; var killsSum = 0.0; var roundsSum = 0.0
            val roles = LinkedHashMap<String, DoubleArray>() // k, d, a, lines, teamKillsOthers
            // stat sums by role and win (0 lose, 1 win): sum, sumSq of per-unit values, units
            val sums = HashMap<String, Array<DoubleArray>>()
            // Every line with its hero's class family, for the class adjustments (kills, deaths, assists a game; the other
            // statistics per minute / round).
            val pls = ArrayList<PLine>()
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
                        val fam = dev.uem.em.titles.RoleMeta.playFamily(t.charIndex[l.charId], l.roleId)
                        pls.add(PLine(l.roleId, fam, win, DoubleArray(keys.size) { i -> l.s.getOrElse(i) { 0.0 } / (if (i == ki || i == di || i == ai) 1.0 else units) }))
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
            // Every position with every class it can play: games with a random hero for each position (on the full engine),
            // each class against what its position's usual classes do in those games ("position|class").
            val rnd = randomGames(w, t, per!! * 5)
            val natCount = HashMap<String, Int>(); for (l in pls) natCount.merge("${l.role}|${l.fam}", 1, Int::plus)
            val rMean = HashMap<String, DoubleArray>(); val rN = HashMap<String, Int>()
            for (l in rnd) { val key = "${l.role}|${l.fam}"; val m = rMean.getOrPut(key) { DoubleArray(keys.size) }; for (i in keys.indices) m[i] += l.v[i]; rN.merge(key, 1, Int::plus) }
            for ((key, m) in rMean) for (i in keys.indices) m[i] /= rN[key]!!
            val ratios = LinkedHashMap<String, DoubleArray>(); val roleExp = HashMap<String, DoubleArray>()
            for (role in t.lineup) {
                val usual = natCount.filterKeys { it.startsWith("$role|") && (rN[it] ?: 0) >= 15 }
                val tot = usual.values.sum().toDouble(); if (tot <= 0) continue
                val e = DoubleArray(keys.size); for ((key, c) in usual) for (i in keys.indices) e[i] += rMean[key]!![i] * c / tot
                roleExp[role] = e
                for ((key, m) in rMean) if (key.startsWith("$role|") && rN[key]!! >= 20 && !key.endsWith("|other")) ratios[key] = DoubleArray(keys.size) { i -> if (e[i] > 1e-9) m[i] / e[i] else 1.0 }
            }
            sb.appendLine("        ), cls = mapOf(")
            for ((key, rv) in ratios.entries.sortedBy { it.key }) {
                fun r(i: Int) = if (i < 0) 1.0 else rv[i].coerceIn(0.1, 4.0)
                val stats = keys.indices.filter { it != ki && it != di && it != ai }.joinToString(", ") { i -> "\"${keys[i]}\" to ${"%.3f".format(java.util.Locale.ROOT, r(i))}" }
                // A kill multiplier set by hand (QuickTables.HAND_K) is written as a reference to it, not measured over.
                val kStr = if (dev.uem.em.sim.QuickTables.HAND_K.containsKey("$id|$key")) "HAND_K.getValue(\"$id|$key\")" else "%.3f".format(java.util.Locale.ROOT, r(ki))
                sb.appendLine("            \"$key\" to Cls(k = $kStr, d = ${"%.3f".format(java.util.Locale.ROOT, r(di))}, a = ${"%.3f".format(java.util.Locale.ROOT, r(ai))}, stats = mapOf($stats)), // ${rN[key]} random-hero lines")
            }
            // Each class over every position it played in those games (for a position and class too rare to measure).
            val pooled = LinkedHashMap<String, Array<DoubleArray>>() // actual, expected
            for (l in rnd) {
                if (l.fam == "other") continue
                val e = roleExp[l.role] ?: continue
                val p = pooled.getOrPut(l.fam) { arrayOf(DoubleArray(keys.size), DoubleArray(keys.size), DoubleArray(1)) }
                for (i in keys.indices) { p[0][i] += l.v[i]; p[1][i] += e[i] }; p[2][0]++
            }
            for ((fam, p) in pooled.entries.sortedBy { it.key }) {
                if (p[2][0] < 30) continue
                fun r(i: Int) = if (i < 0 || p[1][i] <= 1e-9) 1.0 else (p[0][i] / p[1][i]).coerceIn(0.1, 4.0)
                val stats = keys.indices.filter { it != ki && it != di && it != ai }.joinToString(", ") { i -> "\"${keys[i]}\" to ${"%.3f".format(java.util.Locale.ROOT, r(i))}" }
                sb.appendLine("            \"$fam\" to Cls(k = ${"%.3f".format(java.util.Locale.ROOT, r(ki))}, d = ${"%.3f".format(java.util.Locale.ROOT, r(di))}, a = ${"%.3f".format(java.util.Locale.ROOT, r(ai))}, stats = mapOf($stats)), // ${p[2][0].toInt()} random-hero lines, all positions")
            }
            sb.appendLine("        )),")
        }
        sb.appendLine("    )")
        java.io.File("build/quick-tables.kt").writeText(sb.toString())
        println(sb)
    }
}
