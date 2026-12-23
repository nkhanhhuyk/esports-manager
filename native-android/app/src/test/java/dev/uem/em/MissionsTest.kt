package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.mgmt.*
import dev.uem.em.model.*
import org.junit.Assert.*
import org.junit.Test

class MissionsTest {
    @Test fun onlyPaysOnceAndFiltersCandidates() {
        TestData.init()
        val w=World("scout","test",Dates.day(2027,5,1),2027,listOf("lol"),userOrg=0)
        w.orgs.add(Org(0,"A","A","KR","KR"))
        for (id in 0..2) w.players.add(Player(id,"A","B","P$id",0,if(id==1)"US" else "KR","lol",
            listOf(if(id==2)"top" else "mid"),dev.uem.em.model.Skills(86),DoubleArray(3)))
        fun send()=Missions.send(w,"lol","KR",-1,-1,"mid",0)
        assertTrue(send())
        assertFalse(send())
        val m=w.missions.single()
        assertEquals(-1500.0,w.orgs[0].ledger.single().amount,.01)
        val found=Missions.search(w,m)
        assertEquals(listOf(0),found)
        Missions.deliver(w,m,found)
        assertFalse(m.complete)
        w.day=m.due
        repeat(2) { Missions.deliver(w,m,found) }
        assertTrue(m.complete)
        assertEquals(1,w.inbox.size)
    }
}
