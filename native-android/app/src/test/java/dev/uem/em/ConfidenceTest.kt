package dev.uem.em

import dev.uem.em.sim.Confidence
import dev.uem.em.model.*
import org.junit.Assert.*
import org.junit.Test

class ConfidenceTest {
    @Test fun recoveryAndNoCarryIntoAnotherSeries() {
        val p=Player(0,"A","B","A",0,"KR","lol",listOf("mid"),dev.uem.em.model.Skills(86),DoubleArray(3))
        val game=GameRecord(1,1200,"",lines=listOf(Line(0,0,"mid",rating=.5,s=doubleArrayOf())))
        fun effect()=Confidence.adjustment(0,listOf(p),game,2030)
        val rookie=effect()
        p.stats.add(SeasonLine(2024,"lol",0,30))
        assertTrue(rookie<effect() && effect()<0)
        assertEquals(0.0,Confidence.adjustment(0,listOf(p),null,2030),.0001)
        assertTrue(Confidence.adjustment(0,listOf(p),GameRecord(0,1000,"",lines=listOf(
            Line(0,0,"mid",rating=1.6,s=doubleArrayOf()))),2030)>0)
    }
}
