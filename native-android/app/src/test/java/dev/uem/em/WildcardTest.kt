package dev.uem.em

import dev.uem.em.comp.Coefficients
import dev.uem.em.comp.Formats
import dev.uem.em.comp.Invariants
import dev.uem.em.comp.Race
import dev.uem.em.comp.RegionReport
import dev.uem.em.comp.Season
import dev.uem.em.comp.Wildcard
import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.model.QualEntry
import dev.uem.em.model.StageType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The International Wildcard Championship: the season's second international, for the leagues without a place at the world championship (30 Dec 2026). */
class WildcardTest {
    @Test
    fun theSizeFollowsTheNumberOfLeagues() {
        assertEquals(listOf(0, 0, 6, 8, 8, 8, 12, 20, 20, 24, 32, 32), listOf(0, 1, 2, 3, 5, 8, 9, 17, 19, 21, 30, 40).map { Wildcard.size(it) })
        for (leagues in 2..60) assertTrue("$leagues", Wildcard.size(leagues) % 2 == 0 && (leagues > 32 || Wildcard.size(leagues) >= leagues))
    }

    @Test
    fun everyLeagueOfEveryGameHasOneOfTheTwo() {
        TestData.init()
        val w = WorldGen.create(TestData.source, "wildcards", "Two events", Dates.day(2026, 11, 21))
        for (t in w.titles) {
            val c = Wildcard.of(w, t, w.season)
            assertNotNull("$t has the event", c); c!!
            val worlds = w.comps.single { it.season == w.season && it.defKey == "$t:worlds" }
            val there = Wildcard.direct(w, worlds)
            val seats = Wildcard.seats(w, t, w.season)
            val field = Coefficients.field(w, t)
            assertTrue("$t: no league at both", seats.keys.none { it in there })
            for (l in field) assertTrue("$t: ${l.name} is at one of them", l.id in there || (seats[l.id] ?: 0) in 1..Wildcard.CAP)
            assertEquals("$t: the clubs add up", Wildcard.size(field.count { it.id !in there }), seats.values.sum())
            assertEquals(t, seats.values.sum(), c.plannedTeams)
            assertEquals("$t: a rule for every league", seats, c.entrants.associate { r -> r.split(':').let { it[1].toInt() to it[2].toInt() } })
            // Beside the world championship, and over before the season's last events.
            assertTrue("$t: ${Dates.format(c.startDay)}", c.startDay in worlds.startDay..Dates.day(w.season, 10, 10))
            assertTrue(t, Coefficients.weight(c)!! < Coefficients.weight(worlds)!!)
            val s = c.stages.first()
            if (c.plannedTeams > 16 && c.plannedTeams % 2 == 0) assertEquals(t, StageType.SWISS, s.type) else assertEquals(t, StageType.GROUPS, s.type)
            // The region standings list it as the fourth event.
            val r = RegionReport.read(w, t)
            assertEquals(t, c.id, r.events.last())
            for (row in r.rows) assertEquals("$t ${w.leagues[row.league].name}", seats[row.league] ?: 0, row.places[3])
            // (The games with a fixed calendar have no forecast for next season on that page.)
            for (row in r.rows) assertTrue("$t ${w.leagues[row.league].name} next season: ${row.next}", if (Formats.applies(t)) row.next.size == 4 && row.next[2] > 0 != row.next[3] > 0 else row.next.isEmpty())
            // A league's own page shows the race to the event it can reach.
            val lower = w.leagues[seats.keys.first()]
            assertTrue("$t: ${Race.league(w, lower, w.season).firstOrNull()?.status}", Race.league(w, lower, w.season).let { rows -> rows.isNotEmpty() && rows.none { it.status == "No Worlds route" } && rows.any { c.short in it.detail } })
        }
    }

