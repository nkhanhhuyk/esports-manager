package dev.uem.em

import dev.uem.em.mgmt.ClubHonours
import dev.uem.em.model.*
import org.junit.Assert.*
import org.junit.Test

class ClubHonoursTest {
    @Test fun onlyRetiredLegendsReserveNamesAtTheirClub() {
        val w=World("legends","test",100,2030,listOf("lol"),userOrg=0)
        w.orgs.add(Org(0,"Club","C","KR","KR"))
        val team=Team(0,0,"lol","A","A","KR")
        w.teams.add(team)
        fun player(id: Int)=Player(id,"A","B","P$id",0,"KR","lol",listOf("mid"),dev.uem.em.model.Skills(86),DoubleArray(3),teamId=0)
        val p=player(0)
        p.stats.add(SeasonLine(2029,"lol",0,310))
        assertFalse(ClubHonours.honour(w,team,p))
        p.retiredSeason=2030
        assertTrue(ClubHonours.honour(w,team,p))
        assertFalse(ClubHonours.honour(w,team,p))
        assertTrue(ClubHonours.reserved(w,player(1),"p0"))
    }
}
