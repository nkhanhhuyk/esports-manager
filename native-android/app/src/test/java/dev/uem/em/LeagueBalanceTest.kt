package dev.uem.em

import dev.uem.em.comp.Season
import dev.uem.em.core.Dates
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Ambitions
import dev.uem.em.mgmt.LeagueBalance
import dev.uem.em.model.CompTier
import dev.uem.em.model.Team
import dev.uem.em.model.World
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What keeps one club from winning a small league for ever ([LeagueBalance], 30 Dec 2026). */
class LeagueBalanceTest {
    private fun world(): World {
        TestData.init(); BoxStore.clear()
        return WorldGen.create(TestData.source, "balance", "B", Dates.day(2026, 11, 21), titles = listOf("lol"))
    }

    @Test fun anExpectedWinLiftsLess() {
        assertEquals("a win between equals", 1.0, LeagueBalance.mood(true, 0.5), 1e-9)
        assertEquals("a defeat between equals", -1.0, LeagueBalance.mood(false, 0.5), 1e-9)
        assertTrue("a favourite's win counts for less", LeagueBalance.mood(true, 0.95) < 0.5)
        assertTrue("but it counts", LeagueBalance.mood(true, 1.0) > 0.3)
        assertTrue("an upset lifts more", LeagueBalance.mood(true, 0.1) > 1.4)
        assertEquals("what one side gains the other loses", 0.0, LeagueBalance.mood(true, 0.8) + LeagueBalance.mood(false, 0.2), 1e-9)
    }

    @Test fun aLowerLeagueBecomesTooSmallForAStar() {
        val w = world()
        val second = w.leagues.first { l -> l.tier == 2 && !l.academy && l.teamIds.count { w.teams[it].active && w.teams[it].parentId < 0 } >= 6 }
        val first = w.leagues.first { it.tier == 1 && !it.academy && it.region == "KR" }
        val club = w.teams[second.teamIds.first { w.teams[it].parentId < 0 }]
        val p = w.players[club.lineup.first { it >= 0 }]
        val level = LeagueBalance.level(w, second.id)
        assertTrue("the level of ${second.name}: $level", level in 30.0..80.0)
        assertTrue("${first.name} is better than ${second.name}", LeagueBalance.level(w, first.id) > level + 5)
        p.ca = level + 4
        assertEquals("a good player of the league belongs there", 0.0, LeagueBalance.outgrown(w, p, club), 1e-9)
        val happy = Ambitions.fit(w, p, club, p.salary).total
        p.ca = level + 8
        assertTrue("a star has begun to outgrow it", LeagueBalance.outgrown(w, p, club) in 0.4..0.8)
        p.ca = level + 15
        assertEquals("far too good for it", 1.0, LeagueBalance.outgrown(w, p, club), 1e-9)
        assertTrue("and wants to win in a better league", Ambitions.fit(w, p, club, p.salary).total < happy)
        // In a first league nobody is too good, and an academy is another matter.
        val top = w.teams[first.teamIds.first { w.teams[it].parentId < 0 }]
        assertEquals(0.0, LeagueBalance.outgrown(w, w.players[top.lineup.first { it >= 0 }].also { it.ca = 97.0 }, top), 1e-9)
        assertTrue("a club of the league above can ask", LeagueBalance.above(w, top, club))
        assertFalse("not the other way round", LeagueBalance.above(w, club, top))
        w.teams.firstOrNull { it.active && it.parentId >= 0 && it.leagueId >= 0 }?.let { assertFalse("an academy is no step up", LeagueBalance.above(w, it, club)) }
    }

    @Test fun aRulingChampionIsChased() {
        val w = world()
        Season.plan(w, w.season)
        val l = w.leagues.first { x -> x.tier == 1 && !x.academy && w.comps.count { it.leagueId == x.id && it.tier == CompTier.LEAGUE } >= 3 }
        val splits = w.comps.filter { it.leagueId == l.id && it.tier == CompTier.LEAGUE }.take(3)
        val clubs = l.teamIds.map { w.teams[it] }
        fun won(k: Int, t: Team) { splits[k].status = 2; splits[k].placements.clear(); splits[k].placements.add(t.id); w.day++ }
        for (k in 0..1) won(k, clubs[0])
        assertEquals("two titles are not three", -1, LeagueBalance.ruler(w, l.id))
        won(2, clubs[0])
        assertEquals("three in a row", clubs[0].id, LeagueBalance.ruler(w, l.id))
        assertEquals("the champion goes on as before", 1.0, LeagueBalance.chase(w, clubs[0]), 1e-9)
        assertTrue("its rivals look for better players", clubs.drop(1).all { LeagueBalance.chase(w, it) > 1.3 })
        won(2, clubs[1])
        assertEquals("another winner ends it", -1, LeagueBalance.ruler(w, l.id))
        assertEquals(1.0, LeagueBalance.chase(w, clubs[2]), 1e-9)
    }
}
