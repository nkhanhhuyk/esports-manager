package dev.uem.em

import dev.uem.em.mgmt.*
import dev.uem.em.model.*
import org.junit.Assert.*
import org.junit.Test

class AffiliatesTest {
    @Test fun grantAndReportsExpireAfterOneSeason() {
        val w=World("aff","test",100,2028,listOf("lol"),userOrg=0)
        val a=Team(0,0,"lol","One","A","KR")
        val b=Team(1,1,"lol","Two","B","KR",kind=Circuits.AMATEUR)
        w.teams.addAll(listOf(a,b))
        repeat(2) { w.orgs.add(Org(it,"Club","C","KR","KR")) }
        val cash=w.orgs.sumOf { it.balance }
        assertTrue(Affiliates.connect(w,a,b))
        assertFalse(Affiliates.connect(w,a,b))
        assertEquals(cash,w.orgs.sumOf { it.balance },.01)
        b.roster.add(10)
        Affiliates.weekly(w)
        assertEquals(65,w.scouting[10])
        w.season++
        b.roster.add(20)
        Affiliates.weekly(w)
        assertNull(w.scouting[20])
    }
}
