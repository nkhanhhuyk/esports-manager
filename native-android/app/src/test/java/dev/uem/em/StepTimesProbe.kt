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
 * How long every step of a day holds the thread that changes the world (the app's main thread), by the step's name, with the methods
 * the time goes to. `UEM_STEPS=<days>`; `UEM_STEPS_SAVE=<save folder>` (+ `UEM_STEPS_SLOT`) plays a copy of a saved career on, otherwise a new
 * T1 career starts on 21 Nov 2026. `UEM_STEPS_KEEP=<folder>` saves the career there on the days `UEM_STEPS_AT` (e.g. 70,130).
 */
class StepTimesProbe {
    private class Sum { var n = 0; var total = 0L; var max = 0L; var at = ""; var compute = 0L }

    @Test
    fun steps() {
        val days = System.getenv("UEM_STEPS")?.toIntOrNull(); Assume.assumeTrue(days != null)
        val name = System.getenv("UEM_STEPS_NAME") ?: "new"
        TestData.init(); BoxStore.clear()
        val work = File("build/steps-$name").apply { deleteRecursively(); mkdirs() }
        val store = SaveStore(work); BoxStore.store = store.pages()
        val from = System.getenv("UEM_STEPS_SAVE"); val slot = System.getenv("UEM_STEPS_SLOT") ?: "slot1"
        val w = if (from != null) { File(from).copyRecursively(work, overwrite = true); store.load(slot).also { dev.uem.em.mgmt.Economy.ensureSetup(it, TestData.source); dev.uem.em.mgmt.PastPlaces.open(it) } }
            else WorldGen.create(TestData.source, "steps", "Steps", Dates.day(2026, 11, 21)).also { nw ->
                nw.userOrg = nw.orgs.first { it.name == "T1" }.id
                dev.uem.em.mgmt.Career.setupBoard(nw)
                store.save(slot, nw, slot)
            }
        val keep = System.getenv("UEM_STEPS_KEEP"); val at = System.getenv("UEM_STEPS_AT")?.split(',')?.map { it.toInt() } ?: emptyList()
        val sums = LinkedHashMap<String, Sum>(); val slow = ArrayList<Triple<Long, String, String>>()
        val incl = HashMap<String, HashMap<String, Int>>(); val main = Thread.currentThread()
        var now = ""; var live = true
        val sampler = Thread {
            while (live) {
                val label = now
                if (label.isNotEmpty()) {
                    val st = main.stackTrace
                    if (label == now) synchronized(incl) {
                        val m = incl.getOrPut(label) { HashMap() }; m.merge("all", 1, Int::plus)
                        val seen = HashSet<String>()
                        for (f in st) if (f.className.startsWith("dev.uem.em.") && "Probe" !in f.className) { val k = f.className.removePrefix("dev.uem.em.") + "." + f.methodName + ":" + f.lineNumber; if (seen.add(k)) m.merge(k, 1, Int::plus) }
                        st.firstOrNull()?.let { m.merge("TOP " + it.className.substringAfterLast('.') + "." + it.methodName, 1, Int::plus) }
                    }
                }
                Thread.sleep(2)
            }
        }.apply { isDaemon = true; start() }
        fun timed(label: String, note: () -> String = { "" }, f: () -> Unit) {
            now = label; val t = System.nanoTime(); f(); val e = System.nanoTime() - t; now = ""
            val s = sums.getOrPut(label) { Sum() }; s.n++; s.total += e; if (e > s.max) { s.max = e; s.at = Dates.format(w.day) }
            if (e > 60_000_000) slow.add(Triple(e, "${Dates.format(w.day)} $label", note()))
        }
        val t0 = System.nanoTime(); var sims = 0L
        try {
            for (i in 1..days!!) {
                val r = Advance.DayRun(w)
                // As the app does it: long steps, the lineups and the results in parts, with a pause after each.
                fun <T> parts(label: String, s: Sequence<T>, note: () -> String = { "" }): T? {
                    val all = s.iterator(); var last: T? = null; var more = true
                    while (more) timed(label, note) { more = all.hasNext(); if (more) last = all.next() }
                    return last
                }
                fun run(st: Advance.DayRun.Step) {
                    st.parts?.let { parts(st.name, it()); return }
                    st.compute?.let { c -> val t = System.nanoTime(); c(); sums.getOrPut(st.name) { Sum() }.compute += System.nanoTime() - t }
                    timed(st.name) { st.work() }
                }
                for (st in r.startSteps()) run(st)
                while (true) {
                    val batch = parts("lineups", r.batchParts()) ?: break
                    val t = System.nanoTime(); val out = Advance.sims(batch); sims += System.nanoTime() - t
                    parts("match results", r.applyParts(batch, out), { "${out.size} series" })
                }
                for (st in r.finishSteps()) run(st)
                dev.uem.em.game.Caches.relieve(w)
                if (keep != null && i in at) { val to = SaveStore(File(keep, "d$i").apply { deleteRecursively(); mkdirs() }); to.save(slot, w, slot); store.pagesDir(w.pagesName()).copyRecursively(to.pagesDir(w.pagesName()), overwrite = true) }
            }
        } finally { live = false; BoxStore.store = null; BoxStore.clear() }
        val out = StringBuilder()
        out.appendLine("$days days to ${Dates.format(w.day)} in %.1f s, series %.1f s, main %.1f s".format((System.nanoTime() - t0) / 1e9, sims / 1e9, sums.values.sumOf { it.total } / 1e9))
        for ((k, s) in sums.entries.sortedByDescending { it.value.total }.take(45)) out.appendLine("%-28s n %4d  total %7.0f ms  mean %6.1f  max %6.0f (%s)  compute %6.0f".format(k, s.n, s.total / 1e6, s.total / 1e6 / maxOf(1, s.n), s.max / 1e6, s.at, s.compute / 1e6))
        out.appendLine("slowest:")
        for ((e, a, b) in slow.sortedByDescending { it.first }.take(60)) out.appendLine("%6.0f ms %s %s".format(e / 1e6, a, b))
        out.appendLine("where:")
        synchronized(incl) {
            for ((k, m) in incl.entries.sortedByDescending { it.value["all"] ?: 0 }.take(16)) {
                val all = m["all"] ?: 1; out.appendLine("== $k ($all samples)")
                for ((f, n) in m.entries.filter { it.key != "all" && it.value >= all * 0.10 }.sortedByDescending { it.value }.take(22)) out.appendLine("   %3d %% %s".format(100 * n / all, f))
            }
        }
        File("build/steps-$name.txt").writeText(out.toString()); println(out)
    }
}
