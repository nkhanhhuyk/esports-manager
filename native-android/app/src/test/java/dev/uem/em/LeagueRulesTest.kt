package dev.uem.em

import dev.uem.em.comp.Progress
import dev.uem.em.comp.Stages
import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Economy
import dev.uem.em.mgmt.Market
import dev.uem.em.mgmt.SalaryCap
import dev.uem.em.model.CompTier
import dev.uem.em.model.StageType
import dev.uem.em.ui.RuleBook
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * League rules: every league's regular season is a double round robin, single-elimination playoffs play a third-place
 * match that decides third, every league has a salary cap rule each season (none, soft with a luxury tax, or hard), a hard
 * cap stops signings that go over it, the luxury tax is collected and shared, prize money reaches every team, stage MVPs
 * exist, and the rule book lists the year's rules.
 */
class LeagueRulesTest {
    @Test
    fun capsTaxAndRuleBook() {
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, "rules", "R", Dates.day(2026, 11, 21))
        w.simDetail = "fast"
        // Every professional league has rules for the season, with consistent amounts.
        val leagues = w.leagues.filter { SalaryCap.applies(w, it, w.season) }
        assertTrue(leagues.isNotEmpty())
        val kinds = HashMap<String, Int>()
        for (lg in leagues) {
            val r = SalaryCap.rules(w, lg.id, w.season)
            assertNotNull("${lg.short}: rules for ${w.season}", r); r!!
            kinds.merge(r.cap, 1, Int::plus)
            if (r.cap == SalaryCap.NONE) assertEquals(0.0, r.capAmount, 0.0)
            else { assertTrue("${lg.short}: a cap amount", r.capAmount > 0); assertTrue("${lg.short}: a tax", r.taxRate > 0 && r.taxLine > 0 && r.taxLine <= r.capAmount) }
        }
        println("Salary cap rules: $kinds over ${leagues.size} leagues")
        assertTrue("LCK starts with a soft cap", leagues.filter { it.short == "LCK" }.all { SalaryCap.rules(w, it.id, w.season)!!.cap == SalaryCap.SOFT })

        // A hard cap stops a signing that takes the payroll over it.
        val team = w.teams.first { it.active && it.leagueId >= 0 && it.kind.isEmpty() && it.nationalOf.isEmpty() && SalaryCap.rules(w, it.leagueId, w.season) != null && it.roster.size < dev.uem.em.mgmt.Deals.maxRoster(it.titleId) }
        val r = SalaryCap.rules(w, team.leagueId, w.season)!!
        r.cap = SalaryCap.HARD; r.capAmount = SalaryCap.payroll(w, team) + 1000.0; r.taxLine = r.capAmount * 0.9; r.taxRate = 0.5
        val fa = w.players.first { it.teamId < 0 && !it.retired && it.titleId == team.titleId }
        assertNotNull("over the hard cap", SalaryCap.blocks(w, team, 50_000.0))
        assertEquals("under it", null, SalaryCap.blocks(w, team, 500.0))
        w.userOrg = team.orgId
        val firstSeason = w.firstSeason; w.firstSeason = 0
        w.day = Dates.day(w.season, 12, 1)
        val reply = Market.offerContract(w, fa.id, team.id, 60_000.0, 1)
        assertTrue("the offer is refused: ${reply.text}", !reply.ok && reply.text.contains("hard salary cap"))
        w.userOrg = -1; w.firstSeason = firstSeason

