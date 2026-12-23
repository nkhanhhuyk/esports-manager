package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.mgmt.CareerBook
import dev.uem.em.model.*
import dev.uem.em.titles.Catalogue
import org.junit.Assert.*
import org.junit.Test

class MuseumTest {
    @Test fun recordsStayWithinTheSelectedSeason() {
        TestData.init()
        val w=World("museum","test",100,2030,listOf("lol"),userOrg=0)
        val t=Catalogue.get("lol")
        val team=Team(0,0,t.id,"A","A","KR")
        w.teams.add(team)
        team.history.add(TeamSeason(2026,0,8,2,18,1100.0))
        team.history.add(TeamSeason(2029,0,1,18,2,1700.0))
        val p=Player(0,"A","B","C",Dates.day(2001,1,1),"KR",t.id,listOf("mid"),dev.uem.em.model.Skills(86),DoubleArray(3))
        w.players.add(p)
        p.stats.add(SeasonLine(2028,t.id,0,31,ratingSum=32.0))
        p.stats.add(SeasonLine(2030,t.id,0,41,ratingSum=47.0))
        val book=CareerBook(w,t.id,2029)
        assertEquals("31",book.entries("Record watch").first().text)
        assertTrue(book.entries("Generations").any { it.label.contains("2028") })
        assertTrue(book.entries("Career challenges").first().text.contains("2029"))
        assertFalse(CareerBook(w,t.id,2028).entries("Career challenges").first().text.contains("2029"))
    }
}
