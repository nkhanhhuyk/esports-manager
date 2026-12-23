package dev.uem.em

import dev.uem.em.mgmt.*
import dev.uem.em.model.*
import org.junit.Assert.*
import org.junit.Test

class GraduatesTest {
    @Test fun payoutsAndCreditFollowTheOriginalTrainingPath() {
        val w=World("grad","test",100,2030,listOf("lol"))
        repeat(3) { w.orgs.add(Org(it,"Club","C","KR","KR")) }
        w.teams.add(Team(0,0,"lol","Amateur","A","KR",kind=Circuits.AMATEUR))
        w.teams.add(Team(1,1,"lol","Junior","J","KR",parentId=2))
        w.teams.add(Team(2,1,"lol","Pro","P","KR"))
        w.teams.add(Team(3,2,"lol","Buyer","B","KR"))
        val p=Player(0,"A","B","C",0,"KR","lol",listOf("mid"),dev.uem.em.model.Skills(86),DoubleArray(3))
        w.players.add(p)
        p.career.add(CareerEntry(2027,10,0,Circuits.AMATEUR))
        Graduates.pay(w,p,w.teams[1],null,0.0)
        p.career.add(CareerEntry(2028,20,1,"signed"))
        Graduates.pay(w,p,w.teams[2],null,0.0)
        assertEquals(1500.0,w.orgs[0].ledger.single().amount,.01)
        val cash=w.orgs.sumOf { it.balance }
        Graduates.pay(w,p,w.teams[3],w.teams[2],100000.0)
        assertEquals(2000.0,w.orgs[0].ledger.last().amount,.01)
        assertEquals(cash,w.orgs.sumOf { it.balance },.01)
        p.stats.add(SeasonLine(2030,"lol",2,3,2))
        p.stats.add(SeasonLine(2030,"lol",3,8,4))
        val row=Graduates.ranking(w,"lol",2030).single()
        assertEquals(11,row.games)
        assertEquals(1,row.players.size)
        assertEquals(1,row.org)
    }
}