        // The luxury tax: the clubs over the line pay, the clubs under it share it all.
        val lg = w.leagues[team.leagueId]
        val pays = lg.teamIds.map { w.teams[it] }.filter { it.active && it.leagueId == lg.id }.map { SalaryCap.payroll(w, it) }.sorted()
        r.cap = SalaryCap.SOFT; r.capAmount = pays[pays.size / 2]; r.taxLine = r.capAmount; r.taxRate = 1.0; r.taxCollected = 0.0
        val before = lg.teamIds.associateWith { w.orgs[w.teams[it].orgId].balance }
        SalaryCap.seasonEnd(w)
        assertTrue("tax collected", r.taxCollected > 0)
        val paid = w.capTax.filterKeys { it.startsWith("${w.season}:") }.values
        assertEquals("what is paid is shared", paid.filter { it > 0 }.sum(), -paid.filter { it < 0 }.sum(), 1.0)
        assertTrue("balances moved", lg.teamIds.any { abs(w.orgs[w.teams[it].orgId].balance - before[it]!!) > 1 })

        // The rule book lists the league's rules for the year.
        val split1 = w.comps.first { it.leagueId == lg.id && it.season == w.season && it.split == 1 }
        val lines = RuleBook.lines(w, w.comps.filter { it.leagueId == lg.id && it.season == w.season })
        assertTrue(lines.any { it.key == "draft" }); assertTrue(lines.any { it.key == "cap" && it.value.startsWith("Soft") }); assertTrue(lines.any { it.key == "tax" })
        println("Rule book ${split1.name}:\n" + lines.joinToString("\n") { "  ${it.label}: ${it.value}" })

        // Next season's rules carry over (or change, with a note).
        SalaryCap.plan(w, w.season + 1)
        for (l in leagues) assertNotNull(SalaryCap.rules(w, l.id, w.season + 1))
    }

    @Test
    fun doubleRoundRobinThirdPlaceMvpsAndPrizes() {
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, "rules2", "R", Dates.day(2026, 11, 21))
        w.simDetail = "fast"
        // Every league split's regular season is a double round robin (each pair meets twice).
        val splits = w.comps.filter { it.season == w.season && it.tier == CompTier.LEAGUE && it.split > 0 && it.stages.isNotEmpty() }
        assertTrue(splits.isNotEmpty())
        for (c in splits) {
            val first = c.stages.first()
            if (first.type == StageType.RR || first.type == StageType.DRR) assertEquals("${c.name}: double round robin", StageType.DRR, first.type)
        }
        // Play until the first splits are over.
        while (w.day < Dates.day(w.season, 4, 20)) Advance.run(w, 20)
        val done = w.comps.filter { it.season == w.season && it.done && it.leagueId >= 0 && it.split == 1 }
        assertTrue("first splits finished", done.isNotEmpty())
        var thirds = 0
        for (c in done) {
            // Regular season: every pair met twice.
            val rs = c.stages.first()
            if (rs.type == StageType.DRR) {
                val n = rs.teamIds.size
                assertEquals("${c.name}: each pair twice", n * (n - 1), rs.fixtureIds.size)
            }
            for ((si, st) in c.stages.withIndex()) {
                if (st.type != StageType.SINGLE_ELIM || st.teamIds.size < 4) continue
                val third = st.bracket.firstOrNull { it.id == Stages.THIRD }
                assertNotNull("${c.name} ${st.name}: a third-place match", third); third!!
                assertTrue("${c.name}: the third-place match was played", third.winner >= 0)
                assertEquals("${c.name}: its winner is third in the stage", third.winner, Stages.placements(w, st).getOrNull(2))
                thirds++
                assertTrue("${c.name}: a ${st.name} MVP", Progress.stageMvp(w, c, si) >= 0)
            }
            assertTrue("${c.name}: per-stage stats", c.stageStats.isNotEmpty())
            if (c.stages.size >= 2) assertTrue("${c.name}: a regular season MVP", Progress.stageMvp(w, c, 0) >= 0)
        }
        println("Third-place matches played: $thirds in ${done.size} splits")
        assertTrue(thirds > 0)
        // Prize money: every team gets a share, the champion more than last but within a flatter range.
        val sh = Economy.prizeShares(10)
        assertEquals(1.0, sh.sum(), 1e-6)
        assertTrue(sh.all { it > 0 }); assertTrue("flatter than winner-takes-most", sh.first() / sh.last() < 5)
    }
}
