package dev.uem.em

import dev.uem.em.mgmt.Partnerships
import dev.uem.em.model.*
import dev.uem.em.titles.Catalogue
import org.junit.Assert.*
import org.junit.Test

class PartnershipsTest {
    @Test fun positionsSubstitutionsAndSideChanges() {
        TestData.init()
        for (id in listOf("mlbb","hok","wildrift","lol","dota2","valorant","cs2")) {
            val t = Catalogue.get(id)
            val report = Partnerships(t)
            fun record(side: Int, offset: Int, win: Boolean) {
                val lines = t.lineup.mapIndexed { i, role ->
                    val s = DoubleArray(t.stats.size)
                    s[t.statIndex.getValue("k")] = 3.0
                    s[t.statIndex.getValue("a")] = 2.0
                    s[t.statIndex.getValue("d")] = 1.0
                    Line(i + offset,side,role,s=s)
                } + Line(100,1-side,t.lineup.first(),s=doubleArrayOf())
                report.add(GameRecord(if (win) side else 1-side,900,"",lines=if(win) lines else lines.reversed()),side)
            }
            record(0,0,true)
            record(1,0,false)
            record(0,10,true)
            assertEquals(id,if (t.isMoba) 4 else 20,report.rows.size)
            val row = report.rows.values.first()
            assertEquals(2,row.games)
            assertEquals(1,row.wins)
            assertEquals(5.0,row.kda,0.0)
        }
    }
}
