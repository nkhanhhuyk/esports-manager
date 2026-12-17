package dev.uem.em

import dev.uem.em.core.Rng
import dev.uem.em.sim.CompEval
import dev.uem.em.sim.Lineups
import dev.uem.em.sim.MobaEngine
import dev.uem.em.sim.Patch
import dev.uem.em.sim.TeamContexts
import dev.uem.em.titles.Catalogue
import org.junit.Test
import kotlin.math.max

/**
 * Tuning aid (UEM_FARM=1, UEM_FARM_N games per game title, default 80): creep score and gold a minute and deaths of the
 * winners against the losers, by position, on the full MOBA engines, and how often the stronger side wins; then the
 * team creep score gap by how one-sided the games were ([closeness]). build/farm-diag.txt. UEM_FARM_TITLES picks the games.
 */
class FarmDiagTest {
    @Test
    fun farm() {
        if (System.getenv("UEM_FARM") == null) return
        val w = MobaBalanceTest.world()
        val n = System.getenv("UEM_FARM_N")?.toIntOrNull() ?: 80
        val sb = StringBuilder()
        // UEM_FARM_TOWERS=0,0.04,0.08: the same games with each tower weight (MobaEngine.MAP_TOWER) in turn.
        val towers = System.getenv("UEM_FARM_TOWERS")?.split(',')?.mapNotNull { it.trim().toFloatOrNull() } ?: listOf(MobaEngine.MAP_TOWER)
        val keep = MobaEngine.MAP_TOWER
        for (tower in towers) { MobaEngine.MAP_TOWER = tower; if (towers.size > 1) sb.appendLine("=== tower weight $tower")
        for (id in System.getenv("UEM_FARM_TITLES")?.split(',') ?: listOf("mlbb", "hok", "wildrift", "lol", "dota2")) {
            if (id !in w.titles) continue
            val t = Catalogue.get(id)
            val cs = t.statIndex["cs"]!!; val gold = t.statIndex["gold"]!!; val d = t.statIndex["d"]!!; val k = t.statIndex["k"]!!
            val teams = w.teams.filter { it.titleId == id && it.active && it.leagueId >= 0 && it.parentId < 0 && it.kind.isEmpty() }
                .sortedByDescending { it.elo }.take(16).filter { tm -> Lineups.auto(w, tm).let { l -> l.size == t.teamSize && l.all { it >= 0 } } }
            // [win/lose][role] -> cs, gold, deaths, minutes
            val agg = Array(2) { HashMap<String, DoubleArray>() }
            var mins = 0.0; var favWins = 0
            val src = Array(2) { DoubleArray(16) }
            // Per game: the winners' gold lead at the end, their creep score and gold, the losers', the length.
            val games = ArrayList<DoubleArray>()
            // Per game: the farm sources of the winners (0-15) and losers (16-31), for the split by closeness.
            val perGame = ArrayList<Pair<Double, DoubleArray>>()
            for (g in 0 until n) {
                val a = teams[g % teams.size]; val b = teams[(g * 7 + 3) % teams.size].takeIf { it.id != a.id } ?: teams[(g + 1) % teams.size]
                val rng = Rng.of("farm|$id|$g")
                val used = HashSet<String>()
                val ctxs = listOf(a, b).mapIndexed { side, tm ->
                    val lineup = Lineups.auto(w, tm); val chars = HashMap<Int, String>()
                    lineup.forEachIndexed { k, pid -> val opts = t.characters.filter { it.fits(t.lineupRoles[k]) && it.id !in used }; if (opts.isNotEmpty()) { val c = opts[rng.int(0, opts.size - 1)]; used.add(c.id); chars[pid] = c.id } }
                    TeamContexts.build(w, tm, lineup, side, chars, null, 0.0, rng)
                }
                val acc = DoubleArray(32); MobaEngine.farmAcc = acc
                val o = MobaEngine.simulate(t, ctxs, arrayOf(CompEval.NEUTRAL, CompEval.NEUTRAL), rng, Patch.of(w, t), null, MobaEngine.Opts(world = w))
                MobaEngine.farmAcc = null
                for (side in 0..1) for (k in 0 until 16) src[if (side == o.winner) 0 else 1][k] += acc[side * 16 + k]
                val m = o.duration / 60.0; mins += m
                if ((o.winner == 0) == (Lineups.strength(w, a) >= Lineups.strength(w, b))) favWins++
                val tot = DoubleArray(6)
                for (l in o.book.lines) {
                    val wl = if (l.team == o.winner) 0 else 1
                    val v = agg[wl].getOrPut(l.roleId) { DoubleArray(4) }
                    v[0] += l.s[cs]; v[1] += l.s[gold]; v[2] += l.s[d]; v[3] += m
                    tot[wl * 2] += l.s[cs]; tot[wl * 2 + 1] += l.s[gold]; tot[4 + wl] += l.s[k]
                }
                games += doubleArrayOf(tot[1] / max(1.0, tot[3]) - 1, tot[0], tot[1], tot[2], tot[3], m, tot[4] / max(1.0, tot[4] + tot[5]))
                perGame += (tot[1] / max(1.0, tot[3]) - 1) to DoubleArray(32) { k -> acc[(if (k < 16) o.winner else 1 - o.winner) * 16 + k % 16] }
            }
            sb.appendLine("${t.short}: $n games, %.1f min, stronger side wins %d%%".format(mins / n, 100 * favWins / n))
            for (role in t.lineup) {
                val wv = agg[0][role] ?: continue; val lv = agg[1][role] ?: continue
                sb.appendLine("  %-8s cs/min win %.2f lose %.2f   gold/min win %.0f lose %.0f   deaths win %.2f lose %.2f".format(
                    role, wv[0] / wv[3], lv[0] / lv[3], wv[1] / wv[3], lv[1] / lv[3], wv[2] / (wv[3] / (mins / n)), lv[2] / (lv[3] / (mins / n))))
            }
            for ((i, nm) in listOf("win ", "lose").withIndex()) { val v = src[i]; sb.appendLine("  %s per game: lane cs by clash %.0f, by clear in own half %.0f, in enemy half %.0f (minions that died beside a farmer %.0f; last hits given up to map control %.0f; under the own tower %.0f); camps own %.0f enemy %.0f; plan secs farm %.0f group %.0f objective %.0f defend %.0f; own minions lost to towers %.0f; catching secs %.0f; jungler secs in jungle %.0f, at a camp %.0f".format(nm, v[0] / n, v[1] / n, v[2] / n, v[13] / n, v[14] / n, v[15] / n, v[3] / n, v[4] / n, v[6] / n, v[7] / n, v[8] / n, v[9] / n, v[11] / n, v[12] / n, v[5] / n, v[10] / n)) }
            val tw = t.lineup.sumOf { agg[0][it]?.get(0) ?: 0.0 } / mins; val tl = t.lineup.sumOf { agg[1][it]?.get(0) ?: 0.0 } / mins
            val dw = t.lineup.sumOf { agg[0][it]?.get(2) ?: 0.0 }; val dl = t.lineup.sumOf { agg[1][it]?.get(2) ?: 0.0 }
            sb.appendLine("  team cs/min win %.2f lose %.2f (%+.0f%%); winners' deaths / losers' %.2f".format(tw, tl, 100 * (tw / tl - 1), dw / max(1.0, dl)))
            sb.append(closeness(games))
            // Where the farm came from in the closest and the most one-sided thirds.
            val sorted = perGame.sortedBy { it.first }; val third = sorted.size / 3
            for ((nm, part) in listOf("closest third" to sorted.take(third), "most one-sided third" to sorted.takeLast(third))) {
                val v = DoubleArray(32); for ((_, a) in part) for (k in 0 until 32) v[k] += a[k] / part.size
                for ((i, who) in listOf("win ", "lose").withIndex()) { val o = i * 16
                    sb.appendLine("    %-20s %s: clash %.0f, own half %.0f, enemy half %.0f, under own tower %.0f; plan secs farm %.0f group %.0f objective %.0f defend %.0f; catching %.0f; own minions lost to towers %.0f; camps %.0f+%.0f".format(
                        nm, who, v[o], v[o + 1], v[o + 2], v[o + 15], v[o + 6], v[o + 7], v[o + 8], v[o + 9], v[o + 12], v[o + 11], v[o + 3], v[o + 4])) }
            }
        }
        java.io.File("build/farm-diag.txt").writeText(sb.toString())
        }
        MobaEngine.MAP_TOWER = keep
        println(sb); java.io.File("build/farm-diag.txt").writeText(sb.toString())
    }

