package dev.uem.em

import dev.uem.em.mgmt.*
import dev.uem.em.model.*
import org.junit.Assert.*
import org.junit.Test

class ManagerRecordTest {
    @Test fun offersAndDatedCareers() {
        val w=World("jobs","test",100,2027,listOf("lol"),userOrg=0)
        repeat(2) {
            w.orgs.add(Org(it,"O","O","KR","KR",teams=mutableListOf(it)))
            w.teams.add(Team(it,it,"lol","T","T","KR"))
        }
        w.tenures.add(Tenure(0,1,2027))
        w.staff.add(Staff(0,"A","B","KR",0,"general-manager",60.0,"lol",
            spells=mutableListOf(StaffSpell(1,"general-manager",1))))
        w.comps.add(Competition(0,"League","L","lol",2027,CompTier.LEAGUE,entrants=emptyList(),
            stages=mutableListOf(),placements=mutableListOf(0),status=2))
        val f=Fixture(0,0,0,"lol",20,0,1,3,done=true,winner=0)
        w.fixtures.add(f)
        repeat(30) { ManagerRecord.win(w,f) }
        assertTrue(ManagerRecord.fit(w,w.teams[1])>0)
        val hall=ManagerRecord.hall(w,"lol",2027,-1)
        assertEquals(2,hall.size)
        assertTrue(hall.first().text.contains("26 points"))
        assertEquals(0,hall.last().staff)
    }
}
