package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.mgmt.YouthTrials
import dev.uem.em.model.*
import org.junit.Assert.*
import org.junit.Test

class YouthTrialsTest {
    @Test fun internationalFinalOnlyBetweenEligibleQualifiers() {
        TestData.init()
        val w=World("youth","test",Dates.day(2028,4,1),2028,listOf("lol"),userOrg=0)
        for (id in 0..4) w.players.add(Player(id,"A","B","P$id",Dates.day(2010,1,1),
            if (id<2) "KR" else "US","lol",listOf("mid"),dev.uem.em.model.Skills(DoubleArray(86){60.0}),DoubleArray(3){90.0}))
        w.players[4].teamId=1
        val rows=YouthTrials.evaluate(w)
        assertTrue(w.trials.isEmpty())
        repeat(2) { YouthTrials.publish(w,rows) }
        assertEquals(3,w.trials.size)
        val final=w.trials.single { it.region.isEmpty() }
        assertEquals(2,final.podium.size)
        assertTrue(final.podium.all { w.scouting[it]==70 })
        assertFalse(w.scouting.containsKey(4))
    }
}