    companion object {
        /**
         * The farm gap by how one-sided the games were: games sorted by the winners' gold lead at the end (gold of the
         * winning team over the losing team's), in thirds and in fixed bands; for each, the winners' creep score over the
         * losers' (team totals) and the gold lead; then the same by the winners' share of the kills (the quick model's
         * measure of a one-sided game). Rows: [gold lead, cs win, gold win, cs lose, gold lose, minutes, kill share].
         */
        fun closeness(games: List<DoubleArray>): String {
            val sb = StringBuilder()
            fun row(name: String, g: List<DoubleArray>) {
                if (g.isEmpty()) { sb.appendLine("    %-22s no games".format(name)); return }
                val csW = g.sumOf { it[1] }; val csL = g.sumOf { it[3] }; val gW = g.sumOf { it[2] }; val gL = g.sumOf { it[4] }
                val m = g.sumOf { it[5] } / g.size
                // Games in which the losers had more creep score than the winners.
                val behind = g.count { it[3] > it[1] }
                sb.appendLine("    %-22s %3d games, %4.1f min: gold %+4.0f%%, creep score %+4.0f%% (losers ahead in %d%%)".format(
                    name, g.size, m, 100 * (gW / gL - 1), 100 * (csW / max(1.0, csL) - 1), 100 * behind / g.size))
            }
            val s = games.sortedBy { it[0] }
            val third = s.size / 3
            sb.appendLine("  by the winners' gold lead at the end:")
            row("closest third", s.take(third)); row("middle third", s.subList(third, s.size - third)); row("most one-sided third", s.takeLast(third))
            row("lead under 10%", s.filter { it[0] < 0.10 }); row("lead 10-25%", s.filter { it[0] >= 0.10 && it[0] < 0.25 }); row("lead 25% or more", s.filter { it[0] >= 0.25 })
            if (games.all { it.size > 6 }) {
                val ks = games.sortedBy { it[6] }
                sb.appendLine("  by the winners' share of the kills (average %.2f):".format(games.sumOf { it[6] } / games.size))
                for ((nm, lo, hi) in listOf(Triple("share under 0.55", 0.0, 0.55), Triple("share 0.55-0.65", 0.55, 0.65), Triple("share 0.65-0.75", 0.65, 0.75), Triple("share 0.75 or more", 0.75, 2.0)))
                    row(nm, ks.filter { it[6] >= lo && it[6] < hi })
            }
            return sb.toString()
        }

        /** The winners' creep score over the losers' (team totals, less one) in the closest, middle and most one-sided thirds of [games] by gold lead. */
        fun thirds(games: List<DoubleArray>): DoubleArray {
            val s = games.sortedBy { it[0] }; val third = s.size / 3
            fun gap(g: List<DoubleArray>) = g.sumOf { it[1] } / max(1.0, g.sumOf { it[3] }) - 1
            return doubleArrayOf(gap(s.take(third)), gap(s.subList(third, s.size - third)), gap(s.takeLast(third)))
        }
    }
}
