package dev.uem.em

import dev.uem.em.mgmt.AcademyPlan
import dev.uem.em.model.*
import org.junit.Assert.*
import org.junit.Test

class AcademyPlanTest {
    @Test fun academyBudgetCannotBeSpentTwice() {
        val w=World("campus","test",100,2027,listOf("lol"),userOrg=0)
        w.orgs.add(Org(0,"A","A","KR","KR",balance=16000.0))
        w.teams.add(Team(0,0,"lol","A","A","KR"))
        val academy=Team(1,0,"lol","Youth","Y","KR",parentId=0)
        w.teams.add(academy)
        assertFalse(AcademyPlan.fund(w,w.teams.first()))
        assertTrue(AcademyPlan.fund(w,academy))
        assertFalse(AcademyPlan.fund(w,academy))
        assertTrue(AcademyPlan.improve(w,academy,2))
        assertFalse(AcademyPlan.improve(w,academy,2))
        assertEquals(1,academy.academyPlan!!.training)
        assertEquals(1000.0,w.orgs.first().balance,.01)
    }
}
