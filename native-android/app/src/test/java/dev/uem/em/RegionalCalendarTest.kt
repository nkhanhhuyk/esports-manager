package dev.uem.em

import dev.uem.em.comp.RegionalCalendar
import dev.uem.em.comp.Season
import dev.uem.em.core.Dates
import dev.uem.em.mgmt.Market
import dev.uem.em.model.*
import org.junit.Assert.*
import org.junit.Test

/** The transfer windows (24 Dec 2026): 1 January to the day before the league's split 1, and June. */
class RegionalCalendarTest {
    private fun comp(w: World, title: String, league: Int, day: Int, dows: List<Int>, circuit: String = "") =
        w.comps.add(Competition(w.comps.size, "Split 1", "S1", title, w.season, CompTier.LEAGUE, league, 1, entrants = emptyList(),
            stages = mutableListOf(Stage("Regular season", StageType.RR, day, 3, dows)), startDay = day, circuit = circuit))

    @Test fun januaryAndJune() {
        TestData.init()
        val w=World("a","test",Dates.day(2027,12,31),2027,listOf("lol","mlbb"))
        val teams=listOf("lol","mlbb","cs2").mapIndexed { i,id -> Team(i,0,id,"A","A","KR") }
        fun open()=teams.count { Market.inWindow(w,it) }
        assertEquals("nobody moves in December",0,open()); assertFalse(Market.inWindow(w))
        assertTrue(Season.over(w)); assertEquals("Opens on 1 Jan",Market.windowLabel(w))
        w.day++; w.season++
        assertEquals("from New Year's Day on",3,open()); assertTrue(Market.inWindow(w))
        // Without a calendar: split 1 begins in the second week of January.
        w.day=Dates.day(2028,1,8); assertEquals(3,open()); assertEquals("Open until 8 Jan",Market.windowLabel(w,teams[0]))
        w.day++; assertEquals(0,open()); assertFalse(Market.inWindow(w)); assertEquals("Opens on 1 Jun",Market.windowLabel(w,teams[0]))
        // The summer window is all of June, for everybody.
        w.day=Dates.day(2028,5,31); assertEquals(0,open())
        w.day++; assertEquals(3,open()); assertEquals("Open until 30 Jun",Market.windowLabel(w,teams[1])); assertEquals("Open until 30 Jun",Market.windowLabel(w))
        w.day=Dates.day(2028,6,30); assertEquals(3,open())
        w.day++; assertEquals(0,open()); assertEquals("Opens on 1 Jan",Market.windowLabel(w,teams[2]))
        for (m in 7..12) { w.day=Dates.day(2028,m,2); assertEquals("month $m",0,open()) }
        // The first season of a career keeps its rosters.
        w.firstSeason=w.season
        for (d in listOf(Dates.day(2028,1,2),Dates.day(2028,6,2))) { w.day=d; assertEquals(0,open()); assertFalse(Market.inWindow(w)); assertEquals("No transfers before 1 Jan 2029",Market.windowLabel(w,teams[0])) }
    }

    @Test fun eachLeagueCloses() {
        TestData.init()
        val w=World("b","test",Dates.day(2028,1,1),2028,listOf("lol","mlbb","cs2"))
        // Saturday 8 January, a league that plays from Wednesdays on (12 January), one that begins in March; a circuit does not count.
        comp(w,"lol",0,Dates.day(2028,1,8),listOf(6,0)); comp(w,"lol",1,Dates.day(2028,1,10),listOf(3,4)); comp(w,"mlbb",2,Dates.day(2028,3,4),listOf(6,0))
        comp(w,"mlbb",-1,Dates.day(2028,1,20),listOf(4)); comp(w,"cs2",-1,Dates.day(2028,1,2),listOf(0),"amateur")
        fun club(title: String, league: Int) = Team(9,0,title,"A","A","KR").also { it.leagueId=league }
        fun last(title: String, league: Int) = Dates.short(RegionalCalendar.closes(w,club(title,league)))
        assertEquals("the day before the first match","7 Jan",last("lol",0)); assertEquals("its first match day is a Wednesday","11 Jan",last("lol",1))
        assertEquals("a league that begins in March: with the game's first event","19 Jan",last("mlbb",2)); assertEquals("a club without a league","7 Jan",last("lol",-1))
        assertEquals("circuits do not count: the usual day","8 Jan",last("cs2",-1))
        assertEquals("1 – 7 Jan · 1 – 30 Jun",RegionalCalendar.dates(w,League(0,"lol","KR",1,"League","L")))
        // Open for somebody until the last league begins.
        w.day=Dates.day(2028,1,8); assertFalse(Market.inWindow(w,club("lol",0))); assertTrue(Market.inWindow(w,club("lol",1))); assertTrue(Market.inWindow(w))
        w.day=Dates.day(2028,1,19); assertTrue(Market.inWindow(w,club("mlbb",2))); assertTrue(Market.inWindow(w))
        w.day++; assertFalse(Market.inWindow(w))
    }

    @Test fun seasonsFollowTheYear() {
        val w=World("c","test",Dates.day(2028,11,22),2028,listOf("lol"))
        assertTrue(Season.over(w)); w.day--; assertFalse(Season.over(w))
        // A career from before seasons began on 1 January: its seasons began on 22 November, in the evening.
        assertEquals(Dates.day(2027,11,22),Season.turn(w,2028))
        assertTrue(Season.holds(w,2028,Dates.day(2027,11,23))); assertFalse(Season.holds(w,2028,Dates.day(2027,11,22)))
        w.yearStart=2029
        assertEquals("the seasons before stay as they were",Dates.day(2027,11,22),Season.turn(w,2028))
        assertEquals(Dates.day(2029,1,1),Season.turn(w,2029))
        assertTrue(Season.holds(w,2028,Dates.day(2028,12,31))); assertFalse(Season.holds(w,2029,Dates.day(2028,12,31))); assertTrue(Season.holds(w,2029,Dates.day(2029,1,1)))
        assertEquals("three groups of leagues",setOf(0,1,2),listOf("lol","mlbb","cs2").flatMap { t -> listOf("KR","EU","NA").map { RegionalCalendar.offset(t,it) } }.toSet())
    }
}
