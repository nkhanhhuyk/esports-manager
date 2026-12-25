package dev.uem.em

import dev.uem.em.model.*
import dev.uem.em.ui.Comparisons
import org.junit.Assert.*
import org.junit.Test

class ComparisonTest {
    @Test fun matchingAndAlignment() {
        TestData.init()
        val w=World("x","test",100,2028,listOf("lol"))
        repeat(3) { w.orgs.add(Org(it,"Club $it","T$it","KR","KR")) }
        assertEquals(listOf(1),Comparisons.read(w,4,"T1",-1,-1).candidates)
        val r=Comparisons.read(w,4,"",0,2)
        assertEquals(listOf(1),r.candidates)
        assertEquals(r.selected.first().details.map { it.first },r.selected.last().details.map { it.first })
    }

    /** An exact name comes first, then names that begin with the words, then the rest; the best known first in each group. */
    @Test fun theBestKnownComeFirst() {
        TestData.init()
        val w=World("x","test",100,2028,listOf("lol"))
        for ((i,o) in listOf("All Star" to 90.0,"Star" to 10.0,"Star Horn" to 50.0,"Star Guard" to 70.0,"Moon" to 99.0).withIndex())
            w.orgs.add(Org(i,o.first,"X$i","KR","KR").also { it.rep=o.second })
        val r=Comparisons.read(w,4,"star",-1,-1)
        assertEquals(listOf(1,3,2,0),r.candidates)
        assertEquals("South Korea",r.about[1])
        assertEquals(listOf(4,0,3,2,1),Comparisons.read(w,4,"",-1,-1).candidates)
    }
}
