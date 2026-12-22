package dev.uem.em

import dev.uem.em.comp.RegionalCalendar
import dev.uem.em.core.Dates
import dev.uem.em.mgmt.Market
import dev.uem.em.model.*
import org.junit.Assert.*
import org.junit.Test

class RegionalCalendarTest {
    @Test fun staggeredOpenCommonCloseAndFreeze() {
        TestData.init()
        val w=World("a","test",Dates.day(2028,5,25),2028,listOf("lol","mlbb"))
        assertEquals(2,RegionalCalendar.offset("wildrift","KR"))
        val teams=listOf("lol","mlbb","cs2").mapIndexed { i,id -> Team(i,0,id,"A","A","KR") }
        assertEquals(1,teams.count { Market.inWindow(w,it) })
        w.day+=2
        assertEquals(3,teams.count { Market.inWindow(w,it) })
        w.day=Dates.day(2028,6,21)
        assertFalse(teams.any { Market.inWindow(w,it) })
        w.day=Dates.day(2028,11,25)
        assertTrue(teams.all { Market.inWindow(w,it) })
        w.firstSeason=w.season
        assertFalse(teams.any { Market.inWindow(w,it) })
        assertTrue(RegionalCalendar.dates("lol","KR") != RegionalCalendar.dates("lol","NA"))
    }
}
