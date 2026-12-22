package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.persist.SaveStore
import org.junit.Assume
import org.junit.Test
import java.io.File

/**
 * Opt-in (`UEM_SOAK_SAVE=<save dir>`, `UEM_SOAK_SLOT`, `UEM_SOAK_DAYS`; run with `UEM_TEST_HEAP=448m` or so): a long
 * career simulated day after day on a phone-sized heap, as the app runs it (weekly box-score pages, a save at each
 * season's end), printing the live heap every month. A copy of the save is used; the original is not touched.
 * `UEM_SOAK_NEW=new` starts a new career with every game instead (`UEM_SOAK_TITLES=lol,…`).
 */
class HeapSoakTest {
    @Test
    fun seasonOnALimitedHeap() {
        val src = System.getenv("UEM_SOAK_SAVE"); val fresh = System.getenv("UEM_SOAK_NEW"); Assume.assumeTrue(src != null || fresh != null)
        TestData.init()
        val work = File("build/heap-soak${fresh?.let { "-$it" } ?: ""}").apply { deleteRecursively(); mkdirs() }
        if (src != null) File(src).copyRecursively(work, overwrite = true)
        val store = SaveStore(work); BoxStore.clear(); BoxStore.store = store.pages()
        val slot = System.getenv("UEM_SOAK_SLOT") ?: "slot1"
        // A new career instead of a save: made, saved and loaded again, as the app does ("old": without the generated
        // regional leagues of 22 Dec 2026).
        if (src == null) store.save(slot, WorldGen.create(TestData.source, "soak", "S", Dates.day(2026, 11, 21),
            titles = System.getenv("UEM_SOAK_TITLES")?.split(',') ?: dev.uem.em.titles.Catalogue.IDS, regional = fresh != "old"), slot)
        val rt = Runtime.getRuntime()
        fun live(): Long { repeat(3) { System.gc(); Thread.sleep(80) }; return rt.totalMemory() - rt.freeMemory() }
        val w = store.load(slot)
        // Optional reproducible quick-model comparison, applied to the probe copy only.
        if (System.getenv("UEM_SOAK_FAST") == "1") w.simDetail = "fast"
        val log = StringBuilder()
        fun say(s: String) { println(s); log.appendLine(s) }
        say("max heap ${rt.maxMemory() shr 20} MB; ${Dates.format(w.day)}: ${w.players.size} players, ${w.comps.size} events, ${w.fixtures.size} fixtures; live ${live() shr 20} MB")
        val days = System.getenv("UEM_SOAK_DAYS")?.toIntOrNull() ?: 400
        var peak = 0L
        val t0 = System.currentTimeMillis()
        try {
            for (d in 1..days) {
                val s = w.season
                Advance.run(w, 1)
                // The highest heap in use right after the day (not collected first): what the day left behind.
                peak = maxOf(peak, rt.totalMemory() - rt.freeMemory())
                // As the app does between days: drop the speed caches when little room is left.
                dev.uem.em.game.Caches.relieve(w)
                if (w.season != s) { store.save(slot, w); say("season ${s} over → ${w.season}: saved (${dev.uem.em.persist.ChunkedSave.lastTimings}); live ${live() shr 20} MB") }
                if (d % 30 == 0) say("day $d ${Dates.format(w.day)}: live ${live() shr 20} MB (in use after a day up to ${peak shr 20} MB; caches dropped ${dev.uem.em.game.Caches.relieved}×) · ${(System.currentTimeMillis() - t0) / 1000} s")
            }
        } finally { File("build/heap-soak.txt").writeText(log.toString()); BoxStore.store = null; BoxStore.clear() }
    }
}
