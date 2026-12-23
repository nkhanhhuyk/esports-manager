package dev.uem.em
import dev.uem.em.mgmt.*
import dev.uem.em.model.*
import dev.uem.em.titles.Catalogue
import org.junit.Test
import org.junit.Assert.*

class ClubProjectsTest {
    @Test fun hostGrantAndScrims() {
        TestData.init()
        val w=World("camp","test",100,2027,listOf("lol"))
        w.userOrg=0
        val t=Catalogue.get("lol")
        repeat(2) { i ->
            val region=if(i==0)"KR" else "CN"
            val tm=Team(i,i,"lol","Club$i","C$i",region)
            tm.scrims=0
            w.teams.add(tm)
            w.orgs.add(Org(i,tm.name,tm.short,region,region,teams=mutableListOf(i)))
            for(role in t.lineup) {
                val id=w.players.size
                val p=Player(id,"A","B","P$id",0,region,"lol",listOf(role),dev.uem.em.model.Skills(DoubleArray(86){60.0}),DoubleArray(3){90.0})
                w.players.add(p)
                tm.lineup.add(id)
                tm.roster.add(id)
            }
        }
        w.teams[1].kind=Circuits.AMATEUR
        repeat(2) { ClubProjects.camp(w,w.teams[0],w.teams[1]) }
        assertEquals(994000.0,w.orgs[0].balance,0.0)
        assertEquals(1003000.0,w.orgs[1].balance,0.0)
        assertEquals(1,Scrims.plan(w).plans.size)
        w.day+=14
        assertTrue(Scrims.plan(w).plans.isEmpty())
        assertFalse(ClubProjects.canJoin(w,w.orgs[0],w.orgs[1]))
        w.userOrg=-1
        w.day=dev.uem.em.core.Dates.day(2027,6,1)
        assertEquals(1,Scrims.plan(w).plans.size)
        assertEquals(1006000.0,w.orgs[1].balance,0.0)
        assertEquals(988000.0,w.orgs[0].balance,0.0)
    }
}
