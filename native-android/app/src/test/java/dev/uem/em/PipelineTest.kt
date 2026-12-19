package dev.uem.em

import dev.uem.em.mgmt.Pipeline
import dev.uem.em.model.*
import org.junit.Assert.*
import org.junit.Test

class PipelineTest {
    @Test fun domesticAndInternationalCreditDecays() {
        val w=World("pipe","test",100,2027,listOf("lol"))
        w.teams.add(Team(0,0,"lol","A","A","KR",country="KR"))
        w.comps.add(Competition(0,"League","L","lol",2027,CompTier.LEAGUE,entrants=emptyList(),
            stages=mutableListOf(),status=2,placements=mutableListOf(0)))
        Pipeline.review(w)
        fun get()=Pipeline.boost(w,"lol","KR")
        val first=get()
        assertTrue(first>0)
        w.season++
        Pipeline.review(w)
        assertTrue(get()<first)
        assertEquals(0.0,Pipeline.boost(w,"lol","US"),.0001)
    }
}
