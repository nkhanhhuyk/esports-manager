package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Academies
import dev.uem.em.mgmt.Market
import dev.uem.em.model.CompStats
import dev.uem.em.model.CompTier
import dev.uem.em.model.Player
import dev.uem.em.model.SeasonLine
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.sim.Lineups
import dev.uem.em.sim.Ratings
import dev.uem.em.titles.Catalogue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * An academy player who comes up and plays well stays up (the owner, 30 Dec 2026: a support came up for the MSI, won it as its MVP with a rating of 1.29 over 28 games,
 * and played for the academy again two weeks later).
 */
class CallUpStarsTest {
    private val t get() = Catalogue.get("lol")

    private fun world(): World {
        TestData.init(); BoxStore.clear(); BoxStore.store = null
        return WorldGen.create(TestData.source, "stars", "S", Dates.day(2027, 3, 1), titles = listOf("lol")).also { Academies.fillAll(it) }
    }
    private fun eff(p: Player, role: String) = Ratings.effectiveness(p, t, t.role(role))
    private class Case(val team: Team, val academy: Team, val regular: Player, val kid: Player, val gap: Double)

    /** A club whose regular at a position is clearly better than the academy player who comes up for them. */
    private fun case(w: World, not: Set<Int> = emptySet(), gap: ClosedFloatingPointRange<Double> = 5.0..13.0): Case {
        for (team in w.teams) {
            if (!team.active || team.parentId >= 0 || team.nationalOf.isNotEmpty() || team.kind.isNotEmpty() || team.leagueId < 0 || team.id in not || w.isUserTeam(team.id)) continue
            val academy = Academies.of(w, team) ?: continue
            val lineup = Lineups.ensure(w, team)
            for ((i, id) in lineup.withIndex()) {
                val regular = w.players.getOrNull(id) ?: continue; val role = t.lineupRoles[i].id
                if (regular.mainRole != role || team.roster.any { it != id && role in w.players[it].roles.take(2) }) continue
                val kid = academy.roster.map { w.players[it] }.firstOrNull { it.mainRole == role && Lineups.available(w, it) && Dates.ageAt(it.birth, w.day) >= t.minAge && eff(regular, role) - eff(it, role) in gap } ?: continue
                return Case(team, academy, regular, kid, eff(regular, role) - eff(kid, role))
            }
        }
        throw AssertionError("no club with such a gap")
    }
    private fun line(w: World, p: Player, team: Team, games: Int, rating: Double, mvps: Int) =
        SeasonLine(w.season, "lol", team.id, games, games * 2 / 3, games - games * 2 / 3, games * rating, mvps).also { p.stats.add(it) }
    private fun up(w: World, c: Case) { c.regular.injuryUntil = w.day + 20; assertTrue(Academies.callUp(w, c.kid, c.team, c.regular.id, false).ok) }
    private fun back(w: World, c: Case) { w.day += 14; c.regular.injuryUntil = w.day; Academies.callUpsDaily(w) }

    @Test fun whoeverPlayedWellStaysAndStarts() {
        val w = world(); val c = case(w)
        // The regular's season so far: solid. Then they are out, and the kid plays like this player of the owner's did.
        line(w, c.regular, c.team, 30, 1.04, 1); up(w, c); line(w, c.kid, c.team, 28, 1.29, 4)
        // (An international of this season, won with them as its MVP.)
        val cup = w.comps.first { it.season == w.season && it.tier == CompTier.INTERNATIONAL }
        cup.status = 2; cup.mvp = c.kid.id; cup.pstats[c.kid.id] = CompStats(c.team.id, gp = 28)
        val merit = Lineups.merit(w, c.team, c.kid)!!
        assertTrue("$merit", merit > 10)
        back(w, c)
        println("STARS ${c.team.name}: ${c.kid.handle} for ${c.regular.handle}, %.1f behind; merit %.1f".format(c.gap, merit))
        assertEquals("still with the first team", c.team.id, c.kid.teamId); assertEquals("for good", -1, c.kid.callUpFrom)
        assertEquals("promoted", c.kid.career.last().type)
        val news = w.news.last { it.title == "${c.team.name} keep ${c.kid.handle}" }
        println("STARS ${news.title} | ${news.body}")
        assertTrue(news.body, news.body.contains("28 games, average rating 1.29, ${cup.name} MVP"))
        // And they keep the place while they play better than the regular did.
        val slot = t.lineupRoles.indexOfFirst { it.id == c.regular.mainRole }
        if (c.gap < merit - (Lineups.merit(w, c.team, c.regular) ?: 0.0)) assertEquals("starts", c.kid.id, Lineups.auto(w, c.team)[slot])
        // The next season starts from nothing: ability decides again until both have played.
        w.season++
        assertNull(Lineups.merit(w, c.team, c.kid)); assertEquals(c.regular.id, Lineups.auto(w, c.team)[slot]); w.season--
    }

