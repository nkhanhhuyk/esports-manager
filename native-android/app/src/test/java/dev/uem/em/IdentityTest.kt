package dev.uem.em

import dev.uem.em.mgmt.*
import dev.uem.em.model.*
import org.junit.Assert.*
import org.junit.Test

class IdentityTest {
    @Test fun budgetFansReactToFeesAndTheStrategyLastsOneSeason() {
        TestData.init()
        val w=World("identity","test",100,2027,listOf("lol"),userOrg=0)
        val o=Org(0,"One","A","KR","KR",teams=mutableListOf(0))
        w.orgs.add(o)
        val t=Team(0,0,"lol","A","A","KR")
        w.teams.add(t)
        assertTrue(Identity.choose(w,o,"moneyball"))
        assertFalse(Identity.choose(w,o,"brand"))
        val before=o.fans
        val p=Player(0,"A","B","P",0,"KR","lol",listOf("mid"),dev.uem.em.model.Skills(86),DoubleArray(3))
        Identity.move(w,p,null,t,200000.0)
        assertTrue(o.fans<before)
        assertEquals(0,o.reactionPlayer)
        w.season++
        assertTrue(Identity.choose(w,o,"brand"))
    }
}
