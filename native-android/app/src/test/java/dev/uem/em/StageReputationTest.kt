package dev.uem.em

import dev.uem.em.mgmt.StageReputation
import dev.uem.em.model.*
import org.junit.Assert.*
import org.junit.Test

class StageReputationTest {
    @Test fun separateLeaguesRequireAppearancesAndDatedJobs() {
        val w = World("rep","Test",100,2028,listOf("lol"))
        fun add(tier:CompTier,day:Int,first:Int,key:String) {
            val c=Competition(w.comps.size,"Event","S","lol",2028,tier,entrants=emptyList(),
                stages=mutableListOf(),status=2,startDay=day,placements=mutableListOf(first,1-first),
                prestige=80,defKey=key)
            w.comps.add(c)
            c.pstats[0]=CompStats(0,gp=if(day==10) 0 else 1)
        }
        add(CompTier.LEAGUE,10,0,"league")
        add(CompTier.INTERNATIONAL,20,0,"lol:playin")
        add(CompTier.WORLDS,30,1,"lol:worlds")
        w.staff.add(Staff(0,"A","B","KR",0,"head-coach",60.0,"lol",spells=mutableListOf(StaffSpell(0,"head-coach",1,25))))
        val club=StageReputation.read(w,team=0)
        assertEquals(80,club.domestic.points)
        assertEquals(48,club.international.points)
        assertEquals(0,StageReputation.read(w,player=0).domestic.events)
        assertEquals(1,StageReputation.read(w,player=0).international.finals)
        assertEquals(1,StageReputation.read(w,coach=0).domestic.wins)
        assertEquals(0,StageReputation.read(w,coach=0).international.events)
    }
}
