package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Extras
import dev.uem.em.mgmt.Nations
import dev.uem.em.model.SquadArchive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The owner's report of 22 Dec 2026: Singapore's League of Legends team page showed one squad selection (its 2027
 * continental qualifier) in a 2035 career, and no Year list, although Singapore played later events. The selectors
 * named a squad for each event, but a smaller nation's squad for a continental qualifier (outside the event's twelve
 * strongest nations, not the user's and not followed) was neither announced nor recorded. Every squad is now recorded
 * (the unannounced ones marked minor: no news, inbox or social posts) and the team page lists every year.
 */
class SmallNationSquadTest {
    @Test fun aSmallNationsQualifierSquadIsRecordedButNotAnnounced() {
        TestData.init()
        val w = WorldGen.create(TestData.source, "smallnation", "N", Dates.day(2026, 11, 21), titles = listOf("lol"))
        w.userOrg = -1
        w.followed.clear()
        // Fourteen nations' teams for one continental qualifier; the weakest is outside the strongest twelve.
        val nats = w.players.filter { it.titleId == "lol" && !it.retired }.groupingBy { it.nat }.eachCount().entries
            .filter { it.value >= 5 }.sortedByDescending { it.value }.map { it.key }.take(14)
        assertEquals("enough nations in the test world", 14, nats.size)
        val comp = w.comps.first { it.titleId == "lol" }
        comp.entrants = listOf("continent:Asia:test")
        val teams = nats.map { Extras.nationalTeam(w, "lol", it) }
        teams.forEachIndexed { i, t -> t.squadFor = comp.id; t.elo = 1800.0 - i * 20 }
        val small = teams.last()
        val strong = teams.first()

        fun record(team: dev.uem.em.model.Team) {
            val picked = w.players.filter { it.titleId == "lol" && !it.retired && team.nationalOf in it.nats() }.take(5)
            assertEquals(5, picked.size)
            Nations.record(w, Nations.Result(team, comp.id, picked, picked.associate { it.id to it.mainRole }, emptySet(), 5,
                emptyList(), picked.map { it.id }, emptyList(), emptyList()))
        }
        val news0 = w.news.size
        record(small)
        val pick = w.squads.lastOrNull { it.teamId == small.id }
        assertTrue("the small nation's squad is recorded", pick != null)
        assertTrue("and marked as not announced", pick!!.minor)
        assertEquals("no news story for it", news0, w.news.size)
        assertEquals("its year is listed on the team page", listOf(Dates.year(w.day)), SquadArchive.years(w, small.id))
        assertEquals("and the squad reads back", listOf(pick), SquadArchive.of(w, small.id, Dates.year(w.day)))

        record(strong)
        val strongPick = w.squads.last { it.teamId == strong.id }
        assertFalse("a strong nation's squad is announced as before", strongPick.minor)
        assertEquals("with its news story", news0 + 1, w.news.size)

        // Packed with the season's end two years later and read back (the minor mark kept).
        w.season = Dates.year(w.day) + 2
        SquadArchive.packOld(w)
        SquadArchive.clear()
        val back = SquadArchive.of(w, small.id, Dates.year(pick.day))
        assertEquals(1, back.size)
        assertTrue(back[0].minor)
        assertEquals(pick.players, back[0].players)
    }
}
