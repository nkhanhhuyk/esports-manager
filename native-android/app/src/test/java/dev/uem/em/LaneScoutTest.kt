package dev.uem.em

import dev.uem.em.mgmt.LaneScout
import dev.uem.em.model.*
import dev.uem.em.sim.Early
import dev.uem.em.titles.Catalogue
import org.junit.Assert.*
import org.junit.Test

class LaneScoutTest {
    @Test fun rolesRatherThanLineOrderAndMissingSecondMark() {
        TestData.init()
        val t = Catalogue.get("lol")
        val s = LaneScout(8, t)
        val lines = listOf(Line(9, 1, t.lineup.first(), s = doubleArrayOf()), Line(2, 0, t.lineup.first(), s = doubleArrayOf()))
        val e = intArrayOf(1,600,900,1,0,1,0,0,1,1,0,0, 900,12,0,-1,-1,-1, 500,14,0,-1,-1,-1)
        s.add(GameRecord(1, 700, "", lines = lines, early = e), 1)
        assertEquals(1, s.games)
        assertEquals(100.0, s.rate(Early.T_FB)!!, 0.0)
        assertEquals(0.0, s.rate(Early.T_FT)!!, 0.0)
        assertEquals(1, s.lanes[0][0].ahead)
        assertEquals(400.0, s.lanes[0][0].gold, 0.0)
        assertEquals(-2.0, s.lanes[0][0].cs, 0.0)
        assertEquals(0, s.lanes[1][0].n)
    }
}
