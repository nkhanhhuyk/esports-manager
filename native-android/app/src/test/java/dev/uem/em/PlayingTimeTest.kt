package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Growth
import dev.uem.em.model.Fixture
import dev.uem.em.model.Player
import dev.uem.em.model.SeasonLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 24 Dec 2026: a player's games were compared with the club's series ("30 of 12 games"), so a substitute with one game in three passed for a regular. */
class PlayingTimeTest {
    @Test
    fun gamesAreComparedWithGames() {
        TestData.init()
        val w = WorldGen.create(TestData.source, "playing-time", "P", Dates.day(2026, 11, 21), titles = listOf("lol"))
        val club = w.teams.first { it.active && it.parentId < 0 && w.leagues.getOrNull(it.leagueId)?.tier == 1 && it.roster.size >= 5 }
        val other = w.teams.first { it.leagueId == club.leagueId && it.id != club.id && it.active }
        val c = w.comps.first { it.season == w.season && it.leagueId == club.leagueId }
        val (regular, sub, bench) = club.roster.take(3).map { w.players[it] }
        fun time(p: Player) = Growth.outlook(w, p, Growth.ctx(w)).factors.first { it.name == "Playing time" }
        assertEquals("season just started", time(regular).note)
        // Twelve series of three games each.
        repeat(12) { w.fixtures.add(Fixture(w.fixtures.size, c.id, 0, "lol", w.day, club.id, other.id, 3, done = true, winner = club.id, scoreA = 2, scoreB = 1)) }
        regular.stats.add(SeasonLine(w.season, "lol", club.id, gp = 36, ratingSum = 36.0))
        sub.stats.add(SeasonLine(w.season, "lol", club.id, gp = 12, ratingSum = 12.0))
        assertEquals("36 of 36 games", time(regular).note); assertEquals(1.0, time(regular).value, 1e-9)
        assertEquals("12 of 36 games", time(sub).note); assertTrue("one game in three is little: ${time(sub).value}", time(sub).value in -0.4..-0.1)
        assertEquals("0 of 36 games", time(bench).note); assertTrue("none: ${time(bench).value}", time(bench).value < -0.9)
        // With the national team as well: the club's games are what is counted against.
        regular.stats.add(SeasonLine(w.season, "lol", other.id, gp = 9, ratingSum = 9.0))
        assertEquals("36 of 36 games", time(regular).note)
    }
}
