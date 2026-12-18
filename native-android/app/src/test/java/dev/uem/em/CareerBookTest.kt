package dev.uem.em

import dev.uem.em.mgmt.CareerBook
import dev.uem.em.model.*
import org.junit.Assert.*
import org.junit.Test

class CareerBookTest {
    @Test fun scenariosNeverWriteBack() {
        TestData.init()
        val w=World("table","test",10,2028,listOf("lol"))
        repeat(2) { w.teams.add(Team(it,it,"lol","Club$it","C$it","KR")) }
        val stage=Stage("Table",StageType.RR,10,3,advance=1,standings=mutableListOf(Standing(0),Standing(1)))
        stage.fixtureIds.add(0)
        w.comps.add(Competition(0,"Test","T","lol",2028,CompTier.LEAGUE,entrants=emptyList(),stages=mutableListOf(stage),status=1))
        w.fixtures.add(Fixture(0,0,0,"lol",12,0,1,3))
        val book=CareerBook(w,"lol",2028,0)
        assertTrue(book.qualification(1)[1].text.contains("100.0%"))
        assertTrue(book.qualification(2)[1].text.contains(" 0.0%"))
        assertTrue(stage.standings.all { it.w==0 && it.gw==0 })
        assertFalse(w.fixtures.first().done)
    }
}
