package dev.uem.em

import dev.uem.em.core.Rng
import dev.uem.em.sim.CompEval
import dev.uem.em.sim.Lineups
import dev.uem.em.sim.MobaEngine
import dev.uem.em.sim.Patch
import dev.uem.em.sim.TeamContexts
import dev.uem.em.titles.Catalogue
import org.junit.Test

/**
 * Tuning aid (UEM_FARM=1, UEM_FARM_N games per game title, default 80): creep score and gold a minute and deaths of the
 * winners against the losers, by position, on the full MOBA engines, and how often the stronger side wins.
 * build/farm-diag.txt. (In MLBB, HoK and Wild Rift the losers show more creep score a minute: see QA_RESULTS known issues.) UEM_FARM_TITLES picks the games.
 */
class FarmDiagTest {
    @Test
    fun farm() {
        if (System.getenv("UEM_FARM") == null) return
        val w = MobaBalanceTest.world()
        val n = System.getenv("UEM_FARM_N")?.toIntOrNull() ?: 80
        val sb = StringBuilder()
        for (id in System.getenv("UEM_FARM_TITLES")?.split(',') ?: listOf("mlbb", "hok", "wildrift", "lol", "dota2")) {
            if (id !in w.titles) continue
            val t = Catalogue.get(id)
            val cs = t.statIndex["cs"]!!; val gold = t.statIndex["gold"]!!; val d = t.statIndex["d"]!!
            val teams = w.teams.filter { it.titleId == id && it.active && it.leagueId >= 0 && it.parentId < 0 && it.kind.isEmpty() }
                .sortedByDescending { it.elo }.take(16).filter { tm -> Lineups.auto(w, tm).let { l -> l.size == t.teamSize && l.all { it >= 0 } } }
            // [win/lose][role] -> cs, gold, deaths, minutes
            val agg = Array(2) { HashMap<String, DoubleArray>() }
            var mins = 0.0; var favWins = 0
            val src = Array(2) { DoubleArray(16) }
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
                for (l in o.book.lines) {
                    val wl = if (l.team == o.winner) 0 else 1
                    val v = agg[wl].getOrPut(l.roleId) { DoubleArray(4) }
                    v[0] += l.s[cs]; v[1] += l.s[gold]; v[2] += l.s[d]; v[3] += m
                }
            }
            sb.appendLine("${t.short}: $n games, %.1f min, stronger side wins %d%%".format(mins / n, 100 * favWins / n))
            for (role in t.lineup) {
                val wv = agg[0][role] ?: continue; val lv = agg[1][role] ?: continue
                sb.appendLine("  %-8s cs/min win %.2f lose %.2f   gold/min win %.0f lose %.0f   deaths win %.2f lose %.2f".format(
                    role, wv[0] / wv[3], lv[0] / lv[3], wv[1] / wv[3], lv[1] / lv[3], wv[2] / (wv[3] / (mins / n)), lv[2] / (lv[3] / (mins / n))))
            }
            for ((i, nm) in listOf("win ", "lose").withIndex()) { val v = src[i]; sb.appendLine("  %s per game: lane cs by clash %.0f, by clear in own half %.0f, in enemy half %.0f (minions that died beside a farmer %.0f); camps own %.0f enemy %.0f; plan secs farm %.0f group %.0f objective %.0f defend %.0f; own minions lost to towers %.0f; catching secs %.0f; jungler secs in jungle %.0f, at a camp %.0f".format(nm, v[0] / n, v[1] / n, v[2] / n, v[13] / n, v[3] / n, v[4] / n, v[6] / n, v[7] / n, v[8] / n, v[9] / n, v[11] / n, v[12] / n, v[5] / n, v[10] / n)) }
            val tw = t.lineup.sumOf { agg[0][it]?.get(0) ?: 0.0 } / mins; val tl = t.lineup.sumOf { agg[1][it]?.get(0) ?: 0.0 } / mins
            sb.appendLine("  team cs/min win %.2f lose %.2f (%+.0f%%)".format(tw, tl, 100 * (tw / tl - 1)))
        }
        println(sb); java.io.File("build/farm-diag.txt").writeText(sb.toString())
    }
}
