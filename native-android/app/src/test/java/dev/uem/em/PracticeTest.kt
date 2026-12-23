package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.mgmt.*
import dev.uem.em.model.*
import dev.uem.em.titles.Catalogue
import org.junit.Assert.*
import org.junit.Test

class PracticeTest {
    @Test fun privateBookingUsesExperimentalPlayersAndNeverChangesStarters() {
        TestData.init()
        val w=World("book","test",Dates.day(2029,4,1),2029,listOf("lol"),userOrg=0)
        val t=Catalogue.get("lol")
        fun squad(id: Int): Team {
            val team=Team(id,id,t.id,"Test$id","T","KR")
            w.teams.add(team)
            for (role in t.lineup + t.lineup.first()) {
                val p=Player(w.players.size,"A","B","P",Dates.day(2006,1,1),"KR",t.id,listOf(role),
                    dev.uem.em.model.Skills(DoubleArray(86){65.0}),DoubleArray(3){90.0},teamId=id)
                w.players.add(p)
                team.roster.add(p.id)
            }
            team.lineup=team.roster.take(t.teamSize).toMutableList()
            team.scrims=0
            return team
        }
        val a=squad(0)
        val b=squad(1)
        val starter=a.lineup.first()
        val sub=a.roster.last()
        val pick=t.characters.first { it.fits(t.lineupRoles.first()) }.id
        val p=PrepPlan(0,0,starters=listOf(sub)+a.lineup.drop(1),board=DraftBoard(priority=pick))
        assertTrue(Playbooks.save(a,1,p))
        val day=Practice.dates(w).first()
        assertTrue(Practice.book(w,a,b,day,Practice.goals[1],a.playbooks.first()))
        assertFalse(Practice.book(w,a,b,day,Practice.goals[0],null))
        assertTrue(Scrims.plan(w).plans.isEmpty())
        w.day=day
        Scrims.weekly(w)
        assertTrue(a.practice.isEmpty())
        assertEquals(starter,a.lineup.first())
        assertTrue(w.players[sub].profChar.getValue(pick)>30.0)
        assertTrue(w.players[starter].profChar.isEmpty())
        assertTrue(a.shown.isEmpty())
        assertEquals(1,a.scrimLog.size)
    }
}
