package dev.uem.em

import dev.uem.em.mgmt.Unsigned
import dev.uem.em.model.*
import org.junit.Assert.*
import org.junit.Test

class UnsignedTest {
    @Test fun sponsorsRequireAnAudienceAndDoNotPayClubs() {
        val w=World("star","test",100,2027,listOf("lol"))
        val p=Player(0,"A","B","C",0,"KR","lol",listOf("mid"),dev.uem.em.model.Skills(86),DoubleArray(3),
            soloGames=40,soloWins=23,soloMmr=2800.0)
        repeat(5) { Unsigned.weekly(w,listOf(p)) }
        assertEquals(1,w.news.size)
        assertEquals(2000,p.path!!.breakout!!.audience)
        p.teamId=0
        Unsigned.weekly(w,listOf(p))
        assertEquals(2000,p.path!!.breakout!!.audience)
    }
}
