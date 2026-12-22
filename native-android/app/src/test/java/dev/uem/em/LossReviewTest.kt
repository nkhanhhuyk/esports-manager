package dev.uem.em

import dev.uem.em.mgmt.LossReview
import dev.uem.em.model.*
import dev.uem.em.titles.Catalogue
import org.junit.Assert.*
import org.junit.Test

class LossReviewTest {
    @Test fun losingSideUsesSeriesIndicesAndWorksWithoutReplay() {
        TestData.init()
        val t=Catalogue.get("lol")
        fun line(side: Int, gold: Double): Line {
            val values=DoubleArray(t.stats.size)
            values[t.statIndex.getValue("gold")]=gold
            values[t.statIndex.getValue("d")]=4.0
            return Line(side,side,"mid",s=values)
        }
        val g=GameRecord(1,1600,"map",blue=1,lines=listOf(line(0,1000.0),line(1,1700.0)),objs=intArrayOf(1,3,4))
        val r=LossReview.read(t,g)
        assertTrue(r.any { "700 gold" in it.detail })
        assertTrue(r.any { "1 of 3" in it.detail })
        assertEquals(0,r.first { it.label=="Individual review" }.player)
        assertFalse(r.any { it.label=="Positioning" })
    }
}
