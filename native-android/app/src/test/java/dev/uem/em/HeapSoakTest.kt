package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.persist.SaveStore
import org.junit.Assume
import org.junit.Test
import java.io.File

/**
 * Opt-in (`UEM_SOAK_SAVE=<save dir>`, `UEM_SOAK_SLOT`, `UEM_SOAK_DAYS`; run with `UEM_TEST_HEAP=448m` or so): a long
 * career simulated day after day on a phone-sized heap, as the app runs it (weekly box-score pages, a save at each
 * season's end), printing the live heap every month. A copy of the save is used; the original is not touched.
 */
class HeapSoakTest {
    @Test
    fun seasonOnALimitedHeap() {
        val src = System.getenv("UEM_SOAK_SAVE"); Assume.assumeTrue(src != null)
        TestData.init()
        val work = File("build/heap-soak").apply { deleteRecursively(); mkdirs() }
        File(src!!).copyRecursively(work, overwrite = true)
        val store = SaveStore(work); BoxStore.clear(); BoxStore.store = store.pages()
        val slot = System.getenv("UEM_SOAK_SLOT") ?: "slot1"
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
