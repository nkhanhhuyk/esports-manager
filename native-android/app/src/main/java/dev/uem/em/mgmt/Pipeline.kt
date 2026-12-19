package dev.uem.em.mgmt

import dev.uem.em.model.*

object Pipeline {
    fun boost(w: World,title: String,country: String) = w.pipelines["$title:$country"] ?: 0.0

    /** Small, decaying contribution to initial ability. Nationality selection stays untouched. */
    fun review(w: World) {
        val merit=HashMap<String,Double>()
        fun credit(title: String,cc: String,points: Double) {
            if (cc.isEmpty()) return
            val key="$title:$cc"
            merit[key]=(merit[key] ?: 0.0)+points
        }
        fun country(team: Team) = team.nationalOf.ifEmpty { team.country.ifEmpty { w.orgs.getOrNull(team.orgId)?.country.orEmpty() } }
        for (c in w.comps) if (c.season==w.season && Milestones.counts(c)) {
            when (c.tier) {
                CompTier.WORLDS, CompTier.INTERNATIONAL -> if (!dev.uem.em.comp.Season.isEncQualifier(c))
                    for ((i,id) in c.placements.take(4).withIndex()) w.teams.getOrNull(id)?.let {
                        credit(c.titleId,country(it),.22/(i+1))
                    }
                CompTier.LEAGUE -> for (id in c.placements) w.teams.getOrNull(id)?.let {
                    credit(c.titleId,country(it),.012)
                }
                else -> Unit
            }
        }
        for (cup in w.youthCups) if (cup.season==w.season)
            for ((i,id) in cup.order().withIndex()) credit(cup.title,cup.countries[id],.15/(i+1))
        for (team in w.teams) if (team.active && team.parentId>=0) {
            val org=w.orgs.getOrNull(team.orgId) ?: continue
            credit(team.titleId,country(team),.008*org.facilities.getOrElse(2){0} + .005*(team.academyPlan?.levels()?.sum() ?: 0))
        }
        for (key in w.pipelines.keys+merit.keys)
            w.pipelines[key]=((w.pipelines[key] ?: 0.0)*.8+(merit[key] ?: 0.0).coerceAtMost(.65)).coerceAtMost(2.5)
    }
}
