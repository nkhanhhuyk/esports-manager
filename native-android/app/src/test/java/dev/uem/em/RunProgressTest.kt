package dev.uem.em
import dev.uem.em.game.*
import dev.uem.em.model.*
import org.junit.Assert.*
import org.junit.Test

class RunProgressTest {
    @Test fun estimates() {
        assertEquals("",remainingTime(20_000_000_000L,2,100))
        assertEquals("",remainingTime(20_000_000_000L,10,0))
        assertEquals("~3m 0s",remainingTime(20_000_000_000L,10,100))
    }
    @Test fun meaningfulSeries() {
        val w=World("test","Test",4,2028,listOf("lol"),userOrg=0)
        w.teams.add(Team(0,0,"lol","A","A","KR"))
        w.teams.add(Team(1,1,"lol","B","B","KR"))
        w.comps.add(Competition(0,"League","L","lol",2028,CompTier.LEAGUE,
            entrants=emptyList(),stages=mutableListOf()))
        for (i in 0..2) w.fixtures.add(Fixture(i,0,0,"lol",3+i,0,1,3,done=i!=2,winner=0,nodeId=if (i==2) "final" else ""))
        w.rebuildSchedule()
        val watch=SimStops(w,setOf(StopEvent.RECORD,StopEvent.MAJOR))
        watch.prepare()
        assertTrue(watch.reason()!!.contains("tomorrow"))
        w.day++
        w.fixtures.last().done=true
        assertTrue(watch.reason()!!.contains("streak"))
        assertNull(watch.reason())
    }
}
