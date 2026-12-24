package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.model.CompTier
import dev.uem.em.sim.Lineups
import dev.uem.em.sim.SeriesSim
import dev.uem.em.titles.Catalogue
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Box scores of the quick model against the full engines: the same series both ways, every statistic's average per
 * player and game (and by position: kills, deaths, assists, rating), game length and the rating spread. The quick
 * model is tuned so its box scores look like the full engines' (build/quick-boxscores.txt).
 */
class QuickBoxScoreTest {
    class Acc(n: Int) { val sum = DoubleArray(n); var lines = 0; var games = 0; var dur = 0.0; var rSum = 0.0; var rSq = 0.0
        val byRole = HashMap<String, DoubleArray>() // k, d, a, rating, lines
        var rounds = 0.0 }

    @Test
    fun quickBoxScoresLookLikeTheFullEngines() {
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, "boxcal", "B", Dates.day(2026, 11, 21))
        val per = System.getenv("UEM_BOX")?.toIntOrNull() ?: 120
        val only = System.getenv("UEM_TITLES")?.split(',')?.toSet()
        val out = StringBuilder()
        val bad = ArrayList<String>()
        for (id in w.titles) {
            if (only != null && id !in only) continue
            val t = Catalogue.get(id)
            val keys = t.stats.map { it.key }
            val ki = keys.indexOf("k"); val di = keys.indexOf("d"); val ai = keys.indexOf("a")
            val comps = w.comps.filter { it.season == w.season && it.titleId == id && it.tier == CompTier.LEAGUE && it.split > 0 }
            val pairs = ArrayList<Pair<Int, Int>>()
            for (c in comps) { val teams = w.leagues[c.leagueId].teamIds.filter { w.teams[it].active }; for (i in teams.indices) for (j in i + 1 until teams.size) pairs.add(teams[i] to teams[j]) }
            // The farm by how one-sided a game was needs more games than the averages do (the closest third of 280 games said
            // +5% one time and +9% the next, of 1,100 games +7% both times): the quick model alone plays more series for it.
            val pick = dev.uem.em.core.Rng.of("box-$id").shuffle(pairs.toMutableList()).take(if (t.isMoba) per * 5 else per)
            val acc = arrayOf(Acc(keys.size), Acc(keys.size))
            // Per game, both ways: the winners' gold lead, both teams' creep score and gold, minutes, winners' kill share
            // (FarmDiagTest.closeness), for the farm by how one-sided the game was.
            val farm = arrayOf(ArrayList<DoubleArray>(), ArrayList<DoubleArray>())
            val csI = keys.indexOf("cs"); val goldI = keys.indexOf("gold")
            for ((k, ab) in pick.withIndex()) {
                val (a, b) = ab
                val la = w.teams[a].lineup.takeIf { l -> l.isNotEmpty() && l.all { it >= 0 } } ?: Lineups.auto(w, w.teams[a])
                val lb = w.teams[b].lineup.takeIf { l -> l.isNotEmpty() && l.all { it >= 0 } } ?: Lineups.auto(w, w.teams[b])
                for (q in (if (k < per) 0 else 1)..1) {
                    val f = dev.uem.em.model.Fixture(800_000 + k * 2 + q, comps.first().id, 0, id, w.day + 30, a, b, 3)
                    val o = SeriesSim.run(w, f, arrayOf(la, lb), quick = q == 1)
                    val A = acc[q]
                    for (g in o.record.games) {
                        if (t.isMoba && csI >= 0 && goldI >= 0 && ki >= 0) {
                            val tot = DoubleArray(6) // cs, gold of the winners; cs, gold of the losers; kills of each
                            for (l in g.lines) { val o2 = if (l.team == g.winner) 0 else 2; tot[o2] += l.s[csI]; tot[o2 + 1] += l.s[goldI]; tot[4 + o2 / 2] += l.s[ki] }
                            farm[q] += doubleArrayOf(tot[1] / maxOf(1.0, tot[3]) - 1, tot[0], tot[1], tot[2], tot[3], g.duration / 60.0, tot[4] / maxOf(1.0, tot[4] + tot[5]))
                        }
                        if (k >= per) continue
                        A.games++; A.dur += g.duration; A.rounds += g.score.sum()
                        for (l in g.lines) {
                            A.lines++
                            for (i in keys.indices) A.sum[i] += l.s.getOrElse(i) { 0.0 }
                            A.rSum += l.rating; A.rSq += l.rating * l.rating
                            val r = A.byRole.getOrPut(l.roleId) { DoubleArray(5) }
                            if (ki >= 0) r[0] += l.s[ki]; if (di >= 0) r[1] += l.s[di]; if (ai >= 0) r[2] += l.s[ai]; r[3] += l.rating; r[4]++
                        }
                    }
                }
            }
            val (F, Q) = acc[0] to acc[1]
            fun m(x: Acc, i: Int) = x.sum[i] / maxOf(1, x.lines)
            fun sd(x: Acc) = sqrt(maxOf(0.0, x.rSq / x.lines - (x.rSum / x.lines) * (x.rSum / x.lines)))
            out.appendLine("$id (${F.games} full / ${Q.games} quick games): length ${"%.1f".format(F.dur / F.games / 60)} vs ${"%.1f".format(Q.dur / Q.games / 60)} min" +
                (if (!t.isMoba) "; rounds ${"%.1f".format(F.rounds / F.games)} vs ${"%.1f".format(Q.rounds / Q.games)}" else "") +
                "; rating ${"%.2f".format(F.rSum / F.lines)}±${"%.2f".format(sd(F))} vs ${"%.2f".format(Q.rSum / Q.lines)}±${"%.2f".format(sd(Q))}")
            out.appendLine("   per player-game: " + keys.indices.joinToString(" | ") { i -> "${keys[i]} ${fmt(m(F, i))} vs ${fmt(m(Q, i))}" })
            for ((role, r) in F.byRole) {
                val qr = Q.byRole[role] ?: continue
                out.appendLine("   $role: K ${fmt(r[0] / r[4])}/${fmt(qr[0] / qr[4])}  D ${fmt(r[1] / r[4])}/${fmt(qr[1] / qr[4])}  A ${fmt(r[2] / r[4])}/${fmt(qr[2] / qr[4])}  rating ${"%.2f".format(r[3] / r[4])}/${"%.2f".format(qr[3] / qr[4])}")
            }
            // Within 25% on every statistic that matters (kills, deaths, assists, rating, length) — the box scores look alike.
            for (key in listOf("k", "d", "a")) { val i = keys.indexOf(key); if (i >= 0 && m(F, i) > 0.5 && abs(m(Q, i) / m(F, i) - 1) > 0.25) bad.add("$id $key ${fmt(m(F, i))} full vs ${fmt(m(Q, i))} quick") }
            if (abs((Q.dur / Q.games) / (F.dur / F.games) - 1) > 0.25) bad.add("$id length")
            if (abs(Q.rSum / Q.lines - F.rSum / F.lines) > 0.15) bad.add("$id rating")
            // The farm follows the game in the quick model too (December 2026): winners of one-sided games far ahead in
            // creep score, close games about even (FightOutcomeTest checks the full engines the same way).
            if (farm[1].size >= 30) {
                out.appendLine("   farm by how one-sided the game was, full engine:"); out.append(FarmDiagTest.closeness(farm[0]))
                out.appendLine("   quick model:"); out.append(FarmDiagTest.closeness(farm[1]))
                val th = FarmDiagTest.thirds(farm[1])
                if (th[2] < 0.10) bad.add("$id quick: winners of the most one-sided games barely out-farm the losers (%+.0f%%)".format(100 * th[2]))
                if (th[1] < 0.0) bad.add("$id quick: losers out-farm the winners in the middle third (%+.0f%%)".format(100 * th[1]))
                if (th[0] > 0.08) bad.add("$id quick: too much farm separation in close games (%+.0f%%)".format(100 * th[0]))
                if (th[0] < -0.15) bad.add("$id quick: losers of close games out-farm the winners by far (%+.0f%%)".format(100 * th[0]))
            }
        }
        println(out)
        java.io.File("build/quick-boxscores.txt").writeText(out.toString())
        assertTrue(bad.joinToString("\n"), System.getenv("UEM_BOX_NOASSERT") != null || bad.isEmpty())
    }

    private fun fmt(x: Double) = if (x >= 100) "%.0f".format(x) else "%.2f".format(x)
}
