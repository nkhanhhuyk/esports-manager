package dev.uem.em

import dev.uem.em.comp.*
import dev.uem.em.core.Dates
import dev.uem.em.gen.WorldGen
import org.junit.Test
import org.junit.Assert.*

class RegionReportTest {
    @Test fun twoBonusesAndSharedReviewInputs() {
        TestData.init()
        val w = WorldGen.create(TestData.source, "region", "Report", Dates.day(2026,11,21))
        for (title in w.titles) {
            val r = RegionReport.read(w, title)
            assertTrue(title, r.rows.isNotEmpty() && r.rows.all { it.link >= 0 })
            assertTrue(title, r.rows.zipWithNext().all { it.first.score >= it.second.score })
            assertTrue(title, r.rows.sumOf { it.places.last() } > 0)
        }
        val r = RegionReport.read(w, "lol")
        val first = r.rows.first()
        for (id in r.events.take(2)) w.comps[id].apply {
            placements.add(w.leagues[first.league].teamIds.first())
            status = 2
        }
        val after = RegionReport.read(w, "lol").rows.first { it.league == first.league }
        assertEquals(first.places.last() + 2, after.places.last())
        assertEquals(2, after.bonuses.size)
        assertEquals(1 + .2 * after.strength + .15 * after.prestige, after.score, 1e-8)
    }
}
