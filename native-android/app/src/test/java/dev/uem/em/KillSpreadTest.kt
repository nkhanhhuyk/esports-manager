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

/**
 * How kills spread over a team, on the full engines and the quick model: each position's share of its team's kills,
 * the share of the team's top killer, how often one player takes 60% or more of a team's kills (in games of 8+ team
 * kills), and the biggest single-game hauls. Carries get the most, never nearly all (pro play: the carry ~30-35%).
 * build/kill-spread.txt. Tuning: UEM_CREDIT="lol=1.0" (shared between damage dealers), UEM_GIVE="lol=3" (tanks and
 * supports to damage dealers), UEM_SKILL as in QuickCalibrationTest.
 */
class KillSpreadTest {
    @Test
    fun killsSpreadOverTheTeam() {
        TestData.init(); BoxStore.clear()
        System.getenv("UEM_CREDIT")?.split(',')?.forEach { kv -> val (k, v) = kv.split('='); dev.uem.em.sim.MobaEngine.CREDIT[k] = v.toFloat() }
        System.getenv("UEM_GIVE")?.split(',')?.forEach { kv -> val (k, v) = kv.split('='); dev.uem.em.sim.MobaEngine.GIVE[k] = v.toFloat() }
        System.getenv("UEM_SKILL")?.split(',')?.forEach { kv -> val (k, v) = kv.split('='); if (k in setOf("valorant", "cs2")) dev.uem.em.sim.SHOOTER_SKILL[k] = v.toFloat() else dev.uem.em.sim.MobaEngine.SKILL[k] = v.toFloat() }
        val only = System.getenv("UEM_TITLES")?.split(',')?.toSet()
        val per = System.getenv("UEM_SPREAD")?.toIntOrNull() ?: 60
        val w = WorldGen.create(TestData.source, "killspread", "K", Dates.day(2026, 11, 21))
        val out = StringBuilder(); val bad = ArrayList<String>()
        for (id in w.titles) {
            if (only != null && id !in only) continue
            val t = Catalogue.get(id)
            if (!t.isMoba) continue
            val ki = t.stats.indexOfFirst { it.key == "k" }
            val comps = w.comps.filter { it.season == w.season && it.titleId == id && it.tier == CompTier.LEAGUE && it.split > 0 }
            val pairs = ArrayList<Pair<Int, Int>>()
            for (c in comps) { val teams = w.leagues[c.leagueId].teamIds.filter { w.teams[it].active }; for (i in teams.indices) for (j in i + 1 until teams.size) pairs.add(teams[i] to teams[j]) }
            val pick = dev.uem.em.core.Rng.of("spread-$id").shuffle(pairs.toMutableList()).take(per)
            for (quick in listOf(false, true)) {
                val roleK = LinkedHashMap<String, Double>(); var teamK = 0.0; var topShare = 0.0; var teamGames = 0; var hogs = 0; var big = 0
                val hauls = ArrayList<Double>()
                for ((k, ab) in pick.withIndex()) {
                    val (a, b) = ab
                    val la = w.teams[a].lineup.takeIf { l -> l.isNotEmpty() && l.all { it >= 0 } } ?: Lineups.auto(w, w.teams[a])
                    val lb = w.teams[b].lineup.takeIf { l -> l.isNotEmpty() && l.all { it >= 0 } } ?: Lineups.auto(w, w.teams[b])
                    val f = dev.uem.em.model.Fixture(600_000 + k * 2 + (if (quick) 1 else 0), comps.first().id, 0, id, w.day + 30, a, b, 3)
                    val o = SeriesSim.run(w, f, arrayOf(la, lb), quick = quick)
                    for (g in o.record.games) for (side in 0..1) {
                        val ls = g.lines.filter { it.team == side }
                        val tk = ls.sumOf { it.s[ki] }
                        for (l in ls) roleK.merge(l.roleId, l.s[ki], Double::plus)
                        teamK += tk
                        hauls.add(ls.maxOf { it.s[ki] })
                        if (tk >= 8) { big++; val top = ls.maxOf { it.s[ki] }; topShare += top / tk; teamGames++; if (top / tk >= 0.6) hogs++ }
                    }
                }
                hauls.sort()
                val shares = roleK.entries.joinToString("  ") { "${it.key} ${"%.0f".format(100 * it.value / teamK)}%" }
                val top = if (teamGames > 0) 100 * topShare / teamGames else 0.0
                val hog = if (big > 0) 100.0 * hogs / big else 0.0
                out.appendLine("$id ${if (quick) "quick" else "full "}: $shares | top killer ${"%.0f".format(top)}% of team kills, one player ≥60% in ${"%.0f".format(hog)}% of games, hauls p50 ${hauls[hauls.size / 2].toInt()} p95 ${hauls[(hauls.size * 95) / 100].toInt()} max ${hauls.last().toInt()}")
                val maxShare = roleK.values.maxOf { it } / teamK
                if (maxShare > 0.38) bad.add("$id ${if (quick) "quick" else "full"}: one position takes ${"%.0f".format(100 * maxShare)}% of the kills")
                if (hog > 12) bad.add("$id ${if (quick) "quick" else "full"}: one player took 60%+ of the team's kills in ${"%.0f".format(hog)}% of games")
            }
        }
        println(out); java.io.File("build/kill-spread.txt").writeText(out.toString())
        assertTrue(bad.joinToString("\n"), System.getenv("UEM_SPREAD_NOASSERT") != null || bad.isEmpty())
    }
}
