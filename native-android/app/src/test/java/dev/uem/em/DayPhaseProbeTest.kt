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
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, "dayprobe", "D", Dates.day(2026, 11, 21))
        val start = LongArray(n!!); val prep = LongArray(n); val sims = LongArray(n); val app = LongArray(n); val fin = LongArray(n)
        for (i in 0 until n) {
            val r = Advance.DayRun(w)
            var t = System.nanoTime(); r.start(); start[i] = System.nanoTime() - t
            while (true) {
                t = System.nanoTime(); val b = r.nextBatch(); prep[i] += System.nanoTime() - t
                if (b == null) break
                t = System.nanoTime(); val o = Advance.sims(b); sims[i] += System.nanoTime() - t
                t = System.nanoTime(); r.applyBatch(b, o); app[i] += System.nanoTime() - t
            }
            t = System.nanoTime(); r.finish(); fin[i] = System.nanoTime() - t
        }
        fun ms(a: LongArray) = "avg %.0f ms, max %.0f ms (day %d)".format(a.average() / 1e6, a.max() / 1e6, a.indices.maxBy { a[it] } + 1)
        val out = "days $n to ${Dates.format(w.day)}\nstart  ${ms(start)}\nlineups ${ms(prep)}\nsims   ${ms(sims)}\napply  ${ms(app)}\nfinish ${ms(fin)}\nmain-thread per day ${ms(LongArray(n) { start[it] + prep[it] + app[it] + fin[it] })}"
        val names = listOf("dev monthly", "economy", "staff", "deals", "supporters", "amateur ladders", "paging", "dev weekly", "mentoring", "ambitions", "breaks", "scouting", "scrims", "solo queue", "commerce")
        val sn = listOf("call-ups", "circuits", "ecosystem", "nations", "events starting", "patches")
        val st = "\nstart steps: " + sn.indices.joinToString { "${sn[it]} %.1f s (max %.0f ms)".format(Advance.startTiming[it] / 1e9, Advance.startMax[it] / 1e6) }
        val tm = st + "\n" + Advance.timing.joinToString { "%.1f s".format(it / 1e9) } + "\nweekly / monthly steps: " + names.indices.sortedByDescending { Advance.subTiming[it] }.joinToString { "${names[it]} %.1f s".format(Advance.subTiming[it] / 1e9) }
        println(out); File("build/day-phases.txt").writeText(out + "\nAdvance.timing (start, fixtures, daily, monthly/weekly, market, rollover): " + tm)
    }
}
