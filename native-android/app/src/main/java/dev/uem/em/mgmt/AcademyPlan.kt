package dev.uem.em.mgmt

import dev.uem.em.model.*
import kotlinx.serialization.Serializable

@Serializable
class AcademyPlan(var funds: Int=0,var coaching: Int=0,var housing: Int=0,var training: Int=0,var recruitment: Int=0) {
    fun levels()=listOf(coaching,housing,training,recruitment)

    companion object {
        val names=listOf("Coaching","Accommodation","Training centre","Recruitment network")
        fun fund(w: World,team: Team): Boolean {
            if (!team.active || team.parentId<0 || !w.isUserTeam(team.id)) return false
            val org=w.orgs[team.orgId]
            val plan=team.academyPlan ?: AcademyPlan()
            if (org.balance < 15000 || plan.funds >= (12-plan.levels().sum())*15000) return false
            Economy.ledger(w,org,"academy",-15000.0,"Academy budget · ${team.name}")
            plan.funds+=15000
            team.academyPlan=plan
            return true
        }

        fun improve(w: World,team: Team,index: Int): Boolean {
            val plan=team.academyPlan ?: return false
            if (!team.active || team.parentId<0 || !w.isUserTeam(team.id) || index !in names.indices ||
                plan.funds<15000 || plan.levels()[index]>=3) return false
            plan.funds-=15000
            when (index) {
                0 -> plan.coaching++
                1 -> plan.housing++
                2 -> plan.training++
                3 -> plan.recruitment++
            }
            return true
        }
    }
}
