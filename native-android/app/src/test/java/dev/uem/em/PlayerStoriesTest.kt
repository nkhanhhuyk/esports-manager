package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.comp.Season
import dev.uem.em.mgmt.*
import dev.uem.em.model.*
import org.junit.Assert.*
import org.junit.Test

class PlayerStoriesTest {
    private val w=World("test","Test",Dates.day(2028,5,27),2028,listOf("lol"))
    private val p=Player(0,"A","B","13",Dates.day(2008,2,1),"KR","lol",listOf("mid"),dev.uem.em.model.Skills(86),DoubleArray(3))
    init {
        TestData.init()
        repeat(2) { w.teams.add(Team(it,it,"lol","Club$it","C$it","KR")) }
        w.players.add(p)
        w.teams[0].lineup.add(0)
        p.teamId=0
        p.stats.add(SeasonLine(2027,"lol",1,gp=10,w=7,mvps=2))
    }

    @Test fun actualFormerClubAndReturn() {
        assertTrue(Reputation.labels(w,p).single().contains("Rising Star"))
        val f=Fixture(0,0,0,"lol",w.day+1,0,1,3)
        w.fixtures.add(f)
        w.rebuildSchedule()
        assertTrue(Headlines.posts(w,"lol",setOf(1)).none { it.title == "Facing a former club" })
        p.career.add(CareerEntry(2027,w.day-100,1,"signed"))
        assertTrue(Headlines.posts(w,"lol",setOf(1)).any { it.title == "Facing a former club" })
        w.transfers.add(Transfer(w.day,w.season,0,0,1,10.0,"transfer"))
        assertTrue(Headlines.posts(w,"lol",setOf(1)).any { it.title == "Back at the club" })
        assertTrue(Headlines.posts(w,"cs2",emptySet()).isEmpty())
    }

    @Test fun seasonAwayIsNotRetirement() {
        w.day=Season.endDay(2028)
        w.season=2029
        p.teamId=-1
        p.retiredSeason=2029
        p.path=PlayerPath(chapter="Taking a season off",returnSeason=2030)
        assertTrue(Headlines.posts(w,null,emptySet()).none { it.title == "Retirement tribute" })
        p.path=PlayerPath(chapter="Staff")
        val tribute=Headlines.posts(w,null,emptySet()).first { it.title == "Retirement tribute" }
        assertTrue(tribute.text.contains("10 games"))
        assertTrue(tribute.text.contains("7 wins"))
        assertEquals(listOf(0),tribute.players)
        // Since seasons begin on 1 January: from that day on.
        w.yearStart=2029
        assertTrue(Headlines.posts(w,null,emptySet()).none { it.title == "Retirement tribute" })
        w.day=Dates.day(2029,1,1)
        assertEquals(listOf(0),Headlines.posts(w,null,emptySet()).first { it.title == "Retirement tribute" }.players)
    }
}
