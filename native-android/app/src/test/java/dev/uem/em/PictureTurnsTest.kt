package dev.uem.em

import dev.uem.em.ui.Turns
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The offline download keeps the pace of the image proxy, which blocks a phone for an hour after 2,500 new pictures in ten minutes. */
class PictureTurnsTest {
    /** [n] pictures through [workers] at a time, each [ms] long (null: the proxy had it at hand, which does not count): the times that count. */
    private fun download(n: Int, workers: Int, ms: (Int) -> Long, atHand: (Int) -> Boolean): Pair<List<Long>, Long> {
        val turns = Turns(280)
        val free = LongArray(workers)
        val asked = ArrayList<Long>()
        for (i in 0 until n) {
            val k = free.indices.minBy { free[it] }
            val start = free[k] + turns.take(free[k])
            free[k] = start + ms(i)
            if (atHand(i)) turns.giveBack() else asked.add(start)
        }
        return asked.sorted() to free.max()
    }

    private fun busiest(times: List<Long>, span: Long): Int {
        var from = 0; var most = 0
        for (to in times.indices) { while (times[to] - times[from] >= span) from++; most = maxOf(most, to - from + 1) }
        return most
    }

    @Test fun aFullDownloadStaysBelowTheLimit() {
        val (times, end) = download(2_600, 4, { 300L + it % 7 * 60 }, { false })
        assertEquals(2_600, times.size)
        val most = busiest(times, 600_000)
        println("busiest ten minutes $most, all in ${end / 60_000.0} minutes")
        assertTrue("$most in ten minutes", most in 1_900..2_200)
        assertTrue("${end / 1000} s", end < 13 * 60_000)
        // Pictures the proxy has at hand do not wait for a turn: only the workers limit them.
        val (few, quick) = download(2_600, 4, { 100L }, { it % 10 != 0 })
        assertEquals(260, few.size)
        assertTrue("${quick / 1000} s", quick < 3 * 60_000)
    }

    @Test fun nobodySavesTurnsUp() {
        val t = Turns(280)
        assertEquals(0L, t.take(1_000)); assertEquals(280L, t.take(1_000)); assertEquals(560L, t.take(1_000))
        t.giveBack()
        assertEquals(560L, t.take(1_000))
        // After an hour without a request the next ones are spaced again, not all at once.
        assertEquals(0L, t.take(3_600_000)); assertEquals(280L, t.take(3_600_000))
    }
}
