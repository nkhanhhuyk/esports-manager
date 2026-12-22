package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.persist.SaveStore
import org.junit.Test
import java.io.File

/**
 * What a world costs (UEM_COST=1, UEM_COST_TITLES=lol,…; all games by default): players, clubs, matches, the time of a
 * season on the fast model, the live heap and the size of the save, at the start and after every season
 * (UEM_COST_SEASONS, 1).
 */
class WorldCostProbe {
    private fun live(): Double { repeat(3) { System.gc(); Thread.sleep(80) }; val rt = Runtime.getRuntime(); return (rt.totalMemory() - rt.freeMemory()) / 1048576.0 }

    @Test
    fun cost() {
        if (System.getenv("UEM_COST") == null) return
        TestData.init(); BoxStore.clear()
        val titles = System.getenv("UEM_COST_TITLES")?.split(',') ?: listOf("lol", "valorant", "mlbb", "hok", "wildrift", "cs2", "dota2")
        val seasons = (System.getenv("UEM_COST_SEASONS") ?: "1").toInt()
        val h0 = live()
        val t0 = System.nanoTime()
        val w = WorldGen.create(TestData.source, "cost", "C", Dates.day(2026, 11, 21), titles = titles)
        w.simDetail = "fast"
        fun line(label: String, secs: Double) {
            val dir = File("build/cost-save"); dir.deleteRecursively(); dir.mkdirs()
            SaveStore(dir).save("cost", w, "cost")
            val size = dir.walkTopDown().filter { it.isFile }.sumOf { it.length() } / 1024
            dir.deleteRecursively()
            println("$label: %.1f s; players ${w.players.size} (signed ${w.players.count { it.teamId >= 0 && !it.retired }}), teams ${w.teams.count { it.active }} (academies ${w.teams.count { it.active && it.kind.isEmpty() && it.parentId >= 0 }}, kinds ${w.teams.filter { it.active && it.kind.isNotEmpty() }.groupingBy { it.kind }.eachCount()}), comps ${w.comps.size}, fixtures ${w.fixtures.size}, heap %.0f MB, save $size KB".format(secs, live() - h0))
        }
        line("start", (System.nanoTime() - t0) / 1e9)
        repeat(seasons) {
            val s0 = w.season; val t1 = System.nanoTime()
            while (w.season == s0) Advance.run(w, 7)
            line("season $s0", (System.nanoTime() - t1) / 1e9)
        }
    }
}
