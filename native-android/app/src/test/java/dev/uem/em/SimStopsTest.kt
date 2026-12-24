package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.game.*
import dev.uem.em.model.*
import org.junit.Assert.*
import org.junit.Test

class SimStopsTest {
    @Test fun openingAndFinishedFixture() {
        val w = World("seed", "Club", Dates.day(2028, 5, 30), 2028, listOf("lol", "mlbb"))
        w.userOrg = 0
        w.orgs.add(Org(0, "Club", "C", "KR", "KR", teams = mutableListOf(0, 1)))
        w.teams.add(Team(0, 0, "lol", "A", "A", "KR"))
        w.teams.add(Team(1, 0, "mlbb", "B", "B", "KR"))
        w.teams.add(Team(2, 1, "lol", "Other", "O", "KR"))
        val watch = SimStops(w, setOf(StopEvent.OPEN))
        // Every league's summer window opens on 1 June: one stop.
        w.day++
        assertNull(watch.reason())
        w.day++
        assertEquals("Transfer window open", watch.reason())
        assertNull(watch.reason())
        val f = Fixture(0, 0, 0, "lol", w.day + 1, 0, 2, 3)
        w.fixtures.add(f)
        w.rebuildSchedule()
        val next = SimStops(w, setOf(StopEvent.MATCH))
        assertEquals("Match tomorrow", next.reason())
        f.done = true
        assertNull(next.reason())
    }

    @Test fun watchUserEventsAndRealWindows() {
        val w=World("test","Test",Dates.day(2028,5,31),2028,listOf("lol"))
        w.userOrg=0
        w.orgs.add(Org(0,"A","A","KR","KR",teams=mutableListOf(0)))
        w.teams.add(Team(0,0,"lol","A","A","KR"))
        w.teams.add(Team(1,1,"lol","B","B","KR"))
        val p=Player(0,"A","B","13",0,"KR","lol",listOf("mid"),dev.uem.em.model.Skills(86),DoubleArray(3))
        w.players.add(p)
        w.teams[0].lineup.add(0)
        val watch=SimStops(w,StopEvent.entries.toSet())
        watch.beforeDay()
        w.day++
        assertEquals("Transfer window open",watch.reason())
        assertNull(watch.reason())
        p.injuryUntil=w.day+5
        w.teams[0].lineup.clear()
        assertTrue(watch.reason()!!.contains("injured"))
        watch.beforeDay()
        w.offers.add(Offer(1,w.day,0,1,0,"bid",50.0,0.0,1))
        assertTrue(watch.reason()!!.contains("Transfer update"))
        val next=SimStops(w,setOf(StopEvent.BID,StopEvent.CLOSE))
        assertNull(next.reason())
        w.day=Dates.day(2028,6,30)
        assertEquals("Transfer deadline today",next.reason())
        w.firstSeason=w.season
        assertNull(next.reason())
        w.teams[0].lineup.add(0)
        p.contractEnd=2028
        // Contracts end on 31 December.
        w.day=Dates.day(2028,11,1)
        assertNull(SimStops(w,setOf(StopEvent.CONTRACT)).reason())
        w.day=Dates.day(2028,12,3)
        assertTrue(SimStops(w,setOf(StopEvent.CONTRACT)).reason()!!.contains("contract"))
    }
}
