package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.mgmt.*
import dev.uem.em.model.*
import org.junit.Assert.*
import org.junit.Test

class HeadlinesTest {
    private val w=World("test","Test",Dates.day(2028,6,20),2028,listOf("lol"))
    init {
        repeat(2) { w.teams.add(Team(it,it,"lol","Club$it","C$it","KR")) }
        w.followed.add(1)
        val p=Player(0,"A","B","13",0,"KR","lol",listOf("mid"),dev.uem.em.model.Skills(86),DoubleArray(3))
        p.teamId=0
        w.players.add(p)
    }

    @Test fun weekIncludesOnlyPlayedSeriesInRangeAndLinksBothNetworks() {
        w.day -= 2
        for (i in listOf(0,6,7)) w.fixtures.add(Fixture(w.fixtures.size,0,0,"lol",w.day-i,0,1,3,done=true,winner=1,scoreA=1,scoreB=2))
        w.rebuildSchedule()
        val n=Headlines.weekly(w).single()
        assertTrue(n.body.contains("2 wins, 0 losses"))
        assertTrue(n.body.contains("2–1"))
        w.news.add(n)
        val posts=Headlines.posts(w,"lol",setOf(1))
        assertEquals(setOf("agora","chirp"),posts.map { it.platform }.toSet())
        assertTrue(Headlines.posts(w,"lol",setOf(0)).isEmpty())
    }

    @Test fun deadlineKeepsDealsSeparateFromBids() {
        w.offers.add(Offer(1,w.day,0,1,0,"bid",200.0,0.0,2))
        assertTrue(Headlines.posts(w,null,emptySet()).first().text.contains("pending"))
        w.players[0].teamId=1
        w.transfers.add(Transfer(w.day,w.season,0,0,1,200.0,"buy"))
        w.day++
        assertTrue(Headlines.posts(w,null,emptySet()).first().title!!.contains("Confirmed"))
        assertTrue(Headlines.posts(w,"dota2",emptySet()).isEmpty())
        w.day+=10
        assertTrue(Headlines.posts(w,null,emptySet()).isEmpty())
    }
}
