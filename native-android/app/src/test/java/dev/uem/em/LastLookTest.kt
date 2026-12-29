package dev.uem.em

import dev.uem.em.comp.RegionalCalendar
import dev.uem.em.core.Dates
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Ambitions
import dev.uem.em.mgmt.Extras
import dev.uem.em.mgmt.Market
import dev.uem.em.model.Player
import dev.uem.em.model.Team
import dev.uem.em.sim.Lineups
import dev.uem.em.titles.Catalogue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * On most days of a window a club looks for somebody better at its weakest position only. On one of the last three it goes through all of
 * them, so that a good player without a club, whom it would start and can pay, does not stay without one until the next window.
 */
class LastLookTest {
    @Test
    fun aClubGoesThroughAllItsPositionsBeforeItsWindowCloses() {
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, "last-look", "L", Dates.day(2026, 11, 21), titles = listOf("lol"))
        w.firstSeason = w.season - 1 // past the first season's freeze
        w.day = Dates.day(w.season, 1, 1)
        val t = Catalogue.get("lol")
        // Two clubs with a player of their own at every position, a substitute (without one a club signs whoever there is) and money;
        // nobody else is in the market, and nobody is without a club yet.
        val clubs = w.teams.filter { c -> c.active && c.kind.isEmpty() && c.nationalOf.isEmpty() && c.parentId < 0 && c.leagueId >= 0 && w.leagues[c.leagueId].tier == 1 && !w.isUserTeam(c.id) &&
            Lineups.ensure(w, c).let { l -> l.size == t.teamSize && l.withIndex().all { (i, id) -> id >= 0 && w.players[id].mainRole == t.lineup[i] } } && c.roster.size <= t.teamSize + 1 }.take(2)
        assertEquals(2, clubs.size)
        for (c in clubs) while (c.roster.size < t.teamSize + 1) w.players.first { it.teamId < 0 && !it.retired && it.titleId == "lol" }.let { it.teamId = c.id; it.ca = 40.0; c.roster.add(it.id) }
        w.teams.forEach { if (it !in clubs) it.active = false }
        w.players.forEach { if (it.teamId < 0) it.retiredSeason = w.season }
        clubs.forEach { w.orgs[it.orgId].balance = 200_000_000.0 }
        // (The first position is by far the weakest, the last one the strongest.)
        for (c in clubs) c.lineup.forEachIndexed { i, id -> w.players[id].ca = 50.0 + i * 5 }
        val used = clubs.flatMap { it.roster }.toHashSet()
        fun own(c: Team, slot: Int) = Extras.selectionScore(w, w.players[c.lineup[slot]])
        /** Somebody of the club's own country who plays there, is clearly better than its starter and has no club. */
        fun star(c: Team, slot: Int): Player {
            val home = w.players[c.roster.first()].nat
            val p = w.players.first { it.titleId == "lol" && !it.retired && it.teamId >= 0 && it.mainRole == t.lineup[slot] && it.nat == home && Dates.ageAt(it.birth, w.day) in 18..25 && used.add(it.id) }
            w.teams[p.teamId].roster.remove(p.id); p.teamId = -1
            p.ca = 88.0
            return p
        }
        fun last(c: Team) = RegionalCalendar.closes(w, c) - c.id % 3

        // One club, one good player, and that at its strongest position: overlooked until the last look.
        val a = clubs[0]; clubs[1].active = false
        val strong = t.lineup.lastIndex
        val one = star(a, strong)
        assertTrue("${one.handle} is better than the starter", Extras.selectionScore(w, one) > own(a, strong) + 5)
        w.day = last(a) - 1
        assertTrue("the window is open", Market.inWindow(w, a))
        assertTrue("${one.handle} would come", Ambitions.acceptsOffer(w, one, a, Market.asking(w, a, one)))
        Market.daily(w)
        assertEquals("a usual day: only the weakest position", -1, one.teamId)
        w.day++
        Market.daily(w)
        assertEquals("the last look: every position", a.id, one.teamId)
        assertTrue("in the squad", one.id in a.roster)

        // Good players for all five positions: two of them on that day (and a third if the club looks the usual way as well).
        val b = clubs[1]; a.active = false; b.active = true
        val five = t.lineup.indices.map { star(b, it) }
        w.day = last(b)
        Market.daily(w)
        val signed = five.filter { it.teamId == b.id }
        println("LASTLOOK ${a.name} ${one.handle} (${t.lineup[strong]}); ${b.name} ${signed.map { it.mainRole }}, squad ${b.roster.size}")
        assertTrue("two or three on one day: ${signed.size}", signed.size in 2..3)
        assertTrue("squad of ${b.roster.size}", b.roster.size <= t.teamSize + 3)
    }
}
