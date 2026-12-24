package dev.uem.em

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The performance log (Settings → Performance log): its rows, the summary it shares and the size limit of its file. */
class PerfLogTest {
    @Test
    fun rowsReadBackAsWritten() {
        val r = PerfLog.Row(t = 12.5, kind = "session", note = "2026-12-09 10:00 · Maker, \"Model\" · Android 14")
        val back = PerfLog.Row.parse(r.csv())!!
        assertEquals("session", back.kind)
        assertEquals(12.5, back.t, 1e-9)
        assertEquals(r.note, back.note)
        val d = PerfLog.Row(t = 3.0, kind = "day", date = "2031-03-12", dayMs = 640, restMs = 160, heat = 1, status = 2, headroom = 0.83f,
            battC = 36.4f, battPct = 71, plugged = false, saver = true, cpuPct = 233.0, threads = 4, heapMb = 210, heapMaxMb = 512, nativeMb = 40,
            frames = 61, slow = 5, frozen = 0, p50 = 9, p95 = 22, maxMs = 48, speed = "auto", detail = "balanced")
        val e = PerfLog.Row.parse(d.csv())!!
        assertEquals(640L, e.dayMs); assertEquals(160L, e.restMs); assertEquals(1, e.heat); assertEquals(2, e.status)
        assertEquals(0.83f, e.headroom, 0.001f); assertEquals(36.4f, e.battC, 0.01f); assertEquals(71, e.battPct)
        assertTrue(e.saver); assertEquals(233.0, e.cpuPct, 0.5); assertEquals(4, e.threads); assertEquals(61, e.frames)
        assertEquals(22, e.p95); assertEquals(48, e.maxMs); assertEquals("auto", e.speed); assertEquals("balanced", e.detail)
        // Not measured stays not measured.
        val idle = PerfLog.Row.parse(PerfLog.Row(t = 1.0, kind = "idle").csv())!!
        assertEquals(-1L, idle.dayMs); assertTrue(idle.headroom.isNaN()); assertTrue(idle.battC.isNaN())
        assertNull(PerfLog.Row.parse(PerfLog.HEADER))
    }

    @Test
    fun longestStepSurvivesSharingWithOldRows() {
        val steps = PerfLog.MainSteps()
        steps.record("season end: staff", 129_500_000)
        steps.record("daily", 1_000_000)
        steps.record("market", 12_000_000); steps.record("market", 12_500_000)
        // With it goes the day's whole time on the main thread and what took most of it.
        assertEquals("step 129500000 season end: staff | main 155 ms: season end: staff 129; market 24", steps.note())
        val old = PerfLog.Row(t = 0.5, kind = "day", dayMs = 800)
        val timed = PerfLog.Row(t = 1.0, kind = "day", date = "2028-11-22", dayMs = 600, note = steps.note())
        val s = PerfLog.Summary.of(sequenceOf(PerfLog.HEADER, old.csv(), timed.csv()))
        assertEquals(2, s.days)
        assertTrue(s.text().contains("season end: staff on 2028-11-22 (129 ms)"))
    }

    @Test
    fun framePercentiles() {
        val h = IntArray(101); h[8] = 90; h[30] = 9; h[100] = 1
        assertEquals(8, PerfLog.percentile(h, 0.5))
        assertEquals(30, PerfLog.percentile(h, 0.95))
        assertEquals(100, PerfLog.percentile(h, 1.0))
        assertEquals(-1, PerfLog.percentile(IntArray(101), 0.5))
    }

    @Test
    fun summaryOfTwoSessions() {
        val lines = ArrayList<String>()
        lines += PerfLog.HEADER
        lines += PerfLog.Row(0.0, "session", note = "Phone A").csv()
        // 120 days, one every half second; warm from the 60th, hot from the 100th; the battery from 30 to 41.9 °C.
        for (i in 0 until 120) lines += PerfLog.Row(1.0 + i * 0.5, "day", date = "2031-01-01", dayMs = 400, restMs = 100,
            heat = if (i >= 100) 2 else if (i >= 60) 1 else 0, battC = 30f + i * 0.1f, cpuPct = 200.0, frames = 30, slow = 3, p95 = 20,
            maxMs = 40, heapMb = 100L + i, heapMaxMb = 512, speed = "auto").csv()
        // A second session: its time starts again.
        lines += PerfLog.Row(0.0, "session", note = "Phone A").csv()
        lines += PerfLog.Row(10.0, "idle", frames = 600, slow = 6, frozen = 1, p95 = 15, maxMs = 900, heapMb = 90, heapMaxMb = 512).csv()
        val s = PerfLog.Summary.of(lines.asSequence())
        assertEquals(2, s.sessions)
        assertEquals(120, s.days)
        assertEquals(120.0, s.daysPerMinute(), 1.0)
        assertEquals(60, s.heat[0]); assertEquals(40, s.heat[1]); assertEquals(20, s.heat[2])
        assertEquals(30f, s.battFirst, 0.01f); assertEquals(41.9f, s.battMax, 0.01f)
        assertEquals(120 * 30 + 600, s.frames); assertEquals(1, s.frozen); assertEquals(900, s.maxFrame); assertEquals(219L, s.heapMax)
        val t = s.text()
        assertTrue(t, t.contains("120 days"))
        assertTrue(t, t.contains("warm after"))
        assertTrue(t, t.contains("2.0 cores"))
        assertTrue(t, t.contains("Phone A"))
        assertEquals("Nothing recorded yet.", PerfLog.Summary.of(sequenceOf(PerfLog.HEADER)).text())
    }

    @Test
    fun fileKeepsTheNewestRows() {
        val f = File.createTempFile("perf", ".csv"); f.delete()
        try {
            var t = 0.0
            repeat(50) { PerfLog.append(f, (0 until 20).joinToString("") { PerfLog.Row(t++, "day", dayMs = 300, restMs = 0).csv() + "\n" }, maxBytes = 20_000) }
            val lines = f.readLines().filter { it.isNotEmpty() }
            assertEquals(PerfLog.HEADER, lines.first())
            assertTrue(f.length() <= 20_000)
            assertEquals(999.0, PerfLog.Row.parse(lines.last())!!.t, 1e-9)
            assertTrue(lines.size > 50)
        } finally { f.delete() }
    }
}
