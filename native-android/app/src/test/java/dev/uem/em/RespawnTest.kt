package dev.uem.em

import dev.uem.em.sim.MobaEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Death timers follow each game's rules: the hero's level and the game time (Dota 2: the level only). */
class RespawnTest {
    private fun s(title: String, level: Int, m: Double, avg: Double = level.toDouble()) = MobaEngine.respawnSeconds(title, level, m, avg)

    @Test fun leagueOfLegendsFollowsTheWiki() {
        assertEquals(10, s("lol", 1, 2.0))
        assertEquals(33, s("lol", 10, 14.0)) // 32.5, rounded up
        assertEquals(53, s("lol", 18, 14.9)) // 52.5 before 15:00
        // 15:00-30:00: +0.425 % every 30 s (12.75 % at 30:00); 30:00-45:00 +0.30 %; 45:00-55:00 +1.45 %; at most 50 %.
        assertEquals(0.1275, MobaEngine.lolTimeFactor(30.0 - 1e-9), 1e-9)
        assertEquals(0.2175, MobaEngine.lolTimeFactor(45.0 - 1e-9), 1e-9)
        assertEquals(0.5, MobaEngine.lolTimeFactor(60.0), 1e-9)
        assertEquals(79, s("lol", 18, 56.0)) // 52.5 × 1.5 = 78.75
    }

    @Test fun dotaFollowsTheLevelTable() {
        assertEquals(12, s("dota2", 1, 1.0))
        assertEquals(24, s("dota2", 5, 40.0)) // no time factor
        assertEquals(44, s("dota2", 12, 20.0))
        assertEquals(65, s("dota2", 18, 30.0))
        assertEquals(100, s("dota2", 25, 45.0))
        assertEquals(100, s("dota2", 30, 70.0))
    }

    @Test fun wildRiftByGameTimeWithTheLevelModifier() {
        assertEquals(4, s("wildrift", 1, 0.0))
        assertEquals(15, s("wildrift", 4, 3.0))
        assertEquals(46, s("wildrift", 13, 15.0))
        assertEquals(52, s("wildrift", 15, 17.0))
        // Before 12:00: 10 % a level away from the game's average, at most 15 %.
        val even = s("wildrift", 8, 8.0, 8.0)
        assertTrue(s("wildrift", 9, 8.0, 8.0) > even)
        assertTrue(s("wildrift", 7, 8.0, 8.0) < even)
        assertEquals(s("wildrift", 10, 8.0, 8.0), s("wildrift", 12, 8.0, 8.0)) // capped at +15 %
        assertEquals(s("wildrift", 15, 13.0, 12.0), s("wildrift", 12, 13.0, 12.0)) // no modifier after 12:00
    }

    @Test fun mobileGamesGrowWithLevelAndTime() {
        for (g in listOf("mlbb", "hok")) {
            assertEquals(6, s(g, 1, 0.5))
            assertEquals(43, s(g, 15, 15.0)) // 42.5
            assertEquals(51, s(g, 15, 20.0)) // +20 %
            assertEquals(68, s(g, 15, 40.0)) // at most +60 %
            // On the usual levelling pace about the old game-time timer (6 + 2.25 s a minute).
            assertEquals(28.5, 6 + 10 * 2.25, 0.01)
            assertEquals(29, s(g, 11, 10.0))
        }
    }

    @Test fun neverShorterLaterOrHigher() {
        val caps = mapOf("lol" to 18, "dota2" to 30, "wildrift" to 15, "mlbb" to 15, "hok" to 15)
        for ((g, cap) in caps) for (m in listOf(1.0, 5.0, 10.0, 13.0, 16.0, 25.0, 35.0, 50.0)) {
            for (l in 2..cap) assertTrue("$g level $l at $m min", s(g, l, m) >= s(g, l - 1, m))
            for (l in 1..cap) assertTrue("$g level $l later than $m min", s(g, l, m + 2.0) >= s(g, l, m))
        }
    }
}
