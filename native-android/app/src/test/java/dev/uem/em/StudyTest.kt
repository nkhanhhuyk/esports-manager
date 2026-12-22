package dev.uem.em

import dev.uem.em.mgmt.*
import dev.uem.em.model.*
import org.junit.Assert.*
import org.junit.Test

class StudyTest {
    @Test fun surpriseEndsOnRevealAndOnlyOpponentLearns() {
        val w=World("study","test",100,2029,listOf("lol"))
        val a=Team(0,0,"lol","One","A","KR")
        val b=Team(1,1,"lol","Two","B","KR")
        w.teams.addAll(listOf(a,b))
        val book=Playbook(1,emptyList(),"comfort","","",DraftBoard(priority="mid"))
        Study.rehearse(a,SessionBooking(100,1,Practice.goals[1],book),listOf("mid"),"")
        assertNull(Study.previous(w,b,0))
        assertTrue(Study.bonus(a,listOf("mid"),"",true)>0)
        assertEquals(0.0,Study.bonus(a,listOf("mid"),"",false),.00001)
        val g=GameRecord(0,1200,"map",lines=listOf(Line(0,0,"mid","mid",1.4,DoubleArray(1))))
        Study.remember(w,Fixture(0,0,0,"lol",100,0,1,1),listOf(g))
        assertEquals("",a.surprisePick)
        assertNull(Study.previous(w,a,1))
        assertEquals("mid",Study.previous(w,b,0)?.pick)
        w.day+=181
        assertNull(Study.previous(w,b,0))
    }
}
