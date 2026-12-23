package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Supporters
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Fan bases grow toward their organisation's market and level off there. Before, a club winning most of its games
 * gained about a third more casual fans every year without end, and merchandise, fan events and streams follow fans:
 * the richest organisation of a 24-season run went from 57.5 M in 2038 to 489 M in 2050.
 */
class FanMarketTest {
    @Test
    fun fansLevelOffAtTheMarket() {
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, "fans", "F", Dates.day(2026, 11, 21))
        val org = w.orgs[w.teams.first { it.titleId == "lol" && it.name == "T1" }.orgId]
        Supporters.ensure(org)
        val start = org.fans
        val market = Supporters.market(w, org)
        val log = StringBuilder("${org.name}: ${start.toLong()} fans at the start, market ${market.toLong()}\n")
        assertTrue("a new organisation starts well below its market ($start of $market)", start < market * 0.7)
        // Every organisation starts below its market (no fan base shrinks on a new career).
        val over = w.orgs.filter { o -> o.teams.any { w.teams[it].active } }.filter { o -> Supporters.ensure(o); o.fans > Supporters.market(w, o) }
        assertTrue("organisations above their market at the start: ${over.take(5).map { it.name }}", over.isEmpty())
        // 24 seasons of winning nearly everything: rivalry wins every week, streams, a fan event every few months.
        for (m in 1..24 * 12) {
            Supporters.monthlyFor(w, org, 0.35)
            repeat(8) { Supporters.scale(w, org, 0.003) }
            repeat(4) { Supporters.scale(w, org, 0.0016) }
            if (m % 4 == 0) Supporters.add(w, org, 0, org.fans * 0.02)
            if (m % 12 == 0) log.append("year ${m / 12}: ${org.fans.toLong()}\n")
        }
        println(log)
        assertTrue("the fan base grew (${org.fans} from $start)", org.fans > start * 1.5)
        assertTrue("the fan base stays within its market (${org.fans} of $market)", org.fans <= market * 1.02)
        // A career from before the ceiling: twenty times the market settles back within a few seasons.
        Supporters.setTotal(org, market * 20)
        repeat(6 * 12) { Supporters.monthlyFor(w, org, 0.0) }
        assertTrue("an old fan base far above the market fades (${org.fans / market}× after six years)", org.fans < market * 3)
        assertTrue("…but does not collapse below it (${org.fans / market}×)", org.fans > market * 0.9)
    }
}
