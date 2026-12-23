package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.mgmt.*
import dev.uem.em.model.*
import org.junit.Assert.*
import org.junit.Test

class SocialWindowTest {
    @Test fun interestToAgreementAndPreference() {
        TestData.init()
        val w = World("test","Test",Dates.day(2028,6,3),2028,listOf("lol"))
        repeat(3) {
            w.teams.add(Team(it,it,"lol","Club$it","C$it","KR"))
            w.orgs.add(Org(it,"Club$it","C$it","KR","KR"))
        }
        repeat(2) {
            val p = Player(it,"A","B",if (it==0) "13" else "ON",0,"KR","lol",listOf("mid"),dev.uem.em.model.Skills(86),DoubleArray(3))
            w.players.add(p)
            p.teamId = it
            w.teams[it].roster.add(it)
        }
        val p = w.players.first()
        p.listed = true
        p.stats.add(SeasonLine(2027,"lol",0,gp=60))
        w.teams.first().history.add(TeamSeason(2027,-1,1,1,0,1500.0,intArrayOf(0,1)))
        val fav = Preferences.favourite(w,p)
        assertEquals(0,fav?.id)
        assertEquals(1,Preferences.familiar(w,p,fav)?.id)
        val parts = DoubleArray(9)
        Preferences.adjust(w,p,w.teams[1],IntArray(9),parts)
        assertEquals(6.0, parts[7], 0.01)
        fun feed() = Social.rumours(w,"lol",emptySet())
        assertTrue(feed().first().text.contains("Fan speculation"))
        assertTrue(w.offers.isEmpty())
        val bid = Offer(0,w.day,p.id,2,0,"bid",1000.0,0.0,2,expiresDay=w.day+1)
        w.offers.add(bid)
        assertEquals(setOf(Social.CHIRP, Social.AGORA), feed().map { it.platform }.toSet())
        assertTrue(Social.rumours(w,"lol",setOf(1)).isEmpty())
        assertTrue(Social.rumours(w,"cs2",emptySet()).isEmpty())
        bid.status="accepted"
        assertTrue(feed().first().text.contains("Strong lead"))
        bid.status="withdrawn"
        assertTrue(feed().isEmpty())
        w.firstSeason=w.season
        bid.status="pending"
        assertTrue(feed().isEmpty())
    }
}
