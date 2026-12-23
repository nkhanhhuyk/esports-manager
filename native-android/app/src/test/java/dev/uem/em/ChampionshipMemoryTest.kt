package dev.uem.em

import dev.uem.em.game.BoxStore
import dev.uem.em.mgmt.ChampionshipMemory
import dev.uem.em.model.*
import org.junit.Assert.*
import org.junit.Test

class ChampionshipMemoryTest {
    @Test fun decidingLineupUsesWinningSideAndSurvivesMissingBox() {
        TestData.init()
        val w=World("test","Test",100,2028,listOf("lol"))
        repeat(3) { w.players.add(Player(it,"A","B","P$it",0,"KR","lol",listOf("mid"),dev.uem.em.model.Skills(86),DoubleArray(3))) }
        val node=BracketNode("f",1,"Final","a","b",2,true,5,fixtureId=0)
        val stage=Stage("Bracket",StageType.SINGLE_ELIM,1,5,bracket=mutableListOf(node))
        val c=Competition(0,"Cup","Cup","lol",2028,CompTier.LEAGUE,entrants=emptyList(),stages=mutableListOf(stage),
            placements=mutableListOf(1,0),status=2)
        w.comps.add(c)
        w.fixtures.add(Fixture(0,0,0,"lol",100,0,1,5,done=true,winner=1,scoreA=2,scoreB=3))
        c.pstats[1]=CompStats(1,3)
        c.pstats[2]=CompStats(1,1)
        fun game(pid:Int)=GameRecord(1,900,"",lines=listOf(Line(0,0,"mid",s=doubleArrayOf()),Line(pid,1,"mid",s=doubleArrayOf())))
        BoxStore.clear()
        try {
            val old=ChampionshipMemory.read(w,c)
            // (Everyone who played, in the order of the positions: both are mids here, so the order says nothing.)
            assertEquals(setOf(1,2),old.participants.toSet()); assertEquals(2,old.participants.size)
            assertTrue(old.lineup.isEmpty())
            BoxStore.put(w,MatchRecord(0,100,listOf(game(2),game(1))))
            assertEquals(listOf(1),ChampionshipMemory.read(w,c).lineup)
        } finally { BoxStore.clear() }
    }
}
