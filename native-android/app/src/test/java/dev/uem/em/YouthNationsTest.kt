package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.mgmt.YouthNations
import dev.uem.em.model.*
import dev.uem.em.titles.Catalogue
import org.junit.Assert.*
import org.junit.Test

class YouthNationsTest {
    @Test fun ageLimitsAndNoSeniorCaps() {
        TestData.init()
        val w=World("junior","test",Dates.day(2028,7,1),2028,listOf("lol"))
        for (cc in listOf("US","KR","CN")) for (role in Catalogue.get("lol").lineup)
            w.players.add(Player(w.players.size,"A","B","P",Dates.day(if(cc=="CN")2009 else 2011,1,1),
                cc,"lol",listOf(role),dev.uem.em.model.Skills(DoubleArray(86){60.0}),DoubleArray(3){90.0}))
        val cups=YouthNations.play(w)
        repeat(2) { YouthNations.publish(w,cups) }
        assertEquals(2,w.youthCups.size)
        assertEquals(2,cups.first().countries.size)
        assertEquals(3,cups.last().countries.size)
        assertEquals(3,cups.last().wins.sum())
        assertTrue(w.players.all { it.stats.isEmpty() && it.teamId<0 })
        assertTrue(w.squads.isEmpty())
    }
}
