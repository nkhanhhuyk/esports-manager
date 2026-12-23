package dev.uem.em

import dev.uem.em.comp.Hosts
import dev.uem.em.model.*
import org.junit.Assert.*
import org.junit.Test

class HostArrivalTest {
    @Test fun arrivalIsAppliedOnce() {
        TestData.init()
        val w=World("test","Test",20000,2028,listOf("lol"))
        for ((i,cc) in listOf("KR","JP","US").withIndex()) {
            w.teams.add(Team(i,i,"lol","Club$i","C$i",cc,country=cc,roster=mutableListOf(i)))
            w.players.add(Player(i,"A","B","P$i",0,cc,"lol",listOf("mid"),dev.uem.em.model.Skills(86),DoubleArray(3),morale=50.0,fatigue=0.0))
        }
        val c=Competition(0,"Cup","Cup","lol",2028,CompTier.WORLDS,entrants=emptyList(),stages=mutableListOf(),
            teamIds=mutableListOf(0,1,2),host="Seoul, KR")
        Hosts.arrive(w,c)
        Hosts.arrive(w,c)
        assertTrue(c.attendance in 1..18000)
        assertTrue(w.players[0].morale>50)
        assertEquals(listOf(0.0,1.0,3.0),w.players.map { it.fatigue })
    }
}
