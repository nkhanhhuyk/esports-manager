package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import org.junit.Assume
import org.junit.Test
import java.io.File

/** How long each step of a day takes on the thread that changes the world (UEM_DAYPROBE=days): what the main thread carries while the app simulates. */
class DayPhaseProbeTest {
    @Test
    fun phases() {
        val n = System.getenv("UEM_DAYPROBE")?.toIntOrNull(); Assume.assumeTrue(n != null)
        // UEM_DAYPROBE_CFG: "record" records a 2D replay of every series (as long runs once did), "fast" uses Simulation detail Fast.
        val cfg = System.getenv("UEM_DAYPROBE_CFG") ?: ""
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, "dayprobe", "D", Dates.day(2026, 11, 21))
        if ("fast" in cfg) w.simDetail = "fast"
        Advance.recordAll = "record" in cfg
        java.util.Arrays.fill(Advance.timing, 0); java.util.Arrays.fill(Advance.subTiming, 0)
        // Processor time of the whole process (every thread, the garbage collector too): what heats a phone.
        // (Linux: user + system clock ticks of this process, 100 a second.)
        fun cpuNs(): Long = runCatching { File("/proc/self/stat").readText().substringAfterLast(") ").split(" ").let { (it[11].toLong() + it[12].toLong()) * 10_000_000L } }.getOrDefault(0L)
        val cpu0 = cpuNs(); val wall0 = System.nanoTime()
        val start = LongArray(n!!); val prep = LongArray(n); val sims = LongArray(n); val app = LongArray(n); val fin = LongArray(n)
        // As the app runs a day: steps on the main thread with a pause between them (the longest one is what a tap
        // may wait for), the series, the scrims' games and the national pools on the simulation threads. The long days
        // (national squads named, the season's end) run the same way and count too; they are also listed apart.
        var longest = 0L; var longestDay = 0; var offMain = 0L; var later = 0L; var laterAt = ""; val slow = ArrayList<Pair<Long, String>>()
        val heavyDays = ArrayList<String>()
        for (i in 0 until n) {
            val label = Advance.heavyDay(w)
            val heavy = label != null
            var heavyMax = 0L; var heavyMaxAt = ""; var heavyMain = 0L; var heavySteps = 0
            val r = Advance.DayRun(w)
            var where = ""
            fun main(f: () -> Unit): Long {
                val t = System.nanoTime(); f(); val e = System.nanoTime() - t
                if (e > longest) { longest = e; longestDay = i + 1 }
                if (i > 0 && e > later) { later = e; laterAt = "day ${i + 1} ${Dates.format(w.day)}, $where${if (heavy) " (long day)" else ""}" }
                if (i > 0 && e > 40_000_000) slow.add(e to "${Dates.format(w.day)} $where")
                if (heavy) { heavyMain += e; heavySteps++; if (e > heavyMax) { heavyMax = e; heavyMaxAt = where } }
                return e
            }
            for (st in r.startSteps()) {
                where = st.name
                st.compute?.let { c -> val t = System.nanoTime(); c(); offMain += System.nanoTime() - t }
                start[i] += main(st.work)
            }
            while (true) {
                var t = System.nanoTime(); val b = r.nextBatch(); prep[i] += System.nanoTime() - t
                if (b == null) break
                t = System.nanoTime(); val o = Advance.sims(b); sims[i] += System.nanoTime() - t
                where = "results"; app[i] += main { r.applyBatch(b, o) }
            }
            for ((k, st) in r.finishSteps().withIndex()) {
                where = st.name.ifEmpty { "end step $k" }
                st.compute?.let { c -> val t = System.nanoTime(); c(); offMain += System.nanoTime() - t }
                fin[i] += main(st.work)
            }
            if (heavy) heavyDays.add("%s (%s): %d steps, %.0f ms on the main thread, longest %.0f ms (%s)".format(Dates.format(w.day), label, heavySteps, heavyMain / 1e6, heavyMax / 1e6, heavyMaxAt))
        }
        fun ms(a: LongArray) = "avg %.0f ms, max %.0f ms (day %d)".format(a.average() / 1e6, a.max() / 1e6, a.indices.maxBy { a[it] } + 1)
        val out = "days $n to ${Dates.format(w.day)}\nstart  ${ms(start)}\nlineups ${ms(prep)}\nsims   ${ms(sims)}\napply  ${ms(app)}\nfinish ${ms(fin)}\nmain-thread per day ${ms(LongArray(n) { start[it] + prep[it] + app[it] + fin[it] })}\nlongest main-thread step %.0f ms (day $longestDay, long days excluded; after the first day %.0f ms: $laterAt); scrims' games off the main thread %.1f s\nprocessor time %.1f s over %.1f s (config '$cfg')".format(longest / 1e6, later / 1e6, offMain / 1e9, (cpuNs() - cpu0) / 1e9, (System.nanoTime() - wall0) / 1e9)
        val names = listOf("dev monthly", "economy", "staff", "deals", "supporters", "amateur ladders", "paging", "dev weekly", "mentoring", "ambitions", "breaks", "scouting", "scrims", "solo queue", "commerce")
        val sn = listOf("call-ups", "circuits", "ecosystem", "nations", "events starting", "patches")
        val st = "\nstart steps: " + sn.indices.joinToString { "${sn[it]} %.1f s (max %.0f ms)".format(Advance.startTiming[it] / 1e9, Advance.startMax[it] / 1e6) }
        val tm = st + "\n" + Advance.timing.joinToString { "%.1f s".format(it / 1e9) } + "\nweekly / monthly steps: " + names.indices.sortedByDescending { Advance.subTiming[it] }.joinToString { "${names[it]} %.1f s".format(Advance.subTiming[it] / 1e9) }
        Advance.recordAll = false
        val top = "\nslowest main-thread steps after the first day: " + slow.sortedByDescending { it.first }.take(16).joinToString { "%.0f ms %s".format(it.first / 1e6, it.second) } +
            "\nlong days:\n" + heavyDays.joinToString("\n")
        println(out + top); File("build/day-phases${if (cfg.isEmpty()) "" else "-$cfg"}.txt").writeText(out + top + "\nAdvance.timing (start, fixtures, daily, monthly/weekly, market, rollover): " + tm)
    }
}
