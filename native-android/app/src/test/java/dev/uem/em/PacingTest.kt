package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phone heat: simulated matches record no 2D replay (whatever the old Replays setting says), and the pace —
 * threads and rests between days — follows the speed mode and the phone's temperature without changing results.
 */
class PacingTest {
    @Test
    fun simulatedMatchesKeepNoReplay() {
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, "pacing", "P", Dates.day(2026, 11, 21))
        w.replays = "all"   // the old setting asked for every match: no longer read
        w.followed.add(w.teams.first { it.titleId == "lol" && it.leagueId >= 0 && it.parentId < 0 }.id)
        assertTrue(w.fixtures.none { Advance.shouldRecord(w, it) })
        Advance.run(w, 75)
        var games = 0
        for (f in w.fixtures) if (f.done) {
            val r = BoxStore.get(w, f.id) ?: continue
            for (g in r.games) { games++; assertTrue("no replay for ${f.id}", g.replay == null) }
        }
        println("pacing: $games simulated games, none with a replay")
        assertTrue(games > 200)
        // Diagnostics can still record (tests only).
        Advance.recordAll = true
        try { assertTrue(Advance.shouldRecord(w, w.fixtures.first())) } finally { Advance.recordAll = false }
    }

    /** Simulation detail picks the engine as before replays were dropped; Full puts every series on the full engines. */
    @Test
    fun detailChoosesTheEngineAsBefore() {
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, "pacing-detail", "P", Dates.day(2026, 11, 21))
        w.simDetail = "fast"
        w.followed.add(w.teams.first { it.titleId == "lol" && it.active && it.leagueId >= 0 && w.leagues[it.leagueId].tier == 1 && it.parentId < 0 }.id)
        Advance.run(w, 70)
        val all = w.fixtures.filter { it.a >= 0 && it.b >= 0 }
        val important = all.filter { Advance.important(w, it) }
        val enc = all.filter { dev.uem.em.comp.Season.isEncQualifier(w.comps[it.compId]) && !Advance.important(w, it) }
        println("detail: ${all.size} series, ${important.size} important, ${enc.size} Nations Cup qualifier series")
        assertTrue(all.size > 100 && important.isNotEmpty())
        for (mode in listOf("full", "balanced", "fast")) {
            w.simDetail = mode
            assertTrue("$mode: important series on the full engines", important.none { Advance.usesQuick(w, it) })
        }
        w.simDetail = "full"
        assertTrue("full: every series on the full engines", all.none { Advance.usesQuick(w, it) })
        w.simDetail = "balanced"
        assertTrue("balanced: Nations Cup qualifiers on the quick model", enc.all { Advance.usesQuick(w, it) })
        w.simDetail = "fast"
        assertTrue("fast: the rest on the quick model", all.filter { !Advance.important(w, it) }.all { Advance.usesQuick(w, it) })
    }

    @Test
    fun paceFollowsModeAndHeat() {
        val cores = Runtime.getRuntime().availableProcessors()
        val half = maxOf(1, (cores + 1) / 2)
        assertEquals(half, Advance.threadsNow("auto", 0))
        assertEquals(cores, Advance.threadsNow("full", 0))
        assertEquals(minOf(2, cores), Advance.threadsNow("cool", 0))
        // Warmer: fewer threads (never more than the mode's).
        assertTrue(Advance.threadsNow("auto", 1) <= half)
        assertTrue(Advance.threadsNow("auto", 2) <= 2)
        assertEquals(1, Advance.threadsNow("auto", 3))
        assertEquals(1, Advance.threadsNow("full", 4))
        assertTrue(Advance.threadsNow("full", 2) <= 2)
        // Rests: none in Auto while cool, half the day in Cool, the whole day once hot, capped.
        assertEquals(0L, Advance.restAfter(400, "auto", 0))
        assertEquals(0L, Advance.restAfter(400, "full", 2))
        assertEquals(200L, Advance.restAfter(400, "cool", 0))
        assertEquals(400L, Advance.restAfter(400, "auto", 2))
        assertEquals(1200L, Advance.restAfter(400, "auto", 3))
        assertEquals(3000L, Advance.restAfter(5000, "cool", 3))
        // The old default reads as Auto; the live pool follows the heat and comes back.
        val before = Advance.speedMode
        try {
            Advance.speedMode = "balanced"
            assertEquals("auto", Advance.speedMode)
            Advance.heat = 3; assertEquals(1, Advance.threads())
            Advance.heat = 0; assertEquals(half, Advance.threads())
        } finally { Advance.heat = 0; Advance.speedMode = before }
        assertFalse(Advance.speedMode == "balanced")
    }

    /** The same world simulated hot (one thread, as a throttled phone would) and cool gives the same results. */
    @Test
    fun heatDoesNotChangeResults() {
        TestData.init()
        fun run(heat: Int): String {
            BoxStore.clear()
            val w = WorldGen.create(TestData.source, "pacing-det", "P", Dates.day(2026, 11, 21))
            Advance.heat = heat
            // (Into the first week of matches: leagues and qualifiers start on 7 January, after the transfer window.)
            try { Advance.run(w, 52) } finally { Advance.heat = 0 }
            return w.fixtures.filter { it.done }.joinToString("|") { "${it.id}:${it.winner}:${it.scoreA}-${it.scoreB}:${it.mvp}" }
        }
        val cool = run(0); val hot = run(3)
        assertTrue(cool.length > 100)
        assertEquals(cool, hot)
    }
}
