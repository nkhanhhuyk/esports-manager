package dev.uem.em

import dev.uem.em.mgmt.*
import dev.uem.em.model.*
import dev.uem.em.sim.*
import dev.uem.em.titles.Catalogue
import org.junit.Test
import org.junit.Assert.*

class TitleReviewTest {
    @Test fun allSevenReports() {
        TestData.init()
        for(id in listOf("lol","mlbb","hok","dota2","wildrift","valorant","cs2")) {
            val w=World(id,id,100,2027,listOf(id))
            val t=Catalogue.get(id)
            val review=TitleReview(CareerBook(w,id,2027,0))
            val lines=t.lineup.mapIndexed { i,role -> Line(i,0,role,s=DoubleArray(t.stats.size)) }
            fun event(kind:String,side:Int,x:Int=0) = intArrayOf(60,ReplayCodec.KINDS.indexOf(kind),side,0,1,x,0,0,0)
            val ev=if (t.isMoba) event("camp",0,1)+event("tower",0) else event("round",0)+event("roundEnd",0)
            review.add(GameRecord(0,600,"",lines=lines,replay=Replay(ev=ev)),0,1)
            val row=review.rows().first()
            assertEquals(listOf(0),row.teams)
            if(id=="mlbb") assertTrue(row.text.contains("Enemy camps / clears · 1/1"))
            if(!t.isMoba) assertTrue(row.text.contains("Attack rounds · 1/1"))
        }
    }
}
