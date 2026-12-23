package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Academies
import dev.uem.em.mgmt.Imports
import dev.uem.em.mgmt.Market
import dev.uem.em.model.League
import dev.uem.em.model.Org
import dev.uem.em.model.Player
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AcademyReviewTest {
    @Test fun quickRosterCheckMatchesEveryMissingPosition() {
        TestData.init()
        val w = World("roles", "test", Dates.day(2028, 3, 1), 2028, listOf("lol"))
        val team = Team(0, 0, "lol", "Club", "C", "KR")
        val roles = Catalogue.get("lol").lineup
        fun checkRoster() {
            val mains = team.roster.map { w.players[it] }.filter { !it.retired }.map { it.mainRole }
            val expected = roles.filter { it !in mains }
            assertEquals(expected, Market.missingRoles(w, team))
            assertEquals(expected.isNotEmpty(), Market.hasMissingRole(w, team))
        }
        checkRoster()
        for ((i, role) in roles.withIndex()) {
            w.players.add(Player(i, "A", "B", "p$i", 0, "KR", "lol", listOf(role, roles.last()),
                dev.uem.em.model.Skills(86), DoubleArray(3)))
            team.roster.add(i)
            checkRoster()
        }
        w.players.first().injuryUntil = w.day + 5
        checkRoster()
        w.players.last().retiredSeason = 2027
        checkRoster()
    }

    /** Four otherwise identical clubs, one eligible regional prospect every year. */
    @Test fun firstChoiceDoesNotBelongToTheFirstClubInTheDatabase() {
        TestData.init()
        fun picks(real: Boolean): List<Int> {
            val w = World("rotation", "test", Dates.day(2027, 11, 22), 2028, listOf("lol"))
            val league = League(0, "lol", "KR", 1, "Test", "T", real = real)
            w.leagues.add(league)
            repeat(4) { i ->
                w.orgs.add(Org(i, "Club $i", "C$i", "KR", "KR"))
                val club = Team(i * 2, i, "lol", "Club $i", "C$i", "KR", leagueId = league.id)
                league.teamIds.add(club.id)
                w.teams.add(club)
                w.teams.add(Team(club.id + 1, i, "lol", "Youth $i", "Y$i", "KR", parentId = club.id))
            }
            return List(4) { i ->
                w.season = 2028 + i
                w.day = Dates.day(w.season - 1, 11, 22)
                val p = Player(i, "Test", "Player", "p$i", Dates.day(2010, 1, 1), "KR", "lol",
                    listOf("mid"), dev.uem.em.model.Skills(86), DoubleArray(3), ca = 45.0, pa = 85.0)
                w.players.add(p)
                Academies.intake(w, listOf(p))
                assertEquals(1, w.teams.count { p.id in it.roster })
                w.teams[p.teamId].orgId
            }
        }
        assertEquals(listOf(0, 0, 0, 0), picks(real = true))
        val order = picks(real = false)
        assertEquals(order, picks(real = false))
        assertEquals("First choice by season: $order", 4, order.toSet().size)
    }

    @Test fun growthDayReviewDoesNotWaitForAClubsWeeklyTurn() {
        TestData.init()
        val w = WorldGen.create(TestData.source, "promotion", "A", Dates.day(2026, 11, 21), titles = listOf("lol"))
        val p = w.players.first { candidate ->
            val a = w.teams.getOrNull(candidate.teamId) ?: return@first false
            val club = w.teams.getOrNull(a.parentId) ?: return@first false
            a.active && club.active && club.kind.isEmpty() && candidate.loanFrom < 0 && !candidate.retired &&
                Imports.fitter(w, club)(candidate) && club.lineup.any { w.players.getOrNull(it)?.mainRole == candidate.mainRole }
        }
        val a = w.teams[p.teamId]
        val club = w.teams[a.parentId]
        p.birth = Dates.day(2008, 1, 1)
        p.injuryUntil = 0
        p.visaUntil = 0
        p.ca = club.roster.maxOf { w.players[it].ca } + 3.5
        w.day = Dates.day(w.season, 3, 1)
        assertTrue(Market.frozen(w))
        Market.daily(w)
        assertEquals(a.id, p.teamId)
        w.season++
        w.day = listOf(3, 4, 5).map { Dates.day(w.season, it, 1) }.first { (it + club.id) % 7 != 0 }
        assertFalse(Market.inWindow(w, club))
        Market.daily(w)
        assertEquals(club.id, p.teamId)
        assertTrue(p.id in club.roster && p.id !in a.roster)
    }
}