    @Test fun anAveragePlayerGoesBack() {
        val w = world(); val c = case(w)
        line(w, c.regular, c.team, 30, 1.04, 1); up(w, c); line(w, c.kid, c.team, 12, 0.98, 0)
        back(w, c)
        assertEquals("back to the academy", c.academy.id, c.kid.teamId); assertEquals("back to the academy", c.kid.career.last().type)
        // Two good games are not enough to tell.
        val d = case(w, setOf(c.team.id))
        up(w, d); line(w, d.kid, d.team, 2, 1.6, 1); assertNull(Lineups.merit(w, d.team, d.kid)); back(w, d)
        assertEquals(d.academy.id, d.kid.teamId)
    }

    @Test fun aSubstituteWinsThePlace() {
        // Two of one position in the first team: whoever plays clearly better this season starts, one good game changes nothing.
        val w = world(); val c = case(w, gap = 2.0..6.0)
        assertTrue(Academies.callUp(w, c.kid, c.team, -1, true).ok)
        val slot = t.lineupRoles.indexOfFirst { it.id == c.regular.mainRole }
        assertEquals("the better one", c.regular.id, Lineups.auto(w, c.team)[slot])
        val mine = line(w, c.kid, c.team, 3, 1.5, 1); val theirs = line(w, c.regular, c.team, 25, 0.96, 0)
        assertEquals("three games", c.regular.id, Lineups.auto(w, c.team)[slot])
        mine.gp = 20; mine.ratingSum = 20 * 1.2; mine.mvps = 3
        assertEquals("twenty games", c.kid.id, Lineups.auto(w, c.team)[slot])
        // The regular plays well again: back to them.
        theirs.gp = 60; theirs.ratingSum = 60 * 1.16; theirs.mvps = 8; mine.gp = 30; mine.ratingSum = 30 * 1.08
        assertEquals("the regular", c.regular.id, Lineups.auto(w, c.team)[slot])
    }

    @Test fun yourClubKeepsAStarWithoutAWord() {
        val w = world(); val c = case(w)
        w.userOrg = c.team.orgId
        line(w, c.regular, c.team, 30, 1.04, 1); up(w, c); val kid = line(w, c.kid, c.team, 28, 1.29, 4)
        c.team.manualLineup = true; c.team.lineup = Lineups.choose(w, c.team, c.team.roster.map { w.players[it] }.filter { it.id != c.kid.id }); assertFalse(c.kid.id in c.team.lineup)
        back(w, c)
        assertEquals("you are asked first", c.team.id, c.kid.teamId); assertTrue(c.kid.callUpFrom >= 0)
        val ask = w.inbox.last { it.subject == "${c.regular.handle} is back: keep ${c.kid.handle}?" }
        println("STARS ${ask.body}"); assertTrue(ask.body, ask.body.endsWith("without a decision they stay, they have earned it."))
        w.day += 14; Academies.callUpsDaily(w)
        assertEquals("kept", c.team.id, c.kid.teamId); assertEquals(-1, c.kid.callUpFrom); assertNotNull(w.inbox.lastOrNull { it.subject == "${c.kid.handle} stays with the main team" })
        assertEquals(28, kid.gp)
    }
}
