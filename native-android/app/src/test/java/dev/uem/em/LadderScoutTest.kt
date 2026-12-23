package dev.uem.em

import dev.uem.em.mgmt.LadderScout
import dev.uem.em.model.*
import org.junit.Assert.*
import org.junit.Test

class LadderScoutTest {
    @Test fun oneChallengeAgainstMatchingRole() {
        TestData.init()
        val w=World("rank","test",100,2028,listOf("lol"))
        w.teams.add(Team(0,0,"lol","A","A","KR"))
        for (id in 0..2) w.players.add(Player(id,"A","B","P$id",0,"KR","lol",
            listOf(if(id==2)"top" else "mid"),dev.uem.em.model.Skills(DoubleArray(86){65.0}),DoubleArray(3){90.0},
            teamId=if(id==1) 0 else -1,soloMmr=2400.0,soloGames=50))
        repeat(2) { LadderScout.challenges(w,w.players) }
        assertEquals(1,w.players.first().path!!.duels.single().pro)
        assertNull(w.players.last().path)
        assertEquals(50,w.players.first().soloGames)
    }
}
