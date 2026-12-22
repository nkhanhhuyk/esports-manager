package dev.uem.em

import dev.uem.em.mgmt.*
import dev.uem.em.model.*
import org.junit.Assert.*
import org.junit.Test

class RotationTest {
    @Test fun bracketThenWeakerThenCompetition() {
        val w=World("rotate","test",100,2028,listOf("lol"))
        val t=Team(0,0,"lol","Team","T","KR",rotation=listOf(1,2,3,1))
        w.teams.add(t)
        w.teams.add(Team(1,1,"lol","Team B","B","KR",elo=1300.0))
        w.comps.add(Competition(0,"Worlds","W","lol",2028,CompTier.WORLDS,entrants=emptyList(),stages=mutableListOf()))
        fun choose(node:String="")=Rotation.matching(w,Fixture(0,0,0,"lol",100,0,1,3,nodeId=node),t)
        assertEquals(1,choose("final"))
        assertEquals(2,choose())
        w.teams[1].elo=1500.0
        assertEquals(3,choose())
    }

    @Test fun oneRuleTestsOnlyTheRequestedSideAndMap() {
        val last=GameRecord(1,1700,"one",lines=listOf(
            Line(0,0,"mid","ours",.6,doubleArrayOf()),Line(1,1,"mid","theirs",1.4,doubleArrayOf())))
        fun rule(key:String,target:String="")=ChangeRule(key,0,2,target).matches(last,0,intArrayOf(0,1),0,"next")
        assertTrue(rule("Poor game"))
        assertTrue(rule("Behind"))
        assertFalse(rule("Ahead"))
        assertTrue(rule("Next map","next"))
        assertFalse(rule("Enemy pick","ours"))
        assertTrue(rule("Enemy pick","theirs"))
    }
}
