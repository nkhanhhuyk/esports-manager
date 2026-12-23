package dev.uem.em.mgmt

import dev.uem.em.core.counted
import dev.uem.em.model.*
import kotlinx.serialization.Serializable

@Serializable
class ScoutMission(val org: Int,val title: String,val country: String,val league: Int,val event: Int,
    val role: String,val due: Int,val cost: Int,var complete: Boolean=false,var findings: List<Int> = emptyList())

object Missions {
    val costs=listOf(1500,4500,9000)
    val days=listOf(7,14,28)
    fun send(w: World,title: String,country: String,league: Int,event: Int,role: String,tier: Int): Boolean {
        val org=w.orgs.getOrNull(w.userOrg) ?: return false
        if (tier !in costs.indices || title !in w.titles || org.balance < costs[tier] ||
            w.missions.any { !it.complete && it.org==org.id && it.title==title }) return false
        if (event>=0 && w.comps.getOrNull(event)?.titleId!=title) return false
        if (league>=0 && w.leagues.getOrNull(league)?.titleId!=title) return false
        Economy.ledger(w,org,"scouting",-costs[tier].toDouble(),"Scouting assignment")
        w.missions.add(ScoutMission(org.id,title,country,league,event,role,w.day+days[tier],costs[tier]))
        return true
    }

    fun search(w: World,m: ScoutMission): List<Int> {
        val c=w.comps.getOrNull(m.event)
        val teams=if (m.league>=0) w.teams.filter { it.leagueId==m.league }.flatMap { it.roster }.toSet()
            else if (c!=null) c.teamIds.flatMap { w.teams[it].roster }.toSet() else emptySet()
        return w.players.asSequence().filter { p ->
            !p.retired && p.titleId==m.title && (m.role.isBlank() || m.role in p.roles) &&
                (m.country.isBlank() || m.country in p.nats()) &&
                (m.league<0 || p.id in teams) &&
                (c==null || (c.pstats[p.id]?.gp ?: 0)>0 || (!c.done && p.id in teams))
        }.sortedByDescending { it.soloMmr + it.soloDelta + it.rep*4 }.take(3+costs.indexOf(m.cost)*3).map { it.id }.toList()
    }

    fun deliver(w: World,m: ScoutMission,ids: List<Int>) {
        if (m.complete || w.day<m.due) return
        m.complete=true
        m.findings=ids
        if (m.org!=w.userOrg) return
        val score=(45+Extras.scoutQuality(w)*.3+costs.indexOf(m.cost)*10).toInt().coerceAtMost(95)
        for (id in ids) w.scouting[id]=maxOf(w.scouting[id] ?: 0,score)
        w.inbox.add(Message(w.day,"Scouting","Assignment finished","Found ${counted(ids.size,"player")}. Open Club projects for the report."))
    }
}