    @Test
    fun theWinnersLeagueGoesToTheNextWorldChampionship() {
        TestData.init()
        val w = WorldGen.create(TestData.source, "wild-winner", "Up", Dates.day(2026, 11, 21))
        val home = HashMap<String, Int>()
        for (t in w.titles) {
            val c = Wildcard.of(w, t, w.season)!!
            // The weakest league of the event wins it: a place on points alone would be out of its reach.
            val l = Wildcard.seats(w, t, w.season).keys.minByOrNull { id -> w.leagues[id].teamIds.map { w.teams[it].elo }.average() }!!
            val tid = w.leagues[l].teamIds.first { w.teams[it].parentId < 0 }
            c.teamIds.add(tid); c.placements.add(tid); c.entries.add(QualEntry(tid, "circuit:$l:1")); c.status = 2
            for (top in Formats.tier1(w, t)) Formats.of(w, t).coef["${w.season}:${top.id}"] = 12.0
            assertEquals(t, l, Wildcard.promoted(w, t, w.season))
            home[t] = l
        }
        w.season++
        w.day = Dates.day(w.season, 1, 1)
        Season.plan(w, w.season)
        for (t in w.titles) {
            val worlds = w.comps.single { it.season == w.season && it.defKey == "$t:worlds" }
            val there = Wildcard.direct(w, worlds)
            assertTrue("$t: ${w.leagues[home.getValue(t)].name} has a place", home.getValue(t) in there)
            assertFalse("$t: it does not play the second event again", home.getValue(t) in Wildcard.seats(w, t, w.season))
            val r = RegionReport.read(w, t)
            assertTrue(t, r.rows.single { it.league == home.getValue(t) }.places[2] > 0)
        }
    }

    @Test
    fun aPlaceIsTakenFromTheLeagueThatEarnedItsLastWithTheLeast() {
        TestData.init()
        val w = WorldGen.create(TestData.source, "wild-seat", "Seat", Dates.day(2026, 11, 21), titles = listOf("lol"))
        val l = w.leagues.filter { it.titleId == "lol" }.take(4)
        val score = doubleArrayOf(20.0, 12.0, 7.0, 1.0)
        // 20 for three, 12 for two, 7 for one: the second league's last place was the cheapest.
        assertEquals(listOf(3, 1, 1, 1), Wildcard.seat(intArrayOf(3, 2, 1, 0), l, score, l[3].id).toList())
        assertEquals("a league with a place keeps to its points", listOf(3, 2, 1, 0), Wildcard.seat(intArrayOf(3, 2, 1, 0), l, score, l[1].id).toList())
        assertEquals("no edition", listOf(3, 2, 1, 0), Wildcard.seat(intArrayOf(3, 2, 1, 0), l, score, -1).toList())
    }

    /** A whole season: the event is played, every league in it can score, and the next season's places follow. */
    @Test
    fun aSeasonOfItScoresAndMovesPlaces() {
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, "wild-season", "Season", Dates.day(2026, 11, 21), titles = listOf("mlbb"))
        w.simDetail = "fast"
        val end = Dates.day(2027, 11, 25)
        while (w.day < end) Advance.run(w, minOf(7, end - w.day))
        val c = Wildcard.of(w, "mlbb", 2027)!!
        val worlds = w.comps.single { it.season == 2027 && it.defKey == "mlbb:worlds" }
        assertTrue("played", c.done && c.placements.size == c.teamIds.size && c.teamIds.size == c.plannedTeams)
        assertEquals("nobody twice", c.teamIds.size, c.teamIds.toSet().size)
        val big = worlds.teamIds + w.comps.filter { it.season == 2027 && it.defKey == "mlbb:worlds:playin" }.flatMap { it.teamIds }
        assertTrue("nobody at both", c.teamIds.none { it in big })
        val pts = Coefficients.season(w, "mlbb", 2027)
        val leagues = c.teamIds.map { Coefficients.origin(w, c, it) }.distinct()
        assertEquals("a league behind every club", Wildcard.seats(w, "mlbb", 2027).keys, leagues.toSet())
        assertTrue("most of them scored: ${leagues.map { pts[it] }}", leagues.count { (pts[it] ?: 0.0) > 0 } * 2 > leagues.size)
        val home = Coefficients.origin(w, c, c.placements.first())
        assertEquals("the winner's league earned the most of them", leagues.maxOf { pts[it] ?: 0.0 }, pts[home] ?: 0.0, 1.5)
        assertTrue("news", w.news.any { "what ${c.short} was worth" in it.title && w.teams[c.placements.first()].name in it.body })
        val next = RegionReport.read(w, "mlbb").rows.single { it.league == home }
        assertTrue("its place is on the page: ${next.next}", next.next[2] > 0 && next.next[3] == 0)
        val r = Invariants.Report(); Invariants.season(w, 2027, false, r)
        assertTrue(r.violations.take(3).joinToString(), r.ok)
        BoxStore.clear()
    }
}
