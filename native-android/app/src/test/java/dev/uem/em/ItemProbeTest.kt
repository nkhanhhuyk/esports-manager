package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.model.CompTier
import dev.uem.em.sim.Lineups
import dev.uem.em.sim.SeriesSim
import dev.uem.em.titles.Catalogue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * Probe (UEM_ITEMPROBE=1): how many heroes finish a full-engine game with no item, or with one, by position, and
 * how many of those never died (a hero only shops in base: after a death or a recall). Writes build/itemprobe.txt.
 */
class ItemProbeTest {
    @Test
    fun emptyInventories() {
        assumeTrue(System.getenv("UEM_ITEMPROBE") != null)
        TestData.init(); BoxStore.clear()
        val per = System.getenv("UEM_ITEMPROBE")?.toIntOrNull()?.takeIf { it > 1 } ?: 40
        val w = WorldGen.create(TestData.source, "itemprobe", "I", Dates.day(2026, 11, 21))
        val out = StringBuilder()
        for (id in w.titles) {
            val t = Catalogue.get(id)
            if (!t.isMoba) continue
            val di = t.stats.indexOfFirst { it.key == "d" }
            val gi = t.stats.indexOfFirst { it.key == "gold" }
            val comps = w.comps.filter { it.season == w.season && it.titleId == id && it.tier == CompTier.LEAGUE && it.split > 0 }
            val pairs = ArrayList<Pair<Int, Int>>()
            for (c in comps) { val teams = w.leagues[c.leagueId].teamIds.filter { w.teams[it].active }; for (i in teams.indices) for (j in i + 1 until teams.size) pairs.add(teams[i] to teams[j]) }
            val pick = dev.uem.em.core.Rng.of("itemprobe-$id").shuffle(pairs.toMutableList()).take(per)
            val lines = LinkedHashMap<String, IntArray>() // role -> [lines, empty, one, emptyNoDeath, two-or-less]
            val gold0 = ArrayList<Int>(); var games = 0; var mins = 0.0
            for ((k, ab) in pick.withIndex()) {
                val (a, b) = ab
                val f = dev.uem.em.model.Fixture(700_000 + k, comps.first().id, 0, id, w.day + 30, a, b, 3)
                val o = SeriesSim.run(w, f, arrayOf(Lineups.auto(w, w.teams[a]), Lineups.auto(w, w.teams[b])), quick = false)
                for (g in o.record.games) {
                    games++; mins += g.duration / 60.0
                    for (l in g.lines) {
                        val c = lines.getOrPut(l.roleId) { IntArray(5) }
                        c[0]++
                        if (l.items.isEmpty()) { c[1]++; if (di >= 0 && l.s[di] == 0.0) c[3]++; if (gi >= 0) gold0.add(l.s[gi].toInt()) }
                        if (l.items.size == 1) c[2]++
                        if (l.items.size <= 2 && g.duration >= 15 * 60) c[4]++
                    }
                }
            }
            out.appendLine("$id: $games games, ${"%.1f".format(mins / maxOf(1, games))} min average; " + lines.entries.joinToString(" | ") { (r, c) ->
                "$r ${c[0]} lines: no item ${c[1]} (never died ${c[3]}), one item ${c[2]}, ≤2 items in 15+ min games ${c[4]}" })
            if (gold0.isNotEmpty()) out.appendLine("  gold of heroes with no item: " + gold0.sorted().joinToString(","))
        }
        println(out); java.io.File("build/itemprobe.txt").writeText(out.toString())
    }
}
