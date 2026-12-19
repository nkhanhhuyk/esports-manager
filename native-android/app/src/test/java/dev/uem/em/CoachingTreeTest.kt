package dev.uem.em

import dev.uem.em.mgmt.*
import dev.uem.em.model.*
import org.junit.Assert.*
import org.junit.Test

class CoachingTreeTest {
    @Test fun onlyWinningColleaguesLearnOnce() {
        val w = World("mentor","test",100,2027,listOf("lol"))
        val team = Team(0,0,"lol","Team","T","KR")
        w.teams.add(team)
        fun coach(year: Int, role: String, start: Int): Staff {
            val s = Staff(w.staff.size,"A","B","KR",year,role,60.0,"lol",teamId=0,
                attrs=IntArray(Staffing.ATTRS.size){60})
            s.spells.add(StaffSpell(0,role,start))
            w.staff.add(s)
            team.staffIds.add(s.id)
            return s
        }
        val lead = coach(1980,"head-coach",0)
        lead.attrs[2]=85
        val student = coach(1990,"assistant-coach",5)
        student.attrs[0]=80
        val late = coach(1995,"analyst",51)
        val older = coach(1975,"strategic-coach",1)
        w.comps.add(Competition(0,"Spring","S","lol",2027,CompTier.LEAGUE,
            entrants=emptyList(),stages=mutableListOf(),status=2,startDay=50,placements=mutableListOf(0)))
        repeat(2) { CoachingTree.teach(w) }
        assertEquals(lead.id,student.mentorId)
        assertEquals(62,student.attrs[2])
        assertEquals(2,ClubProjects.school(student))
        assertEquals(-1,late.mentorId)
        assertEquals(-1,older.mentorId)
    }
}
