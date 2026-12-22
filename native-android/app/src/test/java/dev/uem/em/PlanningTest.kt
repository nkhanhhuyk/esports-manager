package dev.uem.em

import dev.uem.em.mgmt.Planning
import dev.uem.em.model.*
import org.junit.Assert.*
import org.junit.Test

class PlanningTest {
    @Test fun projectionIsReadOnlyAndExpiredDealsRespondToScenario() {
        TestData.init()
        val w=World("plan","test",100,2027,listOf("lol"),userOrg=0)
        val org=Org(0,"A","A","KR","KR")
        w.orgs.add(org)
        val team=Team(0,0,"lol","A","A","KR")
        w.teams.add(team)
        org.teams.add(0)
        org.sponsors.add(Sponsor("Test",1000.0,2028))
        assertTrue(Planning.set(org,team,"Staff",50000))
        assertTrue(Planning.set(org,team,"Staff",45000))
        assertEquals(45000,org.budgets.single().annual)
        val before=org.balance
        val low=Planning.forecast(w,org,3,100,0,0)
        val high=Planning.forecast(w,org,3,100,100,0)
        assertEquals(low.first().cash,high.first().cash,.01)
        assertEquals(24000.0,high.last().cash-low.last().cash,.01)
        assertEquals(before,org.balance,.01)
        repeat(2) { Planning.capture(w) }
        assertEquals(1,org.valuations.size)
    }
}
