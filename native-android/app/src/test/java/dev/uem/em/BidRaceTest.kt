package dev.uem.em
import dev.uem.em.core.Dates
import dev.uem.em.mgmt.BidRace
import dev.uem.em.model.*
import org.junit.Test
import org.junit.Assert.*

class BidRaceTest {
    @Test fun deadlinesAndLostSeller() {
        assertEquals(Dates.day(2028,1,12),BidRace.closes(Dates.day(2027,12,1)))
        val w = World("race","test",Dates.day(2027,6,19),2027,listOf("lol"))
        val p = Player(0,"A","B","P",0,"KR","lol",listOf("mid"),dev.uem.em.model.Skills(86),DoubleArray(3))
        w.players.add(p)
        p.teamId=0
        repeat(3) { w.teams.add(Team(it,it,"lol","C$it","C","KR")) }
        for (i in listOf(1,2,2)) BidRace.submit(w,p,w.teams[i],100.0,200.0,2)
        assertEquals(2,w.offers.size)
        assertTrue(w.offers.all { it.expiresDay == w.day+1 })
        BidRace.resolve(w) { fail() }
        assertTrue(w.offers.all { BidRace.active(it) })
        p.teamId=-1
        w.day++
        BidRace.resolve(w) { fail() }
        assertFalse(w.offers.any { BidRace.active(it) })
    }
}
