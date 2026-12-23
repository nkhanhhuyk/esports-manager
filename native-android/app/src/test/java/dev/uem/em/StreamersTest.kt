package dev.uem.em

import dev.uem.em.mgmt.*
import dev.uem.em.model.*
import org.junit.Assert.*
import org.junit.Test

class StreamersTest {
    @Test fun aRetiredCreatorRetainsThePlayerLink() {
        TestData.init()
        val w=World("streams","test",100,2027,listOf("lol"),userOrg=0)
        val org=Org(0,"A","A","KR","KR",teams=mutableListOf(0))
        w.orgs.add(org)
        w.teams.add(Team(0,0,"lol","A","A","KR",roster=mutableListOf(0)))
        val p=Player(0,"A","B","C",0,"KR","lol",listOf("mid"),dev.uem.em.model.Skills(86),DoubleArray(3),teamId=0,rep=85.0)
        w.players.add(p)
        repeat(12) { Streamers.grow(w,org) }
        assertTrue(p.followers>=1000)
        assertFalse(Streamers.sign(w,org,p))
        p.retiredSeason=2027
        assertTrue(Streamers.sign(w,org,p))
        assertFalse(Streamers.sign(w,org,p))
        assertEquals(0,org.creators.single().playerId)
    }
}
