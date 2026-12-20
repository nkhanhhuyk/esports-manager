package dev.uem.em

import dev.uem.em.model.*
import dev.uem.em.ui.Comparisons
import org.junit.Assert.*
import org.junit.Test

class ComparisonTest {
    @Test fun matchingAndAlignment() {
        val w=World("x","test",100,2028,listOf("lol"))
        repeat(3) { w.orgs.add(Org(it,"Club $it","T$it","KR","KR")) }
        assertEquals(listOf(1),Comparisons.read(w,4,"T1",-1,-1).candidates)
        val r=Comparisons.read(w,4,"",0,2)
        assertEquals(listOf(1),r.candidates)
        assertEquals(r.selected.first().details.map { it.first },r.selected.last().details.map { it.first })
    }
}
