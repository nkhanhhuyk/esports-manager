package dev.uem.em

import dev.uem.em.comp.Season
import dev.uem.em.core.Dates
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Academies
import dev.uem.em.mgmt.Ambitions
import dev.uem.em.mgmt.Career
import dev.uem.em.mgmt.Circuits
import dev.uem.em.mgmt.Deals
import dev.uem.em.mgmt.Imports
import dev.uem.em.mgmt.Market
import dev.uem.em.mgmt.SalaryCap
import dev.uem.em.model.LeagueRules
import dev.uem.em.model.Player
import dev.uem.em.model.Team
import dev.uem.em.model.World
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Whoever has agreed to join on 1 January comes on 1 January (30 Dec 2026). Two things undid agreements: a hard cap the league decided for the new season,
 * counted with the wages of players whose contracts had just ended, and other clubs (an amateur club going up) that signed a player already promised.
 */
class AgreedMovesTest {
    /** A League of Legends career in December 2027, between the seasons: T1 with six players whose contracts end [stay] seasons later. */
    private class Case(val w: World, val t1: Team, val free: Player)
    private fun december(stay: Int): Case {
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, "agreed", "A", Dates.day(2026, 11, 21), titles = listOf("lol"))
        w.season = 2027; w.day = Dates.day(2027, 12, 5)
        val t1 = w.teams.first { it.titleId == "lol" && it.name == "T1" }
        w.userOrg = t1.orgId; w.spectator = false; Career.setupBoard(w); w.orgs[t1.orgId].balance += 50_000_000.0
        for (id in t1.roster) w.players[id].contractEnd = 2027 + stay
        assertTrue("between the seasons", Season.over(w))
        val free = w.players.filter { it.titleId == "lol" && Deals.free(it) && it.ca > 50 && Imports.blocks(w, t1, it) == null }.sortedByDescending { it.ca }
            .first { Ambitions.refusal(w, it, t1, Market.asking(w, t1, it) * 1.5, false) == null }
        return Case(w, t1, free)
    }
    private fun Case.rule(season: Int, cap: String, amount: Double) { w.leagueRules.add(LeagueRules(t1.leagueId, season, cap = cap, capAmount = amount, imports = 2)) }
    private fun Case.offer() = Market.offerContract(w, free.id, t1.id, Market.asking(w, t1, free) * 1.5, 2)
    private fun Case.newYear() { w.season = 2028; w.day = Dates.day(2028, 1, 1); Deals.executePreContracts(w) }

    @Test
    fun onlyWhoStaysCountsUnderAHardCap() {
        // Everybody's contract ends: there is room, although today's wages fill the cap.
        december(0).run {
            val full = SalaryCap.payroll(w, t1); rule(2027, SalaryCap.HARD, full); rule(2028, SalaryCap.HARD, full)
            offer().let { assertTrue(it.text, it.ok && "joins on 1 January" in it.text) }
            newYear()
            assertEquals("they came", t1.id, free.teamId); assertTrue(free.id in t1.roster); assertEquals(2029, free.contractEnd)
        }
        // Everybody stays: the club is told before anybody agrees.
        december(2).run {
            val full = SalaryCap.payroll(w, t1); rule(2027, SalaryCap.HARD, full); rule(2028, SalaryCap.HARD, full)
            val no = offer()
            assertFalse(no.ok); assertTrue(no.text, "hard salary cap" in no.text && "for 2028" in no.text)
            assertEquals(-1, free.preContractTeam)
        }
    }

    @Test
    fun aCapDecidedForTheNewSeasonUndoesNothing() {
        december(2).run {
            rule(2027, SalaryCap.NONE, 0.0)
            offer().let { assertTrue(it.text, it.ok) }
            rule(2028, SalaryCap.HARD, SalaryCap.payroll(w, t1) * 0.8)
            newYear()
            assertEquals("agreed before there was a cap", t1.id, free.teamId)
            assertTrue(w.inbox.none { "void" in it.subject })
        }
        // Under the same cap in both seasons: whoever extended the others after agreeing has no room left, and is told why.
        december(0).run {
            val full = SalaryCap.payroll(w, t1); rule(2027, SalaryCap.HARD, full); rule(2028, SalaryCap.HARD, full)
            offer().let { assertTrue(it.text, it.ok) }
            for (id in t1.roster) w.players[id].contractEnd = 2029
            newYear()
            assertEquals(-1, free.teamId); assertEquals(-1, free.preContractTeam)
            assertTrue(w.inbox.last { "void" in it.subject }.let { free.handle in it.subject && "hard salary cap" in it.body })
        }
    }

    @Test
    fun nobodyElseSignsThem() {
        december(0).run {
            offer().let { assertTrue(it.text, it.ok) }
            assertFalse("promised", Deals.free(free)); assertFalse("no academy takes them", Academies.canSign(w, free))
            assertTrue("nor any club that looks for the best free agent", Market.bestForRole(w, "lol", free.mainRole)?.id != free.id)
            // An amateur club goes up: its players sign with it, but not the one who has agreed to come to T1.
            Circuits.ensure(w)
            val club = w.teams.first { t -> t.titleId == "lol" && t.active && t.kind == Circuits.AMATEUR && t.roster.count { Deals.free(w.players[it]) } >= 5 }
            if (free.id !in club.roster) club.roster.add(free.id)
            val others = club.roster.filter { it != free.id && Deals.free(w.players[it]) }
            val league = w.leagues.first { it.titleId == "lol" && it.tier == 2 && !it.academy && it.until == 0 }
            Circuits.promote(w, club, league, "promoted from the amateur circuit")
            assertTrue("the others sign", others.isNotEmpty() && others.all { w.players[it].teamId == club.id })
            assertTrue("they do not", free.teamId < 0 && free.id !in club.roster && free.preContractTeam == t1.id)
            newYear()
            assertEquals(t1.id, free.teamId)
        }
    }
}
